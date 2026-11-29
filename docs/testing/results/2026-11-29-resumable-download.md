# Kiểm thử download tiếp tục sau gián đoạn — 2026-11-29

## Môi trường và tệp thử

- Android Emulator `Medium_Phone`, API 37, app `com.example.fluxio` bản debug sau khi nối `ResumableDownloadEngine` với nút Download.
- Backend chạy trên host `http://10.0.2.2:8080/`; PostgreSQL và MinIO là hạ tầng E2E hiện có.
- File ID `b9e749a4-9801-4780-a265-b973367fe33e`, kích thước 104.857.600 byte.
- SHA-256 của tệp nguồn trong emulator: `20492a4d0d84f8beb1767f6616229f85d44c2827b64bdbfb260ee12fa1109e0e`.

## App bị force-stop giữa lúc download

1. Chọn Download and restore, tạo đích `/sdcard/Download/restored-file`.
2. App lưu `fileId`, URI đích, `objectVersion` và `sizeBytes` trong `fluxio-download-recovery`.
3. Gọi `am force-stop com.example.fluxio` khi đích đã có 64.501.463 byte.
4. Mở app và đăng nhập lại. App tự dùng URI đã lưu; file tăng từ 64.501.463 lên 69.790.319 byte rồi đạt 104.857.600 byte.
5. SharedPreferences pending trở thành rỗng. SHA-256 của file đích trùng tệp nguồn.

**Kết quả: PASS.** Quan sát kích thước file không bị đặt lại và checksum cuối khớp. Phần mã dùng HTTP Range từ độ dài hiện tại của file đích.

## Mạng bị ngắt rồi khôi phục

1. Tạo đích mới `/sdcard/Download/restored-file (1)` cho cùng File ID.
2. Trong khi đang tải, bật chế độ máy bay và tắt Wi-Fi/data bằng ADB. File dừng ở 39.799.575 byte; sau 7 giây vẫn cùng kích thước và UI hiển thị tác vụ đang chạy.
3. Tắt chế độ máy bay, bật Wi-Fi/data. File tăng lên 47.146.159 byte, sau đó đạt 104.857.600 byte.
4. SharedPreferences pending trở thành rỗng. SHA-256 của file đích trùng tệp nguồn.

**Kết quả: PASS.** App giữ phần đã ghi, chờ lỗi mạng tạm thời, lấy download ticket mới và tiếp tục từ offset còn thiếu.

## Phạm vi và giới hạn

- Download đang tiếp tục theo **byte offset** bằng HTTP Range, không tạo các part tải xuống song song. Byte đã được ghi không phải tải lại nếu phiên bản file nguồn không đổi.
- Khi backend trả `objectVersion` hoặc kích thước khác bản đã lưu, engine xóa nội dung đích dở và tải lại từ byte 0.
- Nếu URI đích mất quyền ghi hoặc provider không hỗ trợ truy cập ngẫu nhiên, tác vụ dừng với lỗi đích; cần chọn lại tệp đích.
- Khi người dùng chủ động hủy, trạng thái pending bị xóa. Khi app bị đóng, người dùng cần mở lại và đăng nhập; app tự tiếp tục từ đó.
- Hai lượt E2E trên không đo băng thông hay lượng byte mạng tiết kiệm được; chúng xác nhận hoàn tất và tính đúng đắn của file đầu ra.
