package com.coaxial.tspweb.io;

import com.coaxial.tspweb.common.StatusCode;
import com.coaxial.tspweb.io.reqRep.ClientRequest;
import com.coaxial.tspweb.model.Solver;
import com.coaxial.tspweb.model.SolverResult;
import com.google.gson.Gson;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;

public class SessionWorker {
    private final Logger log = LoggerFactory.getLogger(this.getClass());
    private final WebSocketSession session;
    private final Gson gson = new Gson();

    public SessionWorker(WebSocketSession session) {
        this.session = session;
    }

    /**
     * Hàm nhận yêu cầu từ SocketHandler.
     * Tạo một luồng mới để chạy Solver, tránh block luồng WebSocket chính.
     */
    public void onMessage(String payload) {
        new Thread(() -> {
            try {
                log.info("Bắt đầu xử lý request từ client");
                
                // 1. Parse dữ liệu từ client
                ClientRequest request = gson.fromJson(payload, ClientRequest.class);
                log.info("Parsed request: {}", request);

                // 2. Khởi tạo và gọi Solver
                Solver solver = new Solver();
                log.info("Đang gọi solver.solve()...");
                SolverResult result = solver.solve(request, this);

                // 3. Gửi kết quả cuối cùng
                if (result != null) {
                    log.info("✅ Solver trả về kết quả OK, chuẩn bị gửi về client");
                    sendResult(result);
                    log.info("✅ Đã gửi RESULT về client");
                } else {
                    log.error("❌ Solver trả về NULL!");
                    tellStatus(StatusCode.ERROR, "Không tìm thấy đường đi khả thi.");
                }

            } catch (Exception e) {
                log.error("❌ Lỗi trong quá trình xử lý", e);
                tellStatus(StatusCode.ERROR, "Lỗi Server: " + e.getMessage());
            }
        }).start();
    }

    public void sendResult(SolverResult result) {
        try {
            GsonWrapper wrapper = result.toGsonWrapper();
            wrapper.add("type", "RESULT");
            
            log.info("Nội dung RESULT sẽ gửi: {}", wrapper.toString());
            boolean success = wrapper.send(session);
            
            if (success) {
                log.info("✅ Gửi RESULT thành công qua WebSocket");
            } else {
                log.error("❌ Gửi RESULT thất bại!");
            }
            // ================================================
            
        } catch (Exception e) {
            log.error("❌ Lỗi khi gửi result", e);
        }
    }

    /**
     * Gửi trạng thái tiến trình về client
     */
    public void tellStatus(StatusCode code, String message, long progress) {
        GsonWrapper wrapper = new GsonWrapper();
        wrapper.add("type", "STATUS")
               .add("code", code.toString())
               .add("message", message);

        if (progress >= 0) {
            wrapper.add("progress", progress);
        }

        boolean success = wrapper.send(session);
        if (!success) {
            log.warn("Không thể gửi STATUS về client: {}", message);
        }
    }

    public void tellStatus(StatusCode code, String message) {
        tellStatus(code, message, -1);
    }

    public void tellStatus(StatusCode code) {
        tellStatus(code, "", -1);
    }
}