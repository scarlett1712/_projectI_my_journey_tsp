# 🚀 My Journey – Ứng dụng tìm đường ngắn nhất (TSP) tại Hà Nội

**My Journey** là một ứng dụng web giúp người dùng tìm **lộ trình ngắn nhất** đi qua nhiều địa điểm tại **Hà Nội và khu vực lân cận**, tối ưu cho **xe máy và ô tô**.  
Ứng dụng phù hợp cho việc lên kế hoạch di chuyển, giao hàng, du lịch hoặc quản lý nhiều điểm đến trong một chuyến đi.

---

## ✨ Tính năng chính

- 📍 Nhập **điểm bắt đầu, điểm kết thúc và các điểm trung gian**
- 🔍 **Gợi ý địa chỉ tự động** bằng API **Nominatim**
- 🌍 Tự động **chuyển địa chỉ → tọa độ (Geocoding)**
- 📏 **Tính khoảng cách thực tế** theo đường bộ bằng **OSRM**  
  - Fallback sang **Haversine (đường chim bay)** khi không lấy được dữ liệu
- 🧠 **Hai thuật toán giải bài toán TSP**:
  - **≤ 12 điểm**: Brute-force / Backtracking → *kết quả chính xác tuyệt đối*
  - **> 12 điểm**: Greedy (Nearest Neighbor) → *tính nhanh, phù hợp realtime*
- 🗺️ **Hiển thị lộ trình trực quan trên bản đồ**
  - Màu sắc rõ ràng
  - Chi tiết từng chặng: khoảng cách & thời gian ước tính
- 🔄 **Realtime feedback qua WebSocket**
  - Đang geocode
  - Đang tính toán
  - Hoàn tất / Lỗi

---

## 🛠️ Công nghệ sử dụng

### Backend
- **Spring Boot**
- **WebSocket**

### Frontend
- **HTML, CSS, JavaScript**
- **Leaflet.js**

### API & Dịch vụ bản đồ
- **Nominatim** – Geocoding (địa chỉ → tọa độ)
- **OSRM** – Tính khoảng cách & thời gian theo đường bộ

### Thuật toán
- **Brute-force / Backtracking** cho TSP (số điểm nhỏ)
- **Greedy (Nearest Neighbor)** cho TSP (số điểm lớn)

---

## 🎯 Mục tiêu dự án

- Ứng dụng bài toán **Travelling Salesman Problem (TSP)** vào bài toán thực tế
- Kết hợp **thuật toán + bản đồ + realtime UI**
- Mang lại trải nghiệm người dùng trực quan, dễ sử dụng

---

## 📌 Ghi chú

- Ứng dụng được tối ưu cho khu vực **Hà Nội**, nhưng vẫn có thể dùng cho khu vực lân cận
- Độ chính xác phụ thuộc vào dữ liệu từ **Nominatim** và **OSRM**

---

💡 *My Journey – Đi đúng đường, tiết kiệm thời gian.*
