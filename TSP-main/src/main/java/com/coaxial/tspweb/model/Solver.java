package com.coaxial.tspweb.model;

import com.coaxial.tspweb.common.StatusCode;
import com.coaxial.tspweb.io.SessionWorker;
import com.coaxial.tspweb.io.reqRep.ClientRequest;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.maps.model.DistanceMatrixElement;
import com.google.maps.model.LatLng;
import com.google.maps.model.TravelMode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

public class Solver {
    private final Logger log = LoggerFactory.getLogger(this.getClass());

    private static final int MAX_EXACT_CITIES = 12;

    public SolverResult solve(ClientRequest request, SessionWorker sessionWorker) {
        try {
            ArrayList<String> addresses = request.getLocations();
            if (addresses == null || addresses.isEmpty()) {
                sessionWorker.tellStatus(StatusCode.ERROR, "Không có địa chỉ nào được gửi.");
                return null;
            }

            int n = addresses.size();
            if (n < 2) {
                sessionWorker.tellStatus(StatusCode.ERROR, "Cần ít nhất 2 địa chỉ.");
                return null;
            }

            sessionWorker.tellStatus(StatusCode.CALCULATING, "Đang chuyển địa chỉ thành tọa độ...");

            LatLng[] places = new LatLng[n];
            List<Map<String, Double>> pointsForFrontend = new ArrayList<>();

            for (int i = 0; i < n; i++) {
                String addr = addresses.get(i).trim();
                if (addr.isEmpty()) {
                    sessionWorker.tellStatus(StatusCode.ERROR, "Địa chỉ trống tại vị trí " + (i + 1));
                    return null;
                }

                LatLng latLng = geocodeAddress(addr);
                if (latLng == null) {
                    sessionWorker.tellStatus(StatusCode.ERROR, "Không tìm thấy tọa độ cho: " + addr);
                    return null;
                }

                places[i] = latLng;

                Map<String, Double> point = new HashMap<>();
                point.put("lat", latLng.lat);
                point.put("lng", latLng.lng);
                pointsForFrontend.add(point);

                // Delay để tránh rate limit Nominatim
                Thread.sleep(1200);
            }

            sessionWorker.tellStatus(StatusCode.CALCULATING, "Đang tính khoảng cách giữa các điểm...");

            DistanceMatrixElement[][] distances = MapEngine.getDistances(places, TravelMode.DRIVING);
            if (distances == null) {
                sessionWorker.tellStatus(StatusCode.ERROR, "Không thể tính khoảng cách (lỗi OSRM).");
                return null;
            }

            double[][] costMatrix = new double[n][n];
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < n; j++) {
                    costMatrix[i][j] = distances[i][j].distance.inMeters;
                }
            }

            PathConsumption bestResult;
            long startTime = System.currentTimeMillis();

            int end = n - 1; // Fixed: điểm kết thúc luôn là index cuối cùng (điểm người dùng nhập cuối)

            sessionWorker.tellStatus(StatusCode.CALCULATING, "Đang tìm lộ trình tối ưu...");

            if (n > MAX_EXACT_CITIES) {
                sessionWorker.tellStatus(StatusCode.CALCULATING, "Số điểm lớn (" + n + "), dùng Greedy", 50);
                bestResult = solveGreedy(costMatrix, distances, end);
            } else {
                sessionWorker.tellStatus(StatusCode.CALCULATING, "Tính chính xác (Permutation)...", 0);
                bestResult = solveExact(0, costMatrix, distances, n, end);
            }

            long timeMs = System.currentTimeMillis() - startTime;
            sessionWorker.tellStatus(StatusCode.DONE);

            SolverResult result = packResult(bestResult, distances, timeMs, sessionWorker);
            result.setPoints(pointsForFrontend);

            return result;

        } catch (Exception e) {
            log.error("Lỗi nghiêm trọng trong quá trình giải TSP", e);
            sessionWorker.tellStatus(StatusCode.ERROR, "Lỗi server: " + e.getMessage());
            return null;
        }
    }

    private LatLng geocodeAddress(String address) {
        try {
            String cleanAddress = address
                    .replaceAll(",\\s*\\d{5}(,\\s*\\d{5})?(\\s*,\\s*Vi?t Nam)?$", "")
                    .replaceAll(",\\s*Ph??ng\\s+[^,]+,", ",")
                    .replaceAll(",\\s*Qu?n\\s+[^,]+,", ",")
                    .replaceAll("[^\\p{L}\\p{N}\\s,.-]", "")
                    .replaceAll("\\s+", " ")
                    .trim();

            log.info("Địa chỉ sau khi làm sạch: {}", cleanAddress);

            String shortQuery = cleanAddress.split(",")[0].trim() + ", Hà Nội, Việt Nam";
            String encoded = URLEncoder.encode(shortQuery, "UTF-8");
            String url = "https://nominatim.openstreetmap.org/search?q=" + encoded +
                    "&format=json&limit=1&countrycodes=vn&addressdetails=1";

            LatLng result = tryGeocode(url, address);
            if (result != null) return result;

            encoded = URLEncoder.encode(cleanAddress + ", Hà Nội, Việt Nam", "UTF-8");
            url = "https://nominatim.openstreetmap.org/search?q=" + encoded +
                    "&format=json&limit=1&countrycodes=vn";

            result = tryGeocode(url, address);
            if (result != null) return result;

            log.warn("Cả hai query đều thất bại cho địa chỉ gốc: {}", address);
            return null;

        } catch (Exception e) {
            log.error("Lỗi khi geocode địa chỉ '{}': {}", address, e.getMessage());
            return null;
        }
    }

    private LatLng tryGeocode(String url, String originalAddress) throws Exception {
        HttpClient client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("User-Agent", "TSPWebApp/1.0 (contact: mailinh171205@gmail.com)")
                .header("Referer", "http://localhost:8080")
                .header("Accept-Language", "vi-VN,vi;q=0.9,en;q=0.8")
                .header("Accept", "application/json")
                .GET()
                .build();

        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString());

        log.info("Geocode request URL: {}", url);
        log.info("Response status: {}", resp.statusCode());

        if (resp.statusCode() != 200) {
            log.warn("Geocode HTTP {} cho địa chỉ: {}", resp.statusCode(), originalAddress);
            return null;
        }

        String body = resp.body();
        log.debug("Response body: {}", body.substring(0, Math.min(body.length(), 500)));

        JsonArray json = JsonParser.parseString(body).getAsJsonArray();
        if (json.isEmpty()) {
            log.warn("JSON rỗng từ query: {}", url);
            return null;
        }

        JsonObject first = json.get(0).getAsJsonObject();
        double lat = first.get("lat").getAsDouble();
        double lon = first.get("lon").getAsDouble();

        log.info("Tìm thấy tọa độ ({}, {}) cho địa chỉ: {}", lat, lon, originalAddress);
        return new LatLng(lat, lon);
    }

    private PathConsumption solveExact(int start, double[][] costMatrix, DistanceMatrixElement[][] distances, int n, int end) {
        PathConsumption best = new PathConsumption(Long.MAX_VALUE, 0, new ArrayList<>());
        List<Integer> currentPath = new ArrayList<>();
        currentPath.add(start);
        backtrack(start, 1, 0, 0, currentPath, costMatrix, distances, n, end, best);
        return best;
    }

    private void backtrack(int current, int count, long currentCost, long currentDist,
                           List<Integer> currentPath, double[][] costMatrix,
                           DistanceMatrixElement[][] distances, int n, int end, PathConsumption best) {
        if (count == n) {
            if (current == end && currentCost < best.consumption) {
                best.consumption = currentCost;
                best.distance = currentDist;
                best.path = new ArrayList<>(currentPath); // Copy thứ tự thực tế
            }
            return;
        }

        for (int next = 0; next < n; next++) {
            if (!currentPath.contains(next) && costMatrix[current][next] < Double.MAX_VALUE) {
                currentPath.add(next);
                long newCost = currentCost + (long) costMatrix[current][next];
                long newDist = currentDist + distances[current][next].distance.inMeters;

                backtrack(next, count + 1, newCost, newDist, currentPath, costMatrix, distances, n, end, best);

                currentPath.remove(currentPath.size() - 1);
            }
        }
    }

    private PathConsumption solveGreedy(double[][] costMatrix, DistanceMatrixElement[][] distances, int end) {
        int n = costMatrix.length;
        ArrayList<Integer> path = new ArrayList<>();
        boolean[] visited = new boolean[n];
        int current = 0;
        path.add(current);
        visited[current] = true;

        long totalCost = 0;
        long totalDist = 0;

        // Greedy chọn điểm gần nhất, nhưng bỏ qua end cho đến cuối
        for (int i = 0; i < n - 2; i++) { 
            int next = -1;
            double minCost = Double.MAX_VALUE;
            for (int j = 0; j < n; j++) {
                if (!visited[j] && j != end && costMatrix[current][j] < minCost) {
                    minCost = costMatrix[current][j];
                    next = j;
                }
            }
            if (next == -1) break;

            visited[next] = true;
            path.add(next);
            totalCost += (long) minCost;
            totalDist += distances[current][next].distance.inMeters;
            current = next;
        }

        if (!visited[end] && costMatrix[current][end] < Double.MAX_VALUE) {
            path.add(end);
            totalCost += (long) costMatrix[current][end];
            totalDist += distances[current][end].distance.inMeters;
        } else {
            log.warn("Greedy không thể đến điểm kết thúc (end={})", end);
        }

        return new PathConsumption(totalCost, totalDist, path);
    }

    private SolverResult packResult(PathConsumption result, DistanceMatrixElement[][] distances,
                                    long calculationTime, SessionWorker sessionWorker) {
        List<Long> singleDistances = new ArrayList<>();
        if (result.path != null && result.path.size() > 1) {
            singleDistances = IntStream.range(1, result.path.size())
                    .mapToObj(i -> distances[result.path.get(i - 1)][result.path.get(i)].distance.inMeters)
                    .collect(Collectors.toList());
        }

        return new SolverResult(
                result.path,
                singleDistances,
                result.distance,
                calculationTime,
                result.consumption
        );
    }

    private static class PathConsumption {
        long consumption;
        long distance;
        ArrayList<Integer> path;

        PathConsumption(long c, long d, ArrayList<Integer> p) {
            consumption = c;
            distance = d;
            path = p;
        }
    }
}