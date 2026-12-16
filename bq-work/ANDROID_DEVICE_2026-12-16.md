# Fluxio Android · Khung hình, mất mạng và phục hồi

16/12/2026 · Nhánh bq-dev · [Xem biểu đồ](../bq-results/bq-Android-device.html) · [Cách tái lập](ANDROID_DEMO.md) · [Thử nghiệm MinIO trước đó](ANDROID_PILOT_2026-12-16.md)

Trên máy ảo Android 14, gộp tiến độ giảm thời gian xử lý các khung chậm. Theo dõi kết nối giúp giảm số lần gọi HTTP lúc ngoại tuyến. Truyền lệnh hủy tới OkHttp giúp ứng dụng thoát sớm khi máy chủ không trả lời. **Tỷ lệ khung vượt hạn vẫn cao. Ứng dụng có thể tiếp tục phiên khi mở lại nhưng chưa có tác vụ nền độc lập.**

## Phạm vi đối chứng

- AVD API 34 x86_64, màn hình 720 × 1280, hai lõi ảo, chạy trên máy Windows RAM 8 GB. Cùng APK Optimized benchmark. FULL bật đủ sáu chính sách. NO_M3, NO_M5, NO_M6 lần lượt tắt một cơ chế trong cùng APK. Đây là các bài thử riêng với đầu vào có kiểm soát. Không cộng số liệu vào 20 lượt đo cũ.
- Unit test 42/42 mỗi flavor. Kiểm thử hồi quy Android 2/2 mỗi flavor, gồm phát lại complete sau HTTP 401 ngay cả khi tệp nguồn đã bị xóa. Gradle kiểm tra lintVital khi build. Đợt này không chạy lại Spring Boot hoặc MinIO. Máy chủ thử chỉ kiểm tra hành vi Android.
- SHA-256 APK Normal `2808225D779733D310228152BA4826A4D83BB9E3ED6422A335431A2E7D39BAF1`. APK Optimized `406F9C7B625C753C5D68982F77248D60DC30BDC4DBCA4A1DE43934845D64265B`.

## M3 · Đo thẻ tiến độ Compose

**Câu hỏi.** Nếu cùng nhận 384 sự kiện ghi và 4 xác nhận trong 3 giây, gộp cập nhật trong 100 ms có cải thiện thời gian khung hình không?

`DeviceProbeTest.frames` đưa dữ liệu từ `UploadMeter` qua StateFlow vào `ActiveTransferCard` thật trong MainActivity. Chỉ thay khoảng phát tiến độ. Mỗi xác nhận vẫn phát ngay. Bỏ hai lượt làm nóng rồi chạy bốn cặp đảo thứ tự. FrameMetrics cung cấp TOTAL_DURATION và DEADLINE cho từng khung. Mỗi P95 dùng thứ hạng làm tròn lên, sau đó lấy trung vị P95 của bốn lượt.

| Chỉ số | NO_M3 | FULL |
|---|---:|---:|
| Lần phát mỗi lượt | 389 | 34 |
| Trung vị P50 của thời gian khung | 61,26 ms | 22,87 ms |
| Trung vị P95 của thời gian khung | 117,94 ms | 59,59 ms |
| Khung vượt deadline trong bốn lượt | 224/276 (81,2%) | 94/120 (78,3%) |
| Báo cáo FrameMetrics bị bỏ trong cửa sổ đo | 0 | 0 |

P95 thấp hơn ở cả bốn cặp. Khi giảm số lần cập nhật, thẻ cần vẽ ít khung hơn. Vì vậy phải so cả mẫu số và thời gian từng khung. Tỷ lệ vượt deadline chỉ giảm khoảng 2,8 điểm phần trăm theo số liệu chưa làm tròn. Không suy ra FPS hoặc độ mượt trên điện thoại. Bài thử phát lại sự kiện theo thời gian, chỉ hiển thị thẻ tiến độ, không chạy upload thật song song.

[CSV M3](../bq-results/bq-M3-589cbfa4.csv) · [Vết Perfetto](../bq-results/bq-M3-589cbfa4.perfetto-trace). Vết có dấu mốc bq-progress-2 đến bq-progress-9 của cả tám lượt đo. Dấu mốc lượt làm nóng số 0 đã bị ghi đè trong bộ đệm vòng. Bảng số liệu tính từ FrameMetrics.

## M5 · Mất kết nối

`DeviceProbeTest.network` bật chế độ máy bay chỉ trong AVD, chờ activeNetwork biến mất rồi gọi PUT 64 KiB tới máy chủ trên 10.0.2.2. Yêu cầu bật lại mạng sau 7,5 giây. Mỗi lần phát hiện kết nối trở lại có độ trễ riêng. Sau lệnh khôi phục, test lấy mẫu activeNetwork mỗi 20 ms khi bộ lập lịch cho phép. Đường truyền không dùng ADB reverse.

| Cấu hình | Số lần gọi khi ngoại tuyến | Thời gian thấy mạng trở lại (ms) | Độ trễ sau khi thấy mạng tới PUT thành công (ms) |
|---|---|---|---|
| NO_M5 | 3 và 3 | 12.908 và 11.472 | 2.746 và 3.657 |
| FULL | 1 và 1 | 13.813 và 13.594 | 1.117 và 159 |

Với hai cặp đảo thứ tự, trung vị chờ sau khi nhận thấy mạng giảm từ 3.201,5 xuống 638 ms. Tổng thời gian tính từ lần gọi đầu giảm từ 15.392 xuống 14.342,5 ms. FULL sử dụng backoff và NetworkCallback cùng lúc nên chưa tách riêng đóng góp của hai thành phần. Số lượt gọi là số lần bắt đầu thao tác HTTP, không đo số gói trên đường truyền. [CSV M5](../bq-results/bq-M5-160de5c0.csv)

## M6 · Hủy trong khi chờ phản hồi

Máy chủ TCP trên AVD nhận trọn 64 KiB nhưng không trả header. Hai cấu hình cùng timeout đọc 1.500 ms dành riêng cho test. `DeviceProbeTest.cancellation` đo từ trước cancelAndJoin đến khi coroutine kết thúc, sau đó kiểm tra đầu bên kia nhận EOF.

| Chỉ số | NO_M6 | FULL |
|---|---:|---:|
| Trung vị của 4 lần hủy | 1.497,94 ms | 10,30 ms |
| Khoảng quan sát | 1.469,23–1.588,19 ms | 3,86–23,43 ms |
| Call.isCanceled trả về true | 0/4 | 4/4 |

Không gọi Call.cancel khiến lệnh đọc socket thường chờ tới timeout. FULL đăng ký hủy trước khi thực thi Call. Phép đo không gồm thao tác bấm nút, yêu cầu DELETE phiên, thời gian giao diện cập nhật hoặc lỗi máy chủ khi abort. [CSV M6](../bq-results/bq-M6-589cbfa4.csv)

## Kiểm chứng dừng tiến trình và mất nguồn

Lượt thử đầu gặp tình trạng máy chủ thử đóng kết nối sau phản hồi. Đã đặt giao thức HTTP/1.1 và khai báo đóng kết nối tường minh. Lượt tiếp theo tạo URI MediaStore tạm, sau khi tiến trình chết Android không trả được metadata dù tệp vẫn có trong Downloads. Đã sửa thiết lập thử để chọn đúng tệp bằng ACTION_OPEN_DOCUMENT, lưu quyền đọc và kiểm tra lại quyền trong tiến trình mới như luồng ứng dụng.

- Dừng chính tiến trình thử PID 7987 ngay sau hai ACK bền vững. Tiến trình mới PID 8286 kiểm tra URI, đọc Room, đối soát SHA-256 rồi chỉ gửi 2 MiB còn thiếu trên tổng 4 MiB. Máy chủ thử giữ các phần trong bộ nhớ, kiểm tra từng hash, từ chối PUT trùng và chỉ nhận complete khi đủ bốn phần. Số tệp staging còn sót giảm từ 1 xuống 0. [CSV khởi động lại](../bq-results/bq-RESTART-4d744f18.csv)
- Bài riêng xóa tệp thử sau một ACK, nhận SourceFailure rồi xác minh có thể xóa trạng thái chờ khi bỏ phiên. Khi complete đã được gửi, ứng dụng ưu tiên phát lại cùng khóa và payload, không cần mở nguồn. [CSV mất nguồn](../bq-results/bq-SOURCE-55017e45.csv)
- Tiến trình mới được khởi chạy chủ động. Chưa kiểm tra thu hồi quyền trên URI còn tồn tại, đăng nhập lại từ giao diện với backend thật sau kill hoặc hiệu năng trên điện thoại thật. Nút Tiếp tục và Bỏ phiên đã nối vào ViewModel, kiểm thử hiện xác minh lớp client, chưa tự động bấm hai nút.
