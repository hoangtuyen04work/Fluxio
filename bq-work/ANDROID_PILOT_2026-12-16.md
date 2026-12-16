# Đối chứng tải tệp trên Fluxio Android

Ngày 16/12/2026 · Nhánh bq-dev · [Biểu đồ tương tác](../bq-results/bq-Android-24MiB.html) · [CSV gốc](../bq-results/bq-Study-992a9a60.csv) · [Chạy lại](ANDROID_DEMO.md)

**Trong bốn cặp đo trên máy ảo, Optimized tải xong sớm hơn và dùng ít thời gian CPU hơn ở cả bốn cặp. Đổi lại, heap đỉnh lấy mẫu cao hơn trong cả bốn cặp.** Cả 20 lượt đi qua Spring Boot và MinIO đều tải lại tệp thành công và khớp SHA-256. Chỉ tám lượt thuộc nhóm đối chứng chính.

## 1. Điều kiện và cách đo

- Máy Windows 8 GB RAM chạy AVD Android 14 API 34 x86_64, ứng dụng benchmark không debuggable, Spring Boot 4 trên JDK 21, PostgreSQL 17 và MinIO 2025.5.24. Hai container tạm dùng cổng loopback riêng, không gắn volume dữ liệu cũ. ADB reverse chuyển tiếp cổng 18080 và 19000.
- `RealStackTest.roundTrip` tạo tệp MediaStore 24 MiB với seed cố định, đăng nhập, gọi `AppDiagnostics.recordUpload → FluxioClient.uploadMultipart` rồi dùng `downloadResumable` tải về và tính SHA-256. Bốn phần 6 MiB do backend cấp. Cùng buffer 64 KiB, giao thức, kiểm tra hash từng phần, máy, tài khoản, tải nền không kiểm soát. Mỗi lượt khởi động tiến trình test mới.
- Thời gian upload bắt đầu sau truy vấn metadata của bộ đo, gồm sao chép vào cache nếu có, tạo phiên, truyền và hoàn tất. Đăng nhập, tạo dữ liệu, download, so hash nằm ngoài đồng hồ. CPU là thời gian tiến trình Android. Heap lấy mẫu 100 ms. Không tính mức dùng bộ nhớ native, tổng PSS hoặc pin.
- 2 lượt làm nóng hạ tầng, 8 lượt đo AB, BA, AB, BA, 9 lượt thăm dò cấu hình Optimized và 1 lượt kiểm tra khôi phục. A là Normal, B là Optimized FULL. Cả 19 lượt đầu dùng cùng hash nguồn và không retry. Lượt cuối thay một byte có chủ đích.
- Normal là đối chứng phổ thông xây cho nghiên cứu, không phải phiên bản lịch sử. Các số dưới đây so hai gói kỹ thuật đồng thời. Tỷ lệ thay đổi được tính bằng (trung vị Optimized / trung vị Normal − 1) × 100%.

## 2. Kết quả chính

| Cặp | Thứ tự | Normal (giây) | Optimized (giây) | CPU Normal (ms) | CPU Optimized (ms) |
|---|---|---:|---:|---:|---:|
| 1 | AB | 11,153 | 7,612 | 1.919 | 875 |
| 2 | BA | 8,961 | 3,979 | 1.324 | 1.287 |
| 3 | AB | 4,241 | 1,675 | 1.621 | 916 |
| 4 | BA | 13,723 | 1,777 | 1.785 | 861 |

| Chỉ số trung vị | Normal | Optimized | Thay đổi |
|---|---:|---:|---:|
| Thời gian tải lên | 10,057 s | 2,878 s | −71,4% |
| CPU tiến trình | 1.703 ms | 895,5 ms | −47,4% |
| Heap đỉnh lấy mẫu | 5,77 MiB | 7,14 MiB | +23,8% |
| Dữ liệu sao chép vào cache | 24 MiB | 0 MiB | −100% |
| Lần phát trạng thái | 415 | 25,5 | −93,9% |
| Lần ghi tạm ước lượng tiến độ | 96 | 0 | −100% |
| Số tác vụ đồng thời lớn nhất | 1 | 4 | +3 tác vụ |

Trung vị mức tiết kiệm khi trừ theo từng cặp là 4,2615 giây. Chỉ số này khác hiệu hai trung vị. Phạm vi thời gian rộng, từ 4,241 đến 13,723 giây ở Normal và từ 1,675 đến 7,612 giây ở Optimized. Bốn cặp chưa đủ để khẳng định mức cải thiện phổ quát.

## 3. Kỹ thuật nào đã có bằng chứng?

| Hướng | Quan sát trong cùng APK Optimized | Kết luận phù hợp |
|---|---|---|
| M1 · I/O | NO_M1 sao chép 24 MiB, FULL 0 MiB | Đọc trực tiếp loại bỏ bước sao chép với nguồn seek được. Chưa thể nói tiết kiệm RAM. |
| M2 · Lập lịch | NO_M2 đạt 1 tác vụ, FULL đạt 4 | Đã chứng minh thay đổi mức đồng thời. Bốn phần chưa kiểm tra vượt ranh giới 32 phần trên thiết bị. |
| M3 · Tiến độ | NO_M3 phát 391 lần, hai lượt FULL phát 36 và 17 lần | Giảm số lần phát. Cần đo khung hình thật trong Compose trước khi nói giảm giật. |
| M4 · Room | NO_M4 ghi tạm 96 lần, FULL 0 | Cả hai vẫn ghi ACK và đối soát. Số lần ghi tạm không đại diện tổng số giao dịch hay số ghi vật lý. |
| M5 · Retry | NO_M5 và FULL đều không thử lại | Chưa có bằng chứng so sánh khi lỗi. ADB reverse dùng loopback, bỏ qua nhánh chờ mạng. |
| M6 · Hủy và phục hồi | RESUME hoàn tất đúng sau khi dừng coroutine, thay byte và tạo client mới | Đã kiểm chứng đường phục hồi có kiểm soát. Chưa đo độ trễ hủy trên thiết bị hoặc chạy nền độc lập. |

Hai lần FULL thăm dò kéo dài 5,137 và 1,425 giây. Chênh lệch này lớn, mỗi NO_Mx chỉ có một mẫu. Không cộng các chênh lệch để giải thích mức 71,4%. Không chọn riêng lần nhanh nhất để thuyết trình.

## 4. Demo sửa tệp nhưng kích thước giữ nguyên

1. Dùng một worker ở bước chuẩn bị để dừng sau đúng hai ACK. Ghi SHA-256 của từng phần vào Room khi truyền, không đọc trước toàn bộ tệp ở lượt mới.
2. Sửa byte đầu, giữ nguyên URI và 24 MiB. Client mới lấy danh sách từ server, kiểm tra ETag, độ dài, bằng chứng ACK cục bộ và SHA-256 đọc lại theo từng vùng.
3. Phần 1 thay đổi nên gửi lại. Phần 2 còn nguyên nên dùng lại. Phần 3–4 còn thiếu. Kết quả quan sát được là **3 PUT thành công, 18 MiB gửi ở lượt tiếp tục, 24 MiB xác nhận và hash toàn tệp tải về khớp nguồn mới**. Không tính thời gian lượt này vào so sánh upload mới.
4. Chi phí là CPU băm lúc truyền và đọc lại vùng đã xác nhận lúc khôi phục. Khi không thể xác minh một phần, ứng dụng gửi lại phần đó. Chưa đảm bảo tính bất biến nếu nguồn bị sửa trong lúc đang truyền. Khi đã lưu yêu cầu complete, cơ chế phát lại ưu tiên xử lý kết quả của phiên trước.

## 5. Kiểm tra và tái lập

- Gradle build hai bản, lintVital và 42/42 unit test mỗi bản. Hai bài kiểm tra Android hồi quy mỗi bản đều đạt. Maven package dùng -DskipTests. Chưa chạy bộ unit test backend.
- Dùng `./bq-work/Measure-AndroidPilot.ps1 -Path ./bq-results/bq-Study-992a9a60.csv` để tính lại. Bảng HTML chứa ảnh chụp dữ liệu của lần đo này.
- SHA-256 của APK Normal là `A7A3D57797180E4DA9738D4F66A3B7D8451110D104CC5B19F2A9972BF1C818F7`. APK Optimized là `E566C6519AC5A2824CD4977D321AB33263C0B1753140FC9C60835EFC9EF2330B`.
- Bước tiếp theo là đo UI với Perfetto trên cùng hành trình, kiểm tra mất mạng ngoài loopback, hủy lúc chờ phản hồi, mất quyền URI, kill process rồi mở lại. Lặp trên điện thoại thật nếu có. Chưa kết luận về điện thoại, pin, sóng di động hoặc độ mượt.
