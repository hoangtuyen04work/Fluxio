# Fluxio · Thực nghiệm ngay trên Android

Hai APK benchmark dùng cùng màn hình và cùng dữ liệu mẫu. Bản Normal dùng REFERENCE cố định. Optimized cho phép chọn cấu hình trong màn hình thử. Không cần tài khoản, Spring Boot hay MinIO cho bài này. Chỉ APK benchmark có nút mở phòng thử. Tải tệp cá nhân vẫn cần đăng nhập máy chủ ứng dụng.

## Chạy demo bằng tay

Bản bàn giao nằm trong [bq-demo-7](../bq-demo-7/HUONG-DAN.md). Có thể chọn tệp trên máy và đặt kích thước phần tự động hoặc thủ công. Nút Tệp mẫu cho phép chọn 10, 36, 100, 500 MiB hoặc 1 GiB. Cấu hình lần lượt chia thành 10 × 1, 36 × 1, 25 × 4, 50 × 10 và 64 × 16 MiB. Đây là quy ước dành riêng cho máy chủ thử. Chọn lại 36 MiB để chạy kịch bản dưới đây.

1. Dùng AVD API 34 có kết nối đến máy tính qua 10.0.2.2. [Build benchmark](ANDROID_DEMO.md) rồi cài hai APK. Trong PowerShell tại thư mục gốc, chạy lệnh dưới đây và giữ cửa sổ mở trong lúc demo. Máy chủ Python chỉ lắng nghe trên 127.0.0.1 của máy tính. Dừng bằng Ctrl+C sau khi hoàn tất các phiên.

   ```powershell
   python -B .\bq-work\bq_device_fixture.py
   ```
2. Mở Fluxio Normal, chọn **Thực nghiệm Android · Normal**. Tắt **Thử lỗi HTTP 503**, bấm **Chạy thử 36 MiB**. Quan sát tác vụ và số phần nào đã được xác nhận. Cuộn xuống, mở **Xem chi tiết M1–M6**, xuất CSV trước khi thoát. Làm lại với Fluxio Optimized và chọn FULL. Nếu Android hỏi quyền thông báo, cho phép để kiểm tra thông báo truyền tệp.
3. Trên Optimized, chọn **NO_M2**, **TWO_WORKERS** và **FULL** để chạy 1, 2, 4 tác vụ. Các lựa chọn NO_M1 đến NO_M6 tắt từng nhóm cơ chế tương ứng. So cùng điều kiện và cùng kịch bản. Tệp nguồn do ứng dụng tạo trước khi bắt đầu đồng hồ, trong cache riêng. Cột stagedBytes chỉ tính bản sao trung gian do AndroidUploadSource tạo thêm.
4. Bật **Thử lỗi HTTP 503** cho cả hai. Máy chủ từ chối đúng lần xin URL đầu tiên của phiên mới. Đối chiếu số lần thử lại và tổng thời gian chờ đã lên lịch. Tắt sau khi thử. Đây là lỗi HTTP có kiểm soát, khác với bài mất mạng bằng chế độ máy bay.
5. Trên FULL, chờ vài phần chuyển xanh. Bấm **Tạm dừng** rồi **Tiếp tục**. Trong kết quả của lượt tiếp tục, so lượng đã dùng lại với số byte gửi trong lượt. Nếu bấm **Hủy**, ứng dụng yêu cầu bỏ phiên. Đừng dừng máy chủ giữa hai bước vì máy chủ thử giữ phiên trong RAM.
6. Khi đang truyền trên FULL, bấm Home, kiểm tra thông báo, sau đó quay lại. Thông báo hiển thị phần trăm theo byte được xác nhận. Thanh trong ứng dụng gồm cả byte đã đưa vào luồng gửi và chưa được xác nhận. Dịch vụ tiền cảnh dùng cho lượt đã bắt đầu khi ứng dụng hiển thị. Dừng tiến trình và force-stop là kịch bản khác.
7. Xuất CSV cho mỗi APK trước khi thoát. Lịch sử trong màn hình thuộc phiên hiện tại, tối đa 50 mục. Không dùng tên tệp, URI, mã đăng nhập, URL ký hay tài khoản trong CSV này.

## Cách đọc số liệu

| Nhóm | Quan sát | Giới hạn |
|---|---|---|
| M1 | stagedBytes và peakHeapBytes | Heap được lấy mẫu 100 ms, không phải tổng RAM. |
| M2 | peakWorkers, durationMs và sơ đồ phần | Màu vàng là tác vụ xử lý phần, xanh là ACK đã lưu. Tối đa 96 phần đầu trên sơ đồ, bộ đếm vẫn tính toàn bộ. |
| M3 | publications, đường tốc độ khi truyền | StateFlow có thể gộp sự kiện. Cần FrameMetrics riêng để đánh giá độ mượt. Biểu đồ chia lại thang theo đỉnh của 30 mẫu gần nhất. |
| M4 | progressWrites và confirmedParts | Chỉ ghi tạm mới tính vào progressWrites. Cả hai vẫn lưu ACK. |
| M5 | retries và scheduledWaitMs | Thời gian chờ được lên lịch, chưa gồm chờ NetworkCallback hoặc sai số bộ lập lịch. |
| M6 | foreground, resumed, reusedBytes, stopMs | stopMs đo từ yêu cầu dừng đến khi thoát khối truyền có ghi log, trước DELETE. NO_M6 đổi cả quyền sở hữu tác vụ lẫn chuyển lệnh hủy tới HTTP. |

Biểu đồ lấy mẫu khoảng 500 ms khi giao diện hiển thị. Cột xanh tính tốc độ theo chênh lệch attemptedBytes, có thể gồm dữ liệu gửi lại. Đường vàng là trung bình 3 giây có trọng số theo độ dài thực của từng khoảng, cùng dùng trục MiB/s và cửa sổ 15 giây. CPU mỗi mẫu là thời gian CPU tiến trình giữa hai lần lấy mẫu. CPU trong kết quả là tổng thời gian CPU của lượt truyền. Trên API 31 trở lên, bảng đếm khung có TOTAL_DURATION lớn hơn DEADLINE của chính khung đó. Đếm lại khi mở lại bảng. Khung bị mất báo cáo được nêu riêng. Không dùng các lượt có 503, tạm dừng hoặc tiếp tục để kết luận tốc độ tải mới.

## Chạy kiểm thử tự động

Dùng AVD dùng một lần tên bq-fluxio và hai APK AndroidTest đi kèm, PowerShell 7, Python 3 và adb. Tắt máy chủ demo bằng tay trước vì script tự mở và dừng một phiên riêng. Thay serial cho đúng AVD.

```powershell
.\bq-work\Run-AndroidLab.ps1 -Serial emulator-5584 -Install
```

Mặc định suite gồm FULL có lỗi 503, tạm dừng và tiếp tục FULL, TWO_WORKERS có lỗi 503 và Normal có lỗi 503. Có thể chạy riêng với -Case optimized, resume, two hoặc normal. Ảnh màn hình và CSV được lưu vào thư mục bq-results/bq-lab-<mã lượt>. Đây là kiểm thử chức năng có ảnh chụp, không phải các cặp đo hiệu năng. Không trộn với các phép đo đã công bố cho APK cũ.

Thêm tham số `-Case pair -SizeMiB 100 -CleanUpload` để chạy cặp Normal và FULL không gây lỗi. Thay `pair` bằng `reverse` để đảo thứ tự. Dung lượng hợp lệ là 10, 36, 100, 500, 1024. Mỗi lệnh cho một cặp, cần lặp và đảo thứ tự trước khi suy rộng.
