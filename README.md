# FTP Client-Server Application

Ứng dụng FTP cho phép gửi và nhận file giữa các user qua server.

## 🚀 Cách chạy

### 1. Khởi động Server
Chạy: **`FTPServerGUI`**
- Server tự động khởi động trên cổng **2121**

### 2. Khởi động Client
Chạy: **`FTPClientGUI`** (có thể mở nhiều cửa sổ cho nhiều user)

## 📋 Chức năng chính

### Server
- Khởi động/dừng server qua GUI
- Hiển thị log hoạt động
- Quản lý user online

### Client
- **Đăng nhập**: Kết nối với IP, Port, Username, Password
- **Gửi file**: Chọn file → Nhập tên người nhận → Gửi
- **Nhận file**: Xem danh sách file đã nhận → Tải về

## 🛠️ Tiện ích

- ✅ Hệ thống inbox tự động cho mỗi user
- ✅ Tự động tạo user mới khi đăng nhập
- ✅ Hỗ trợ nhiều user đồng thời
- ✅ Progress bar cho upload/download
- ✅ Log chi tiết mọi hoạt động

## 💡 Sử dụng nhanh

1. Chạy `FTPServerGUI` → Server tự động khởi động
2. Chạy `FTPClientGUI` (User 1) → Đăng nhập với username: `user1`
3. Chạy `FTPClientGUI` (User 2) → Đăng nhập với username: `user2`
4. User 1: Chọn file → Nhập "user2" → Gửi
5. User 2: Click "Làm mới" → Chọn file → Tải về

## ⚠️ Lưu ý

- Server phải chạy trước khi client kết nối
- User phải đang online để nhận file ngay lập tức
- File được lưu tại: `{user.home}/ftp_server/{username}/inbox/`
