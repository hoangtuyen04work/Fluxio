# Fluxio · Nhóm 9 · Phân công học và nghiên cứu

Đây là phân công đề xuất theo thứ tự tên trên slide bìa. Các phần dưới đây là việc cần chuẩn bị cho buổi bảo vệ, không phải xác nhận ai đã viết mã.

| Thành viên | Trọng tâm nghiên cứu | Slide trình bày |
|---|---|---|
| Hoàng Hữu Tuyền | Bài toán, cách chia tệp, Mốc 1 và kiểm tra tệp lớn | 1–8, 25–26 |
| Hứa Đức Sáng | Mốc 2, 3 và 4, từ lập lịch đến lưu tiến độ | 9–14 |
| Bùi Thanh Quân | Mốc 5 và 6, xử lý lỗi và điều khiển tác vụ | 15–18, 23–24 |
| Hoàng Phong | Mốc 7, hướng dẫn chọn tệp, khả năng áp dụng và kết luận | 19–22, 27–30 |

## Hoàng Hữu Tuyền · Tệp được chia và đọc như thế nào?

- Giải thích vì sao Normal chép tệp vào bộ nhớ đệm, khi nào Optimized đọc trực tiếp được và khi nào vẫn phải chép. Phân biệt dung lượng chép tạm với RAM.
- Đọc `LabFile.kt` ở hàm `labPartBytes`, `AndroidUploadSource.kt` ở hàm `prepare` và `FluxioClient.kt` ở hàm `uploadMultipart`.
- Thử cùng một tệp với FULL và Tắt Mốc 1. Ghi số byte chép tạm, thời gian đến lần gửi đầu nếu có trong nhật ký và tổng thời gian. Giải thích vì sao cần kiểm tra SHA-256 của tệp tải về trên hệ thống lưu trữ.
- **Chuẩn bị một sơ đồ** từ chọn tệp đến xác nhận từng phần. Trả lời được vì sao mẫu 100 MiB có 25 phần còn tệp riêng đúng 100 MiB ở chế độ tự động có 4 phần.

## Hứa Đức Sáng · Gửi nhanh hơn mà vẫn lưu đúng tiến độ

- Phân biệt số phần của tệp với số tác vụ đang chạy. Giải thích vì sao cập nhật giao diện liên tục và ghi cơ sở dữ liệu quá thường xuyên có thể làm tăng chi phí.
- Đọc `runPartQueue` và `UploadMeter` trong `AndroidUploadPolicy.kt`, sau đó đọc `MultipartResumePlanner.verifiedPlan`. ACK là xác nhận máy chủ đã nhận một phần. Room là thư viện Android dùng để lưu trạng thái vào cơ sở dữ liệu cục bộ.
- Dùng mẫu 36 MiB. Lấy FULL làm mốc so sánh rồi lần lượt tắt riêng Mốc 2, 3, 4. Ghi thời gian, số lần phát tiến độ, số lần ghi tạm và số phần đã xác nhận.
- **Chuẩn bị một bảng so sánh** và giải thích vì sao thanh tiến độ đã chạy qua một phần vẫn chưa đủ căn cứ để bỏ qua phần đó khi tải tiếp.

## Bùi Thanh Quân · Điều gì xảy ra khi bị gián đoạn?

- Phân biệt máy chủ trả lỗi 503 với thiết bị mất mạng. Phân biệt rời màn hình, tạm dừng, tiếp tục và hủy. Giải thích cách ngừng cả yêu cầu HTTP đang chạy.
- Đọc `UploadRecovery` trong `AndroidUploadHttp.kt`, `UploadExecution.stop` và `UploadService` trong `UploadExecution.kt`.
- Thực hành hai lượt riêng trên mẫu 36 MiB. Lượt đầu bật thử lỗi 503 và đếm lần thử lại. Lượt sau tắt lỗi, tạm dừng sau vài phần rồi tiếp tục. Đối chiếu số byte được dùng lại và số byte gửi thêm với tổng dung lượng.
- **Chuẩn bị hai màn demo** và một ảnh dự phòng cho mỗi lượt. Trả lời được vì sao lỗi 503 không chứng minh ứng dụng phát hiện mất mạng.

## Hoàng Phong · Người dùng chờ bao lâu trước khi tải?

- Giải thích cách Android Runtime (ART) dùng Baseline Profile để biên dịch trước các đoạn mã thường chạy. Đọc `FluxioBenchmark.kt` và `bq-work/Run-AndroidArt.ps1`.
- Dùng kết quả slide 21 để so hai chế độ trên cùng APK Optimized. Tách thời gian mở lạnh khỏi thời gian từ lúc bấm Thực nghiệm Android đến khi màn hình sẵn sàng. Nêu cả kết quả mở lạnh chậm hơn.
- Thực hành slide 22 với một tệp riêng, đổi từ tự động sang 1 MiB mỗi phần. Bàn giao cho Quân sau khi chuyển lại mẫu 36 MiB. Khi kết luận, lấy một ví dụ dự án có thể áp dụng và một điều kiện cần đo lại trên điện thoại thật.
- **Chuẩn bị bảng hai chỉ số** và câu trả lời vì sao tổng thời gian tải không đánh giá được Mốc 7.

## Cả nhóm cùng chuẩn bị

1. Đọc [slide](Fluxio-30-slide-v2.pptx), [lời thuyết trình](Fluxio-Loi-thuyet-trinh-30-slide-v2.docx) và [hướng dẫn demo](../bq-demo-7/HUONG-DAN.md). Mỗi người tự giải thích mục tiêu đề tài và sự khác nhau giữa Normal với Optimized trong 30 giây.
2. Khi so tốc độ, giữ nguyên thiết bị, tệp, cách chia và trạng thái lỗi. Chạy lần lượt, xuất CSV và ghi rõ cấu hình. Phân biệt số liệu đo mới với số liệu có sẵn trên slide.
3. Tập theo thứ tự **Tuyền → Sáng → Quân → Phong → Quân → Tuyền → Phong**. Tuyền và Sáng hỏi chéo về đọc tệp, lập lịch và xác nhận. Quân và Phong hỏi chéo về lỗi mạng, vòng đời và cách đo thời gian chờ.
4. Mỗi người mang một hình hoặc bảng, một dẫn chứng từ mã nguồn và một hạn chế của kỹ thuật. Nếu chưa chạy được phép đo, dùng số liệu có sẵn và nêu rõ nguồn.
