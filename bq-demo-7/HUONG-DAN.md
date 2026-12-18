# Thử tệp trên máy với Fluxio

1. Mở máy ảo Android. Trong PowerShell tại thư mục này, chạy `.\Demo.ps1 -Install`. Giữ cửa sổ mở cho đến khi thử xong. Nếu đã cài đúng hai APK đi kèm, chỉ cần chạy `.\Demo.ps1`.
2. Nếu tệp ở Windows, kéo tệp vào cửa sổ máy ảo rồi mở **Downloads** trong trình chọn tệp Android.
3. Mở Normal hoặc Optimized → **Thực nghiệm Android** → **Chọn tệp trên máy**. Chọn một tệp không nhạy cảm. Xem tên, dung lượng và số phần trước khi bấm **Chạy thử tệp đã chọn**.
4. Bấm **Tự động** để đổi sang kích thước cố định. Khi so sánh, dùng cùng tệp, cùng cách chia và cùng trạng thái thử lỗi 503. Chạy lần lượt và xuất CSV trước khi thoát.

**Tự động** chia dung lượng cho 4, làm tròn lên theo byte, giới hạn từ 5 đến 32 MiB mỗi phần. **Thủ công** cho phép 1, 4, 5, 8, 10, 16 hoặc 32 MiB. Phần cuối chỉ chứa dữ liệu còn lại. Tệp phải có kích thước xác định từ 1 byte đến 5 GiB. Normal cần thêm chỗ để sao chép tệp. Optimized cũng có thể cần bộ nhớ đệm nếu nguồn không hỗ trợ đọc trực tiếp.

**Quay lại tệp mẫu** để lặp lại bài đo cũ. Các mẫu 10, 36, 100, 500 và 1024 MiB lần lượt dùng phần 1, 1, 4, 10 và 16 MiB.

Máy ảo gửi dữ liệu qua HTTP đến máy chủ thử trên máy tính. Máy chủ chỉ giữ thông tin phiên và mã SHA-256 từng phần trong bộ nhớ, không tạo bản tải xuống. Giữ máy chủ chạy nếu cần tạm dừng rồi tiếp tục. Nút chọn tệp thuộc phòng thử, độc lập với luồng tải có đăng nhập. Mốc 7 vẫn đo riêng bằng Macrobenchmark.
