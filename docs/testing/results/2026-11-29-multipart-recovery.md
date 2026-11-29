# Kiểm thử tiếp tục multipart sau sự cố — 2026-11-29

## Hành vi được triển khai

- Android lưu `uploadId`, URI file, kích thước part và idempotency key vào SharedPreferences trước khi gửi dữ liệu.
- Mỗi lần tiếp tục, app gọi `GET /api/v1/uploads/{uploadId}/parts`. Backend lấy danh sách part từ MinIO; app kiểm tra số part và kích thước, chỉ xin URL cho part chưa có.
- Lỗi kết nối, HTTP 403/408/429/5xx được chờ và thử lại. HTTP 401 yêu cầu đăng nhập lại; 404 và lỗi 4xx vĩnh viễn dừng thay vì lặp vô hạn.
- Nếu app bị đóng, sau khi người dùng mở app và đăng nhập lại, app tự dùng phiên và quyền đọc URI đã lưu để tiếp tục. Không lưu mật khẩu hoặc token đăng nhập trên đĩa.
- Người dùng chọn Hủy thì trạng thái pending cục bộ được xóa.

## Test thật trên Android Emulator

Thiết bị: `Google sdk_gphone64_x86_64`, API 37. File: `one2one-test-file-100mb.bin`, 104,857,600 byte. PostgreSQL và MinIO chạy trong Docker; backend chạy trên host.

### PostgreSQL tạm dừng, dữ liệu giữ nguyên

- `runId=4080df6e-0d80-459f-89d2-84d1fb8fb564`, `uploadId=c65eff28-2e8d-4f78-b2fa-511a9dd57fa2`.
- PostgreSQL bị `docker pause` trong lúc part được gửi tới MinIO, rồi `docker unpause` sau 80 giây. Docker xác nhận PostgreSQL trở lại `healthy`.
- Request `list_parts` chờ khoảng 25 giây và hoàn thành sau khi DB hồi phục. Trace ghi `reconcile confirmed=4;missing=0`, tiếp theo `complete_ok` và `run_end status=SUCCESS`.
- Lượt này chứng minh app không tạo phiên mới hoặc gửi lại part đã tồn tại sau khi DB hồi phục. Nó không ép một request thất bại hẳn vì request đang chờ đã trả lời sau khi DB mở lại.

### App bị force-stop sau khi một part đã hoàn tất

- Lượt đầu `runId=04270b7f-3fa4-46e2-ac51-ae86d14f0f26`; cùng `uploadId=611490c1-90b8-4c21-bd99-c95443fe7da8`. Trace ghi `part_ok,4` cho part 4 MiB trước khi `am force-stop`.
- SharedPreferences còn lưu URI, `uploadId`, `partSizeBytes=33554432` và `partCount=4`.
- Sau khi mở app và đăng nhập lại, lượt tiếp tục `runId=2b9f1230-179c-4025-9ab8-22dca90a15fd` dùng chính `uploadId` trên. Trace ghi `reconcile confirmed=1;missing=3`, chỉ kết nối cho part 1, 2, 3; không gửi lại part 4.
- Lượt tiếp tục ghi `complete_ok`, `run_end status=SUCCESS`; SharedPreferences pending trở thành rỗng.

## Giới hạn

- Cần DB hồi phục với dữ liệu phiên còn nguyên và multipart upload trên MinIO chưa hết hạn/bị abort.
- Sau khi app bị kill hoặc token hết hạn, người dùng cần mở app và đăng nhập lại; từ đó app tự tiếp tục. Chưa có worker chạy độc lập khi app chưa được mở lại.
- Chưa thử tình huống backend host bị tắt hẳn và lỗi kết nối trả về ngay; unit test `OutageRetryTest` xác nhận phân loại lỗi kết nối là có thể thử lại.
- File nguồn phải là cùng tài liệu không bị thay nội dung trong lúc tạm dừng. Bản hiện tại kiểm tra URI, tên và kích thước; chưa có checksum toàn file để phát hiện thay đổi nội dung cùng kích thước.

Log gốc: `benchmark-logs/upload-trace.csv`, `benchmark-logs/android-system.log`, `benchmark-logs/upload-performance.csv`.
