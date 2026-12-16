# Fluxio · Kịch bản demo Android trong 7 phút

**Câu hỏi nghiên cứu** — Khi giữ nguyên giao thức multipart, thay đổi cách Android đọc dữ liệu, lập lịch và cập nhật trạng thái ảnh hưởng thế nào tới thời gian truyền, độ phản hồi và tính đúng khi gặp sự cố?

## Chuẩn bị

Với APK giai đoạn 5, ưu tiên [phòng thử tại chỗ](ANDROID_LAB.md) và [ảnh chụp đối chứng](../bq-results/bq-lab-5e6fa660/index.html). Có thể thực hiện cả ba cảnh với máy chủ Python, lần lượt so Normal và FULL, đổi số tác vụ, sau đó thử 503 và tạm dừng. Xuất CSV trước khi thoát. Kết quả MinIO, LIVE và bài thử thiết bị dưới đây thuộc APK trước khi thay giao diện và thêm dịch vụ tiền cảnh. Dùng làm bằng chứng lịch sử, không gán cho bản mới.

- Mở sẵn [đối chứng hai bản](../bq-results/bq-Android-24MiB.html), [M1–M4 trong lúc truyền](../bq-results/bq-LIVE-95ce7524.html) và [mạng, hủy và phục hồi](../bq-results/bq-Android-device.html). Ba trang chạy ngoại tuyến. Giới thiệu rõ đâu là kết quả đã ghi, đâu là thao tác trực tiếp.
- Nếu demo ứng dụng trực tiếp, cài cả hai APK benchmark theo [hướng dẫn](ANDROID_DEMO.md). Dùng một thiết bị, một tài khoản thử, cùng endpoint và cùng tệp cục bộ 24 MiB có thể đọc theo vị trí. Kiểm tra còn quota, hai bản không còn phiên chờ, URL ký truy cập được. Chuẩn bị sẵn backend và MinIO trước khi lên trình bày. HTTP thử ở cổng 18081 chỉ dành cho kiểm thử tự động.
- Mở tab Tệp của tôi, kiểm tra nhãn **Normal · REFERENCE** và **Optimized · FULL**. Đối chứng Normal được xây cho nghiên cứu, dùng một tác vụ, có sao chép vào cache và ghi tiến độ tạm. Cả hai cùng buffer 64 KiB và ghi nhận từng phần đã xác nhận. Không thêm thời gian chờ để làm chậm Normal.

## 0:00–2:15 · Cùng tệp, hai APK

1. Trên Normal chọn **+ Tải lên**. Mở Tiến trình, chỉ ra số byte đã gửi và đã xác nhận. Trong lịch sử, giữ lại thời gian, lượng cache, số lần phát và lần ghi tạm. Chạy lại cùng thao tác trên Optimized. Không chạy đồng thời hai bản.
2. Mở biểu đồ MinIO. Chỉ vào từng cặp AB và BA. Đợt 24 MiB có bốn cặp, trung vị thời gian 10,057 → 2,878 giây, CPU 1.703 → 895,5 ms. Chỉ ra heap đỉnh lấy mẫu **tăng** từ 5,77 lên 7,14 MiB. Việc bỏ sao chép tệp tiết kiệm I/O, còn bốn tác vụ có thể cùng giữ nhiều bộ đệm. Chưa tách được nguyên nhân tăng heap.
3. Chỉ rõ phép kiểm tra toàn vẹn. Trong RealStackTest.roundTrip, ứng dụng tải lại và so SHA-256 ngoài khoảng đo. Nếu chỉ bấm hai lượt trên sân khấu, coi đó là minh họa. Kết luận định lượng dựa trên các lượt đã kiểm chứng.

## 2:15–4:45 · Tách tác dụng của từng kỹ thuật

Mở trang LIVE. Trong một APK Optimized, mỗi khối chạy FULL và bốn lượt tắt từng cơ chế. Bấm tiêu đề M1–M4 để mở từng đồ thị. Đọc cả bốn khối, kể cả khối có kết quả bất lợi. Đường truyền thử dùng 36 phần 1 MiB để đi qua ngưỡng 32 phần. Không so thời gian tuyệt đối với thí nghiệm MinIO 24 MiB.

| Câu hỏi cần trả lời | Chỉ vào đâu | Đoạn mã cần mở nếu giảng viên hỏi |
|---|---|---|
| M1. Bỏ bản sao trung gian tiết kiệm gì? | Ghi cache và thời gian chuẩn bị nguồn. Nguồn không seek được vẫn dùng cache. | AndroidUploadSource.prepare, open |
| M2. Bốn tác vụ có luôn nhanh hơn? | Thời gian từng khối, peakWorkers và số PUT xong khi nhận lô URL thứ hai. Cả hai dùng cùng hàng đợi. | AndroidUploadPolicy.kt, runPartQueue |
| M3. Ít sự kiện có làm khung hình nhanh hơn? | Đối chiếu publications, P95 và số khung vượt hạn trên tổng khung. So với bài phát lại 3 giây ở trang thiết bị. | UploadMeter.wrote, ack, TransfersScreen.kt, UploadDetails |
| M4. Ghi ít hơn có làm mất khả năng tiếp tục? | progressWrites chỉ đếm ghi tạm. Mở bằng chứng khởi động lại ở phần tiếp theo để kiểm tra ACK. | FluxioClient.uploadPart, RoomTransferStore.confirm, MultipartResumePlanner.verifiedPlan |

Nhấn mạnh [kết quả thực đo](ANDROID_LIVE_2026-12-16.md). M1 giảm chuẩn bị nguồn từ 1.053,5 xuống 9 ms. M2 giảm thời gian tải từ 37,387 xuống 16,473 giây. M3 giảm P95 ở 3/4 khối nhưng tỷ lệ khung quá hạn tăng từ 85,5% lên 86,9%. M4 bỏ 144 lần ghi tạm, CPU chỉ thấp hơn ở 2/4 khối.

## 4:45–6:30 · Khi mất mạng, hủy hoặc mất tiến trình

1. Mở trang thiết bị. M5 dùng chế độ máy bay trên máy ảo. Hai cặp cho thấy số lần bắt đầu HTTP lúc ngoại tuyến giảm từ 3 xuống 1. Phân biệt thời gian mạng biến mất với khoảng chờ tính từ khi Android thấy mạng trở lại. Mở UploadRecovery.run nếu cần.
2. M6 cho máy chủ nhận đủ dữ liệu nhưng chưa trả header. Gọi hủy rồi chờ coroutine kết thúc. Trung vị 1.497,94 → 10,30 ms với timeout thử 1.500 ms. Chỉ vào executeUpload và Call.cancel. Đây là thời gian dừng coroutine, chưa gồm cập nhật UI hoặc DELETE phiên.
3. Mở [CSV khởi động lại](../bq-results/bq-RESTART-4d744f18.csv). PID thay đổi, 2 MiB gửi thêm, 4 MiB xác nhận. **Hủy chủ động** yêu cầu bỏ phiên. **Kết thúc tiến trình** giữ phiên để đối soát sau khi mở lại. Không dùng nút Hủy để minh họa tiếp tục. Đổi sang [bài MinIO sửa một byte](ANDROID_PILOT_2026-12-16.md#4-demo-sửa-tệp-nhưng-kích-thước-giữ-nguyên) nếu cần giải thích tại sao không chỉ dựa vào tên và kích thước.

## 6:30–7:00 · Kết luận và giới hạn

Trên máy ảo đã thử với MinIO, hai APK khác nhau về thời gian tải và CPU, kèm chi phí heap cao hơn. Kết quả từng kỹ thuật phụ thuộc vào nguồn dữ liệu và tải hệ thống. Tách riêng bằng chứng MinIO, HTTP thử và phát lại tiến độ. Ở APK mới, FULL dùng dịch vụ tiền cảnh và đã xác nhận thêm phần khi Activity dừng. Chưa chứng minh chạy liên tục khi tiến trình bị dừng.

Nếu mạng tại lớp lỗi, mở ba trang đã lưu cùng CSV. Không thay số liệu cũ bằng một lần thử trực tiếp, không dùng giá trị trên AVD để dự báo pin hoặc tốc độ mạng di động.
