package com.coaxial.tspweb.model;

import com.coaxial.tspweb.io.GsonWrapper;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class SolverResult {
    private List<Integer> path;
    private List<Long> singleDistances;
    private long distance;
    private long calculationTime;
    private double bestPathCost;

    private List<Map<String, Double>> points;

    public SolverResult(
            List<Integer> path,
            List<Long> singleDistances,
            long distance,
            long calculationTime,
            double bestPathCost
    ) {
        this.path = path;
        this.singleDistances = singleDistances;
        this.distance = distance;
        this.calculationTime = calculationTime;
        this.bestPathCost = bestPathCost;
    }

    public void setPoints(List<Map<String, Double>> points) {
        this.points = points;
    }

    public GsonWrapper toGsonWrapper(GsonWrapper source) {
        if (source == null) source = new GsonWrapper();

        // Chuyển points thành JsonArray
        JsonArray pointsArray = new JsonArray();
        if (points != null) {
            for (Map<String, Double> point : points) {
                JsonObject obj = new JsonObject();
                Double lat = point.get("lat");
                Double lng = point.get("lng");
                if (lat != null) obj.addProperty("lat", lat);
                if (lng != null) obj.addProperty("lng", lng);
                pointsArray.add(obj);
            }
        }

        return source
                .add("path", path != null ? path.toArray(new Integer[0]) : new Integer[0])
                .add("distance", distance)
                .add("singleDistances", singleDistances != null ? singleDistances.toArray(new Long[0]) : new Long[0])
                .add("calculationTime", calculationTime)
                .add("bestPathCost", bestPathCost)
                .add("points", pointsArray);
    }

    public GsonWrapper toGsonWrapper() {
        return toGsonWrapper(null);
    }
}