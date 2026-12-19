# Fluxio | 33 câu hỏi và trả lời khi bảo vệ

**[Câu 33 · Phân tích chi tiết bảy mốc](#cau-33)** đi theo một lượt tải mẫu 36 MiB, kèm vị trí mã nguồn, số liệu và cách trình diễn.

**Câu 01–12** trả lời các câu hỏi đã giao cho bốn thành viên trong [bản phân công](PHAN-CONG-NGHIEN-CUU.md) và phần trao đổi. **Câu 13–30** là 18 câu phản biện bổ sung. **Câu 31–32** so sánh với bản trên nhánh main trước khi triển khai bảy mốc. Khi tập nói, trả lời đoạn đầu trước. Chỉ mở dẫn chứng nếu cần giải thích sâu hơn.

Mã hiện tại được dẫn theo `bq-dev` tại `2a1c53e`, mã trước tối ưu theo `main` tại `634e637`. Số liệu thuộc từng đợt thử riêng. Kết quả ngày 16–18/12 có trước tính năng chọn tệp riêng ngày 19/12. MiB là 1.048.576 byte, GiB là 1.024 MiB.

## Phần I · Câu hỏi đã giao

### Hoàng Hữu Tuyền · Slide 1–8 và 25–26

### 01. Fluxio chia và đọc một tệp lớn như thế nào?

Ứng dụng tính vị trí bắt đầu và độ dài của từng phần. Khi gửi, mỗi tác vụ mở đúng vị trí và đọc từng khối 64 KiB. Ví dụ, mẫu 36 MiB có 36 phần, mỗi phần 1 MiB. Một phần cần 16 khối 64 KiB nếu mỗi lần đọc đủ bộ đệm.

**Phân biệt** — Phần là đơn vị máy chủ xác nhận. Khối là lượng dữ liệu ứng dụng đọc và ghi mỗi lượt.

**Đối chiếu** · [ChunkPlanner.kt · plan · dòng 10](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/ChunkPlanner.kt#L10) · [AndroidUploadSource.kt · open · dòng 28](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/AndroidUploadSource.kt#L28) · [AndroidUploadSource.kt · copyRange · dòng 115](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/AndroidUploadSource.kt#L115) · [FluxioClient.kt · uploadPart · dòng 395](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/FluxioClient.kt#L395)

### 02. Vì sao đọc trực tiếp có thể nhanh hơn? Khi nào vẫn phải chép?

Normal tạo bản sao trong thư mục tạm trước khi gửi. Optimized thử nhảy đến vị trí cần đọc bằng `Os.lseek`. Nếu nguồn hỗ trợ, ứng dụng bỏ qua bước sao chép. Nếu không định vị được, ứng dụng vẫn cần bản sao và đủ chỗ trống.

Với mẫu 36 MiB, trung vị **thời gian chuẩn bị nguồn** giảm từ 1.053,5 ms khi tắt Mốc 1 xuống 9 ms khi bật đầy đủ. Đây chỉ là thời gian chuẩn bị.

**Đối chiếu** · [AndroidUploadSource.kt · prepare · dòng 64](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/AndroidUploadSource.kt#L64) · [Đo 36 MiB · dòng 19](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/bq-work/ANDROID_LIVE_2026-12-16.md#L19)

### 03. Vì sao không chia mọi tệp thành các phần 1 MiB? Vì sao cùng 100 MiB lại có 25 hoặc 4 phần?

Phần nhỏ giúp giảm lượng cần gửi lại nếu một phần hỏng, nhưng làm tăng số yêu cầu gửi và xác nhận. Mẫu 100 MiB được đặt cố định 4 MiB/phần để lặp lại bài đo, nên có 25 phần. Với tệp riêng đúng 100 MiB, chế độ tự động chia cho 4, được 25 MiB/phần nên có 4 phần. Chọn thủ công 1 MiB sẽ có 100 phần.

**Phạm vi** — Máy chủ thử cho phép 1 MiB. Backend của luồng đăng nhập áp dụng mức tối thiểu 5 MiB cho kích thước phần dự kiến, phần cuối có thể nhỏ hơn.

**Đối chiếu** · [MainActivity.kt · sampleSizes · dòng 131](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/MainActivity.kt#L131) · [LabFile.kt · labPartBytes · dòng 14](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/LabFile.kt#L14) · [UploadApplicationService.java · create · dòng 56](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/fluxio/src/main/java/com/example/fluxio/transfer/application/UploadApplicationService.java#L56)

### 04. Đã gửi đủ số byte, tại sao còn tải về để kiểm tra SHA-256?

Hai tệp có thể cùng kích thước nhưng khác nội dung. Bài thử với Spring Boot và MinIO tải tệp về, tính mã băm SHA-256 rồi so với nguồn. Cả 20 lượt đều khớp, trong đó 8 lượt thuộc đối chứng chính. Kiểm tra này bao quát cả quá trình lưu và tải lại.

**Đối chiếu** · [RealStackTest.kt · roundTrip · dòng 58](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/androidTest/java/com/example/fluxio/RealStackTest.kt#L58) · [RealStackTest.kt · roundTrip · dòng 117](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/androidTest/java/com/example/fluxio/RealStackTest.kt#L117) · [Thử MinIO · dòng 5](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/bq-work/ANDROID_PILOT_2026-12-16.md#L5)

### Hứa Đức Sáng · Slide 9–14

### 05. Vì sao dùng 4 tác vụ? Tăng lên 100 có nhanh hơn không?

Bốn tác vụ có thể gửi các phần khác trong lúc một tác vụ chờ phản hồi. Với mẫu 36 MiB, trung vị thời gian tải giảm từ 37,387 giây khi dùng một tác vụ xuống 16,473 giây khi dùng bốn. Mã hiện giới hạn 1–4 tác vụ. Nhóm chưa thử 100 và chưa chứng minh 4 là tối ưu trên mọi máy.

**Phân biệt** — 100 phần có thể được xử lý lần lượt bởi 4 tác vụ. Số phần và số tác vụ là hai tham số riêng.

**Đối chiếu** · [AndroidUploadPolicy.kt · dòng 20](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/AndroidUploadPolicy.kt#L20) · [AndroidUploadPolicy.kt · runPartQueue · dòng 47](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/AndroidUploadPolicy.kt#L47) · [Đo 36 MiB · dòng 20](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/bq-work/ANDROID_LIVE_2026-12-16.md#L20)

### 06. Vì sao giảm số lần cập nhật giao diện? Có làm chậm truyền tệp không?

Phát trạng thái sau mỗi lần ghi khiến giao diện nhận nhiều giá trị sát nhau. Optimized gộp các cập nhật thông thường theo khoảng 100 ms, vẫn phát ngay khi máy chủ xác nhận. Ứng dụng kiểm tra thời gian trước khi phát trạng thái, không bắt luồng gửi ngủ 100 ms. Trung vị số lần phát giảm từ 615 xuống 121.

**Đối chiếu** · [AndroidUploadPolicy.kt · UploadMeter.wrote · dòng 142](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/AndroidUploadPolicy.kt#L142) · [Đo 36 MiB · dòng 34](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/bq-work/ANDROID_LIVE_2026-12-16.md#L34)

### 07. Giảm số lần lưu tiến độ có làm mất dữ liệu không? Vì sao không tin ngay thanh tiến độ?

Thanh tiến độ có thể tính cả byte ứng dụng vừa ghi vào luồng gửi. **ACK** là xác nhận máy chủ đã nhận phần đó. Khi tải tiếp, ứng dụng chỉ dùng lại phần có bằng chứng phù hợp. Phần chưa xác nhận có thể phải gửi lại.

Với 36 phần, mỗi phần 1 MiB, bản tắt Mốc 4 ghi 4 ước lượng mỗi phần, tổng cộng 144 lần. FULL bỏ 144 lần ghi tạm nhưng vẫn lưu đủ 36 ACK vào cơ sở dữ liệu Room.

**Đối chiếu** · [FluxioClient.kt · uploadPart · dòng 395](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/FluxioClient.kt#L395) · [FluxioClient.kt · uploadMultipart · dòng 296](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/FluxioClient.kt#L296) · [MultipartResumePlanner.kt · verifiedPlan · dòng 9](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/MultipartResumePlanner.kt#L9) · [Đo 36 MiB · dòng 40](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/bq-work/ANDROID_LIVE_2026-12-16.md#L40)

### Bùi Thanh Quân · Slide 15–18 và 23–24

### 08. Khi mất mạng, Fluxio làm gì? Vì sao thử lỗi 503 chưa đủ?

HTTP 503 nghĩa là máy chủ đã trả lời rằng dịch vụ tạm thời chưa sẵn sàng. Trong demo, máy chủ từ chối lần xin địa chỉ gửi phần đầu tiên. Với lỗi kết nối đủ điều kiện thử lại, Optimized chờ theo chính sách rồi kiểm tra mạng mặc định. Nếu chưa có mạng, ứng dụng đăng ký nhận thông báo khi mạng trở lại và chờ tối đa 120 giây ở bước này.

Nhóm có bài thử riêng bật chế độ máy bay trên máy ảo. Trung vị từ khi thấy mạng trở lại đến khi gửi thành công giảm từ 3.201,5 xuống 638 ms. Đây là kết quả của cả chính sách chờ và theo dõi mạng.

**Đối chiếu** · [bq_device_fixture.py · dòng 130](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/bq-work/bq_device_fixture.py#L130) · [AndroidUploadHttp.kt · UploadRecovery.run · dòng 78](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/AndroidUploadHttp.kt#L78) · [DeviceProbeTest.kt · network · dòng 260](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/androidTest/java/com/example/fluxio/DeviceProbeTest.kt#L260) · [Đo trên máy ảo · dòng 33](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/bq-work/ANDROID_DEVICE_2026-12-16.md#L33)

### 09. Rời màn hình, tạm dừng và hủy khác nhau thế nào?

- **Rời màn hình** — Optimized FULL dùng dịch vụ tiền cảnh có thông báo để tác vụ có thể tiếp tục. Normal gắn tác vụ với ViewModel. Rời màn hình không đồng nghĩa ViewModel bị hủy ngay.
- **Tạm dừng** — Dừng lượt hiện tại, giữ phiên để kiểm tra và tiếp tục.
- **Hủy** — Dừng lượt hiện tại và yêu cầu hủy phiên tải trên máy chủ.

Bài thử có đưa ứng dụng xuống nền và tạo lại màn hình. Chưa có bằng chứng ứng dụng tự chạy lại sau khi người dùng buộc dừng.

**Đối chiếu** · [MainActivity.kt · pauseUpload · dòng 379](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/MainActivity.kt#L379) · [MainActivity.kt · cancelCurrentTransfer · dòng 579](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/MainActivity.kt#L579) · [UploadExecution.kt · foreground · dòng 42](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/UploadExecution.kt#L42) · [UploadExecution.kt · start · dòng 70](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/UploadExecution.kt#L70) · [Đo tệp lớn · dòng 38](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/bq-results/bq-2026-12-16/KET-QUA.md#L38)

### 10. Vì sao đã hủy coroutine còn cần hủy yêu cầu HTTP?

Coroutine là tác vụ bất đồng bộ của Kotlin. Nếu tác vụ đang chờ một lệnh mạng trả về, chỉ hủy tác vụ có thể vẫn phải chờ. Fluxio nối sự kiện hủy với `Call.cancel()` của OkHttp để ngắt yêu cầu đang chờ.

Trong bài thử máy chủ nhận 64 KiB rồi không trả lời, trung vị của 4 lần hủy giảm từ 1.497,94 xuống 10,30 ms. Bài thử đặt thời hạn đọc riêng là 1.500 ms.

**Đối chiếu** · [UploadExecution.kt · stop · dòng 44](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/UploadExecution.kt#L44) · [AndroidUploadHttp.kt · executeUpload · dòng 57](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/AndroidUploadHttp.kt#L57) · [DeviceProbeTest.kt · cancellation · dòng 214](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/androidTest/java/com/example/fluxio/DeviceProbeTest.kt#L214) · [Đo trên máy ảo · dòng 44](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/bq-work/ANDROID_DEVICE_2026-12-16.md#L44)

### Hoàng Phong · Slide 19–22 và 27–30

### 11. Vì sao có Baseline Profile thì vào phòng thử nhanh hơn, còn mở lạnh lại chậm hơn?

Baseline Profile liệt kê những đoạn mã thường chạy để Android Runtime (ART) có thể biên dịch trước. Hai thao tác đi qua các đoạn mã khác nhau. **Nhóm đo được hai kết quả trái chiều nhưng chưa xác định được nguyên nhân mở lạnh chậm hơn.** Hai vòng trên máy ảo chưa đủ để quy nguyên nhân cho profile hay khẳng định ứng dụng luôn mở nhanh hơn.

| Trung vị, từ không dùng sang có dùng profile | Vòng 1 | Vòng 2 đảo thứ tự |
|---|---:|---:|
| Mở lạnh đến khung hình đầu | 2.474,07 → 2.511,67 ms | 1.588,84 → 1.700,51 ms |
| Vào phòng thử | 329,75 → 169,46 ms | 248,07 → 179,22 ms |

Thời gian vào phòng thử giảm 48,6% và 27,8%. Thời gian mở lạnh tăng 1,5% và 7,0%.

**Đối chiếu** · [FluxioBenchmark.kt · collect · dòng 28](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/macrobenchmark/src/main/java/com/example/fluxio/macrobenchmark/FluxioBenchmark.kt#L28) · [FluxioBenchmark.kt · measure · dòng 47](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/macrobenchmark/src/main/java/com/example/fluxio/macrobenchmark/FluxioBenchmark.kt#L47) · [ART vòng 1](https://github.com/hoangtuyen04work/Fluxio/tree/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/bq-results/bq-art-1a766fc7) · [ART vòng 2](https://github.com/hoangtuyen04work/Fluxio/tree/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/bq-results/bq-art-88e5ded5)

### 12. Vì sao không lấy tổng thời gian tải để đánh giá Mốc 7?

Mốc 7 đo thời gian chờ **trước khi gửi tệp**. Bài đo thứ nhất đo mở lạnh. Bài thứ hai bắt đầu trong hàm xử lý vào phòng thử và kết thúc khi Android báo đã hoàn tất gửi khung hình có nút Chạy thử để hiển thị. Không có bước tải tệp trong hai phép đo. Nếu tính cả thời gian truyền, kết quả sẽ chịu thêm ảnh hưởng của dung lượng, đường truyền và máy chủ.

**Đối chiếu** · [MainActivity.kt · onLabButtonPlaced · dòng 181](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/MainActivity.kt#L181) · [ExperimentScreen.kt · ExperimentControls · dòng 206](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/ui/screens/ExperimentScreen.kt#L206) · [FluxioBenchmark.kt · measure · dòng 51](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/macrobenchmark/src/main/java/com/example/fluxio/macrobenchmark/FluxioBenchmark.kt#L51)

## Phần II · 18 câu phản biện bổ sung

### Thiết kế đề tài và cách đo

### 13. Nếu chỉ có 30 giây, nhóm giới thiệu đề tài thế nào?

Fluxio nghiên cứu cách giảm thời gian chờ khi tải tệp lớn trên Android và tránh gửi lại những phần còn hợp lệ sau gián đoạn. Nhóm so sánh hai bản ứng dụng, sau đó tắt riêng từng kỹ thuật để xem tác động. Sáu mốc đầu tập trung vào quá trình truyền. Mốc 7 đo giai đoạn mở ứng dụng và vào màn hình tải.

**Đối chiếu** · [AndroidUploadPolicy.kt · select · dòng 28](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/AndroidUploadPolicy.kt#L28) · [FluxioBenchmark.kt · dòng 42](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/macrobenchmark/src/main/java/com/example/fluxio/macrobenchmark/FluxioBenchmark.kt#L42)

### 14. Normal có phải phiên bản gốc trước khi nhóm tối ưu không?

Normal là bản đối chứng được xây dựng cho nghiên cứu. Nó dùng một tác vụ, chép tệp vào bộ nhớ đệm và ghi tiến độ tạm. Optimized FULL ưu tiên đọc trực tiếp, dùng tối đa bốn tác vụ và chỉ lưu phần đã xác nhận. Cả hai đều đi qua cùng hàm truyền nhiều phần.

**Đối chiếu** · [AndroidUploadPolicy.kt · dòng 11](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/AndroidUploadPolicy.kt#L11) · [UploadExecution.kt · start · dòng 54](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/UploadExecution.kt#L54)

### 15. Chỉ có hai APK ứng dụng thì kiểm chứng bảy mốc bằng cách nào?

Trong Optimized, chọn FULL rồi tắt từng Mốc 1–6 để so với FULL. Riêng Mốc 7, công cụ Macrobenchmark chạy **cùng APK Optimized** ở hai chế độ biên dịch. Gói kiểm thử riêng điều khiển phép đo, không phải một phiên bản Fluxio thứ ba cho người dùng.

**Đối chiếu** · [AndroidUploadPolicy.kt · select · dòng 28](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/AndroidUploadPolicy.kt#L28) · [FluxioBenchmark.kt · measure · dòng 47](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/macrobenchmark/src/main/java/com/example/fluxio/macrobenchmark/FluxioBenchmark.kt#L47) · [Run-AndroidArt.ps1](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/bq-work/Run-AndroidArt.ps1)

### 16. So Normal với Optimized có chứng minh riêng tác dụng của Mốc 1 không?

Không. Hai bản khác nhau ở nhiều điểm. Để đánh giá Mốc 1, dùng cùng APK Optimized, so FULL với Tắt Mốc 1. Giữ nguyên tệp, cách chia, thiết bị và trạng thái lỗi. Đọc số byte chép tạm và thời gian chuẩn bị nguồn trước khi xem tổng thời gian.

**Đối chiếu** · [AndroidUploadPolicy.kt · select · dòng 33](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/AndroidUploadPolicy.kt#L33) · [Đo 36 MiB · dòng 9](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/bq-work/ANDROID_LIVE_2026-12-16.md#L9)

### 17. Vì sao dùng mẫu 36 MiB thay vì chỉ thử 10 MiB?

Mẫu 36 MiB có 36 phần, vượt giới hạn xin 32 địa chỉ gửi trong một lô. Bài thử phải xin thêm lô thứ hai cho 4 phần cuối. Nhờ vậy nhóm kiểm tra được việc chuyển lô và hoàn tất đủ 36 phần. Mẫu 10 phần chưa chạm ranh giới này.

**Đối chiếu** · [AndroidUploadPolicy.kt · runPartQueue · dòng 54](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/AndroidUploadPolicy.kt#L54) · [Đo 36 MiB · dòng 11](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/bq-work/ANDROID_LIVE_2026-12-16.md#L11)

### 18. Vì sao có lượt 2 tác vụ nhanh hơn 4 tác vụ?

Trong một lượt có lỗi 503, hai tác vụ mất 18,774 giây và bốn tác vụ mất 24,074 giây. Mỗi cấu hình chỉ có một lượt ở đây, nên chưa xác định được nguyên nhân hay mức tối ưu. Phép thử ở câu 05 so **một với bốn** tác vụ trong điều kiện khác. Muốn chọn giữa 2 và 4, cần lặp cả hai và đảo thứ tự chạy.

**Đối chiếu** · [two-lab.csv · dòng 2](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/bq-results/bq-lab-7c1a090c/two-lab.csv#L2) · [optimized-lab.csv · dòng 2](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/bq-results/bq-lab-7c1a090c/optimized-lab.csv#L2) · [AndroidUploadPolicy.kt · select · dòng 35](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/AndroidUploadPolicy.kt#L35)

### Đọc số liệu và bảo toàn dữ liệu

### 19. Tệp 1 GiB tải nhanh hơn bao nhiêu? Có thể cam kết mức đó không?

Trong cặp đo ngày 16/12, Normal mất 580,141 giây và Optimized mất 323,103 giây. Chênh lệch là **257,038 giây**, tương đương giảm 44,3% thời gian so với Normal. Mỗi bản chỉ chạy một lượt cho cỡ này trên máy ảo. Chưa thể cam kết mức giảm đó cho điện thoại khác.

**Đối chiếu** · [Đo tệp lớn · dòng 11](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/bq-results/bq-2026-12-16/KET-QUA.md#L11) · [Đo tệp lớn · dòng 21](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/bq-results/bq-2026-12-16/KET-QUA.md#L21)

### 20. Bỏ bản sao tệp 1 GiB có nghĩa là tiết kiệm 1 GiB RAM không?

Không. Bản sao nằm trên bộ nhớ lưu trữ. RAM chỉ cần chứa dữ liệu đang xử lý và các đối tượng của ứng dụng. Trong cặp đo 1 GiB, đỉnh vùng nhớ heap lấy mẫu còn tăng từ 8,50 lên 9,22 MiB. Kết luận phù hợp là giảm lượng dữ liệu chép tạm trên đĩa.

**Đối chiếu** · [AndroidUploadSource.kt · prepare · dòng 75](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/AndroidUploadSource.kt#L75) · [AndroidUploadSource.kt · copyRange · dòng 119](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/AndroidUploadSource.kt#L119) · [Đo tệp lớn · dòng 29](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/bq-results/bq-2026-12-16/KET-QUA.md#L29)

### 21. Giảm số lần phát tiến độ có chứng minh giao diện mượt hơn không?

Chưa. Số lần phát trạng thái khác số khung hình được vẽ. Khi tắt Mốc 3 có 731/855 khung trễ hạn, tức 85,5%. FULL có 406/467 khung trễ, tức 86,9%. Tổng số khung thay đổi nên chỉ nhìn số khung trễ tuyệt đối sẽ dễ kết luận sai.

**Đối chiếu** · [AndroidUploadPolicy.kt · UploadMeter.wrote · dòng 142](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/AndroidUploadPolicy.kt#L142) · [Đo 36 MiB · dòng 36](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/bq-work/ANDROID_LIVE_2026-12-16.md#L36)

### 22. Bỏ 144 lần ghi tạm có làm tải nhanh hơn rõ rệt không?

Chưa có bằng chứng ổn định. Trung vị tải 36 MiB là 16,514 giây khi tắt Mốc 4 và 16,473 giây với FULL. FULL chỉ nhanh hơn ở 2 trong 4 khối đo. Có thể khẳng định giảm số lần gọi ghi tạm, chưa thể suy ra mức giảm điện năng hay số lần ghi vật lý.

**Đối chiếu** · [FluxioClient.kt · uploadPart · dòng 399](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/FluxioClient.kt#L399) · [Đo 36 MiB · dòng 40](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/bq-work/ANDROID_LIVE_2026-12-16.md#L40)

### 23. Đã ghi hơn 9 MiB trước khi tạm dừng, tại sao lại phải gửi thêm 28 MiB?

Ở lượt minh họa slide 24, ứng dụng đã ghi 9.830.400 byte, tức 9,375 MiB, nhưng mới có 8 MiB được xác nhận. Khi tiếp tục, ứng dụng xác minh lại và dùng được 8 MiB. Vì vậy còn **36 − 8 = 28 MiB** cần gửi. Đây là số liệu của riêng lượt này.

**Đối chiếu** · [resume-lab.csv · dòng 2](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/bq-results/bq-lab-7c1a090c/resume-lab.csv#L2) · [AndroidUploadPolicy.kt · UploadMeter.ack · dòng 151](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/AndroidUploadPolicy.kt#L151) · [MultipartResumePlanner.kt · verifiedPlan · dòng 16](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/MultipartResumePlanner.kt#L16)

### 24. Nếu sửa một byte trong tệp sau khi tạm dừng, Fluxio có ghép nhầm dữ liệu cũ không?

Khi tiếp tục, Fluxio đối chiếu số thứ tự phần, kích thước, mã nhận diện ETag và SHA-256 đọc lại từ nguồn. Trong thử nghiệm 24 MiB gồm 4 phần, 2 phần đã được xác nhận trước khi sửa byte đầu. Phần 1 phải gửi lại, phần 2 được giữ, phần 3 và 4 chưa gửi. Tổng lượt tiếp tục là 18 MiB. Tệp tải về khớp nguồn mới.

Giới hạn của bài thử là tệp được sửa **giữa hai lượt**. Nhóm chưa bảo đảm tính nhất quán nếu tệp bị sửa ngay trong lúc gửi.

**Đối chiếu** · [MultipartResumePlanner.kt · verifiedPlan · dòng 9](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/MultipartResumePlanner.kt#L9) · [RealStackTest.kt · roundTrip · dòng 116](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/androidTest/java/com/example/fluxio/RealStackTest.kt#L116) · [Thử MinIO · dòng 51](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/bq-work/ANDROID_PILOT_2026-12-16.md#L51)

### 25. ETag có phải lúc nào cũng là SHA-256 không?

Không. ETag là giá trị máy chủ trả về để nhận diện phần đã gửi. Riêng máy chủ thử Python của Fluxio dùng SHA-256 làm ETag. Ứng dụng chỉ kiểm tra quy ước đó trong phòng thử. Khi khôi phục, mã vẫn so riêng ETag và SHA-256 của dữ liệu nguồn.

**Đối chiếu** · [bq_device_fixture.py · dòng 63](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/bq-work/bq_device_fixture.py#L63) · [FluxioClient.kt · uploadPart · dòng 415](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/FluxioClient.kt#L415) · [MultipartResumePlanner.kt · verifiedPlan · dòng 18](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/MultipartResumePlanner.kt#L18)

### Thực hành demo và giới hạn áp dụng

### 26. Máy chủ thử có lưu tệp để tải về giống MinIO không?

Không. Máy chủ Python đọc dữ liệu, tính mã băm và giữ thông tin phần trong bộ nhớ. Khi hoàn tất, nó đối chiếu danh sách phần rồi xóa phiên. Muốn chứng minh có thể tải lại toàn tệp, dùng kết quả Spring Boot và MinIO ở câu 04. Chỉ chọn tệp không nhạy cảm vì phòng thử dùng HTTP.

**Đối chiếu** · [bq_device_fixture.py · dòng 81](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/bq-work/bq_device_fixture.py#L81) · [bq_device_fixture.py · dòng 139](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/bq-work/bq_device_fixture.py#L139) · [MainActivity.kt · enterLab · dòng 197](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/MainActivity.kt#L197) · [Thử MinIO · dòng 10](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/bq-work/ANDROID_PILOT_2026-12-16.md#L10)

### 27. Tệp ZIP trên slide 22 tạo 101 phần có phải do lỗi làm tròn không?

Không. Tệp có 104.857.841 byte, bằng 100 MiB cộng 241 byte. Chọn 1 MiB/phần thì có 100 phần đầy và phần cuối 241 byte. Chế độ tự động làm tròn lên sau khi chia cho 4, được 26.214.461 byte/phần. Ba phần đầu đầy, phần cuối 26.214.458 byte.

Đã đối chiếu đủ 4 phần ở Normal và Optimized tự động, cùng 101 phần ở Optimized thủ công. Các lượt này kiểm tra tính đúng của dữ liệu, không dùng để xếp hạng tốc độ.

**Đối chiếu** · [LabFile.kt · dòng 5](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/LabFile.kt#L5) · [ExperimentScreen.kt · ExperimentControls · dòng 136](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/ui/screens/ExperimentScreen.kt#L136) · [Nhật ký tệp ZIP · dòng 1](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/bq-results/bq-device-file-19/verification.log#L1)

### 28. Ứng dụng đã thử thành công tệp 5 GiB chưa?

Chưa. Phòng thử chấp nhận tệp riêng có dung lượng xác định từ 1 byte đến 5 GiB. Tự động chọn kích thước phần trong khoảng 5–32 MiB. Thủ công cho phép 1, 4, 5, 8, 10, 16 hoặc 32 MiB. Tệp mẫu lớn nhất đã đo ở bảng ngày 16/12 là 1 GiB. Giới hạn trong mã chưa phải kết quả thực nghiệm.

**Đối chiếu** · [LabFile.kt · dòng 11](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/LabFile.kt#L11) · [bq_device_fixture.py · dòng 91](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/bq-work/bq_device_fixture.py#L91) · [Đo tệp lớn · dòng 21](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/bq-results/bq-2026-12-16/KET-QUA.md#L21)

### 29. Fluxio có thử lại mãi khi máy chủ báo lỗi không?

Không. Chính sách mặc định giới hạn 5 lần thử, tính cả lần đầu. Các mã 408, 429 và 5xx thuộc nhóm có thể thử lại. Nếu máy chủ yêu cầu chờ quá 120 giây qua `Retry-After`, luồng hiện tại trả lỗi. Trong lượt 503 trên slide 23, cả ba cấu hình chỉ thử lại một lần.

**Đối chiếu** · [UploadRetryPolicy.kt · dòng 3](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/UploadRetryPolicy.kt#L3) · [AndroidUploadHttp.kt · UploadRecovery.run · dòng 84](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/AndroidUploadHttp.kt#L84) · [normal-lab.csv · dòng 2](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/bq-results/bq-lab-7c1a090c/normal-lab.csv#L2) · [two-lab.csv · dòng 2](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/bq-results/bq-lab-7c1a090c/two-lab.csv#L2) · [optimized-lab.csv · dòng 2](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/bq-results/bq-lab-7c1a090c/optimized-lab.csv#L2)

### 30. Nếu áp dụng cho ứng dụng sao lưu video, nên bắt đầu từ đâu?

Đo xem người dùng chờ lâu ở đâu. Nếu chậm trước khi gửi, kiểm tra khả năng đọc trực tiếp. Nếu hay gián đoạn, ưu tiên lưu và xác minh từng phần. Nếu chậm khi vào màn hình, đo riêng như Mốc 7. Với ứng dụng mới, cần kiểm tra máy chủ có hỗ trợ gửi từng phần và thử lại trên điện thoại thật trước khi chọn số tác vụ.

Đây là đề xuất áp dụng từ Fluxio. Nhóm chưa đo trên một ứng dụng sao lưu khác.

**Đối chiếu** · [AndroidUploadSource.kt · prepare · dòng 64](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/AndroidUploadSource.kt#L64) · [MultipartResumePlanner.kt · verifiedPlan · dòng 9](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/MultipartResumePlanner.kt#L9) · [FluxioBenchmark.kt · measure · dòng 47](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/macrobenchmark/src/main/java/com/example/fluxio/macrobenchmark/FluxioBenchmark.kt#L47)

## Phần III · So với bản main và phân tích bản mới

### 31. Dự án lần này khác gì so với lần báo cáo trước?

**Trả lời khi bảo vệ** — Lần trước, nhóm so sánh hai cách gửi tệp. Normal gửi cả tệp trong một yêu cầu HTTP PUT. Optimized chia tệp thành nhiều phần, gửi tối đa bốn phần đồng thời và có thể tiếp tục sau gián đoạn. Lần này, cả hai bản đều gửi theo từng phần. Nhóm giữ chung cách truyền để nghiên cứu xem Android mất thời gian ở bước nào, rồi đo riêng tác dụng của từng thay đổi. Nhóm còn đo cả thời gian người dùng chờ trước khi bắt đầu tải.

| Điểm so sánh | Trước tối ưu · main | Hiện tại · bq-dev |
|---|---|---|
| Người dùng chọn gì? | Chọn chế độ Normal hoặc Optimized trong ứng dụng. | Hai APK Normal và Optimized. Trong Optimized có thể bật đầy đủ hoặc tắt riêng từng Mốc 1–6. |
| Câu hỏi nghiên cứu | Gửi cả tệp và gửi nhiều phần khác nhau thế nào? | Với cùng cách gửi nhiều phần, đọc tệp, lập lịch, cập nhật giao diện và phục hồi ảnh hưởng ra sao? |
| Khi tiếp tục tải | Đối chiếu danh sách phần trên máy chủ với kế hoạch chia. | Đối chiếu thêm xác nhận lưu trên máy và mã băm SHA-256 của vùng dữ liệu nguồn hiện tại. |
| Trước khi bấm tải | Không có phép đo Mốc 7 trong bản main này. | Đo mở lạnh và vào màn hình thực nghiệm riêng trên cùng APK Optimized. |

**Ví dụ dễ giải thích** — Trước đây, khi chuyển từ Normal sang Optimized, cả cách chia tệp và số tác vụ đều thay đổi. Nếu tải nhanh hơn, khó biết riêng việc gửi song song đóng góp bao nhiêu. Nay có thể so FULL với Tắt Mốc 2 trên cùng APK và cùng mẫu 36 MiB. Hai lượt đều gửi 36 phần, chỉ thay giới hạn từ bốn tác vụ xuống một. Xem kết quả ở câu 05.

**Điểm cần nói chính xác** — Normal hiện tại là bản đối chứng phục vụ nghiên cứu. Không lấy mức giảm 44,3% ở câu 19 để nói bản mới nhanh hơn nhánh main 44,3%. Đó là so sánh Normal và Optimized trong cùng đợt thử ngày 16/12. Thư mục backend `fluxio/` không có thay đổi giữa hai phiên bản Git được đối chiếu.

**Đối chiếu luồng chạy** — Bản main chọn [uploadSingle hoặc uploadMultipart · MainActivity.kt L214](https://github.com/hoangtuyen04work/Fluxio/blob/634e6372e23640e79284fcb4749b746d56070f07/Fluxio-Android/app/src/main/java/com/example/fluxio/MainActivity.kt#L214). Bản hiện tại tạo [UploadExecution · MainActivity.kt L427](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/MainActivity.kt#L427) rồi gọi chung [uploadMultipart · UploadExecution.kt L59](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/UploadExecution.kt#L59) với [select · AndroidUploadPolicy.kt L28](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/AndroidUploadPolicy.kt#L28).

### 32. Những kỹ thuật nào đã có từ trước và nhóm đã phát triển thêm gì trong bảy mốc?

**Trả lời khi bảo vệ** — Bản main đã đọc dữ liệu theo luồng với bộ đệm 64 KiB, chia tệp, gửi song song và tiếp tục phiên tải. Điểm phát triển thêm nằm ở cách Android quản lý việc đọc, phân công tác vụ, cập nhật tiến độ, xác minh dữ liệu, xử lý gián đoạn và chuẩn bị mã trước khi chạy.

| Mốc | Bản main đã làm gì? | Bản hiện tại áp dụng kỹ thuật gì và giải quyết vấn đề nào? |
|---|---|---|
| 1 · Đọc tệp | [Mở luồng và bỏ qua byte · FluxioClient.kt L340](https://github.com/hoangtuyen04work/Fluxio/blob/634e6372e23640e79284fcb4749b746d56070f07/Fluxio-Android/app/src/main/java/com/example/fluxio/FluxioClient.kt#L340) đến vị trí cần đọc. | [prepare · AndroidUploadSource.kt L64](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/AndroidUploadSource.kt#L64) kiểm tra khả năng định vị bằng `lseek`. Đọc trực tiếp khi có thể, dùng bản sao tạm khi nguồn không hỗ trợ. Tránh chép cả tệp với nguồn phù hợp. |
| 2 · Lập lịch | [Semaphore · FluxioClient.kt L226](https://github.com/hoangtuyen04work/Fluxio/blob/634e6372e23640e79284fcb4749b746d56070f07/Fluxio-Android/app/src/main/java/com/example/fluxio/FluxioClient.kt#L226) giới hạn số phần gửi đồng thời. Phải chờ cả lô xong rồi mới sang lô sau. | [runPartQueue · AndroidUploadPolicy.kt L47](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/AndroidUploadPolicy.kt#L47) dùng hàng đợi `Channel`. Tác vụ rảnh lấy phần tiếp theo, kể cả phần thuộc lô sau khi đã có địa chỉ gửi. Giảm thời gian chờ một phần chậm ở cuối lô. |
| 3 · Giao diện | [Gọi hàm tải · MainActivity.kt L214](https://github.com/hoangtuyen04work/Fluxio/blob/634e6372e23640e79284fcb4749b746d56070f07/Fluxio-Android/app/src/main/java/com/example/fluxio/MainActivity.kt#L214) mà không truyền luồng cập nhật tiến độ theo từng khối như hiện nay. | [UploadMeter.wrote · AndroidUploadPolicy.kt L142](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/AndroidUploadPolicy.kt#L142) gộp cập nhật thông thường theo khoảng 100 ms. Khi máy chủ xác nhận, ứng dụng cập nhật ngay. Giảm số lần phát trạng thái cho Compose. |
| 4 · Lưu và phục hồi | [plan · MultipartResumePlanner.kt L8](https://github.com/hoangtuyen04work/Fluxio/blob/634e6372e23640e79284fcb4749b746d56070f07/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/MultipartResumePlanner.kt#L8) kiểm tra số thứ tự, kích thước và ETag của phần trên máy chủ. | [store.confirm · FluxioClient.kt L296](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/FluxioClient.kt#L296) lưu phần đã xác nhận vào Room. [verifiedPlan · MultipartResumePlanner.kt L9](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/MultipartResumePlanner.kt#L9) kiểm tra thêm SHA-256 của vùng nguồn trước khi dùng lại. Hạn chế gửi lại phần còn đúng hoặc dùng nhầm phần đã thay đổi. |
| 5 · Thử lại | [Chờ 5 giây · FluxioClient.kt L244](https://github.com/hoangtuyen04work/Fluxio/blob/634e6372e23640e79284fcb4749b746d56070f07/Fluxio-Android/app/src/main/java/com/example/fluxio/FluxioClient.kt#L244) sau lỗi đủ điều kiện. | [UploadRecovery.run · AndroidUploadHttp.kt L78](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/AndroidUploadHttp.kt#L78) tăng dần thời gian chờ, thêm độ lệch ngẫu nhiên và tôn trọng thời gian máy chủ yêu cầu. Với lỗi kết nối phù hợp, theo dõi khi mạng trở lại để tránh thử liên tục lúc ngoại tuyến. |
| 6 · Vòng đời | [cancelCurrentTransfer · MainActivity.kt L379](https://github.com/hoangtuyen04work/Fluxio/blob/634e6372e23640e79284fcb4749b746d56070f07/Fluxio-Android/app/src/main/java/com/example/fluxio/MainActivity.kt#L379) hủy tác vụ Kotlin và bỏ thông tin phiên đang chờ khi hủy tải nhiều phần. | [UploadExecution · UploadExecution.kt L42](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/UploadExecution.kt#L42) dùng dịch vụ tiền cảnh trong Optimized FULL, tách tạm dừng khỏi hủy. [Call.cancel · AndroidUploadHttp.kt L57](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/AndroidUploadHttp.kt#L57) ngắt cả yêu cầu HTTP đang chờ. |
| 7 · Android Runtime | Chưa có bộ đo Baseline Profile và Macrobenchmark này. | [collect · FluxioBenchmark.kt L28](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/macrobenchmark/src/main/java/com/example/fluxio/macrobenchmark/FluxioBenchmark.kt#L28) ghi đường chạy thường dùng để ART có thể biên dịch trước. [measure · FluxioBenchmark.kt L47](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/macrobenchmark/src/main/java/com/example/fluxio/macrobenchmark/FluxioBenchmark.kt#L47) đo riêng mở lạnh và vào phòng thử. Kết quả máy ảo chỉ cho thấy vào phòng thử nhanh hơn, mở lạnh chậm hơn. |

**Nếu được hỏi kỹ thuật nào thực sự hiệu quả** — Với mẫu 36 MiB, Mốc 1 giảm thời gian chuẩn bị nguồn, Mốc 2 giảm thời gian truyền trong bài so một với bốn tác vụ. Mốc 3 và 4 giảm số lần phát tiến độ và ghi tạm. Mốc 5 và 6 giảm thời gian chờ sau khi có mạng và khi hủy trong hai bài thử riêng. Mốc 7 có kết quả trái chiều. Không cộng các mức giảm này vì mỗi bài đo một đại lượng khác nhau.

**Nguồn số liệu** · [Mốc 1–4](../bq-work/ANDROID_LIVE_2026-12-16.md) · [Mốc 5–6](../bq-work/ANDROID_DEVICE_2026-12-16.md) · Mốc 7 xem bảng ở câu 11.

<a id="cau-33"></a>

### 33. Nếu đi theo một lượt tải từ lúc mở Fluxio đến lúc nhận kết quả, từng kỹ thuật ở câu 32 hoạt động ra sao?

**Trả lời ngắn khi bảo vệ** — Trước khi gửi, nhóm đo thời gian Android mở ứng dụng và dựng màn hình tải. Khi người dùng bấm chạy, Fluxio chọn cách đọc tệp, phân việc cho tối đa bốn tác vụ và cập nhật giao diện theo nhịp. Mỗi phần được máy chủ xác nhận sẽ được lưu bằng chứng để kiểm tra khi tải tiếp. Nếu mất mạng, ứng dụng chờ theo loại lỗi. Nếu người dùng hủy, ứng dụng ngắt cả yêu cầu mạng. Cuối cùng, chỉ khi máy chủ trả về mã tệp thì Fluxio mới báo thành công.

**Ví dụ xuyên suốt** — Chọn **Optimized → FULL → mẫu 36 MiB**, tắt thử lỗi 503 trừ khi kiểm tra Mốc 5. Mẫu có 36 phần, mỗi phần 1 MiB. Các con số thực nghiệm dưới đây đến từ những bài đo riêng, không phải nhật ký của cùng một lượt.

| Thứ tự quan sát | Điều cần nhìn | Mốc |
|---|---|---|
| Mở ứng dụng, vào phòng thử | Khi nào khung hình đầu và nút Chạy thử xuất hiện? | 7 |
| Bấm chạy | Ai quản lý tác vụ nếu người dùng rời màn hình? | 6 |
| Mở nguồn và chia việc | Có cần bản sao tạm? Phần nào được gửi tiếp theo? | 1, 2 |
| Ghi dữ liệu và nhận phản hồi | Bao nhiêu byte đã ghi? Bao nhiêu phần đã được xác nhận? | 3, 4 |
| Mất mạng, tạm dừng hoặc hủy | Có nên thử lại? Phần nào còn dùng được? | 5, 6, 4 |
| Hoàn tất | Máy chủ đã trả mã tệp chưa? | Luồng chung |

**Cách đọc cấu hình** — `AndroidUploadPolicy.select` chọn chính sách cho lượt tải. `FULL` ưu tiên đọc trực tiếp, tối đa 4 tác vụ, khoảng phát tiến độ 100 ms, chỉ lưu tiến độ từng phần sau xác nhận, theo dõi mạng và hỗ trợ hủy HTTP. Các lựa chọn Tắt Mốc 1–6 thay đổi từng trường tương ứng. Riêng trường `cancelHttp` còn quyết định việc dùng dịch vụ tiền cảnh. Mốc 7 do bộ đo bên ngoài điều khiển.

**Xem mã** · [AndroidUploadPolicy.kt · select L28](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/AndroidUploadPolicy.kt#L28) · [UploadExecution.kt · foreground L42](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/UploadExecution.kt#L42) · [MainActivity.kt · upload L427](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/MainActivity.kt#L427)

#### 33.1 · Mốc 7 — Android làm gì trước khi người dùng bấm tải?

**Vấn đề.** Dù chưa gửi byte nào, ứng dụng vẫn cần chạy mã khởi tạo và dựng giao diện. Nếu chỉ bấm giờ từ lúc bắt đầu gửi, ta bỏ sót khoảng chờ này.

1. **Ghi đường chạy.** Bài `FluxioProfile.collect` mở ứng dụng, bấm Thực nghiệm Android và tìm nút Chạy thử. Bộ lọc chỉ giữ các quy tắc thuộc mã Fluxio. Việc ghi này diễn ra trong bài tạo profile, không diễn ra mỗi khi người dùng mở ứng dụng.
2. **Chuẩn bị mã.** Baseline Profile là danh sách lớp và phương thức được ưu tiên. ART là môi trường thực thi ứng dụng Android. ART có thể biên dịch trước mã được chọn, gọi là AOT, thay vì phải đợi đến lúc chạy mới tối ưu bằng JIT. Nhóm không đo riêng thời gian biên dịch từng hàm.
3. **Đo hai điều kiện.** Trên cùng APK Optimized, Macrobenchmark so `CompilationMode.None()` với `Partial(Require, warmupIterations = 0)`. Chế độ thứ hai yêu cầu có profile. Đây là hai chế độ chuẩn bị mã cho phép thử.
4. **Đặt đúng mốc thời gian.** Mở lạnh dùng `StartupTimingMetric` và xem thời gian đến khung hình đầu. Khi đo vào phòng thử, ứng dụng đã mở sẵn. `enterLab()` bắt đầu đoạn đo `FluxioLabReady`. Khi nút đã có vị trí, `onLabButtonPlaced()` đăng ký kết thúc đoạn đo lúc khung hình được gửi đi hiển thị. Thời gian từ ngón tay chạm màn hình đến lúc hàm xử lý bắt đầu nằm ngoài đoạn đo này.

**Bằng chứng.** Hai vòng trên máy ảo cho thấy thời gian vào phòng thử giảm 48,6% và 27,8%. Mở lạnh tăng 1,5% và 7,0%. Chưa xác định nguyên nhân tăng. Xem trung vị từng vòng ở câu 11. Nhóm chưa đo lại Mốc 7 sau khi thêm chọn tệp riêng.

**Xem mã** · [FluxioBenchmark.kt · openLab L16](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/macrobenchmark/src/main/java/com/example/fluxio/macrobenchmark/FluxioBenchmark.kt#L16) · [FluxioBenchmark.kt · collect L28](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/macrobenchmark/src/main/java/com/example/fluxio/macrobenchmark/FluxioBenchmark.kt#L28) · [FluxioBenchmark.kt · measure L47](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/macrobenchmark/src/main/java/com/example/fluxio/macrobenchmark/FluxioBenchmark.kt#L47) · [MainActivity.kt · onLabButtonPlaced L181](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/MainActivity.kt#L181) · [MainActivity.kt · enterLab L191](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/MainActivity.kt#L191) · [ExperimentScreen.kt · nút Chạy thử L206](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/ui/screens/ExperimentScreen.kt#L206)

#### 33.2 · Mốc 6 — Ai giữ tác vụ khi người dùng rời màn hình?

**Vấn đề.** Thời gian tải có thể dài hơn thời gian người dùng ở màn hình. Cần phân biệt việc giao diện biến mất với yêu cầu dừng tải của người dùng.

- **Normal** chạy tác vụ trong phạm vi của ViewModel. Tác vụ có thể vẫn chạy khi đổi màn hình nếu ViewModel còn tồn tại. Khi phạm vi này bị hủy, công việc gắn với nó cũng bị hủy.
- **Optimized FULL** tạo phạm vi riêng bằng `SupervisorJob() + Dispatchers.IO`. Đây là phạm vi quản lý công việc bất đồng bộ trên nhóm luồng phục vụ đọc, ghi và mạng. `UploadService` khởi chạy dưới dạng dịch vụ tiền cảnh có thông báo. Tác vụ chờ dịch vụ báo sẵn sàng, tối đa 15 giây, rồi mới gọi `uploadMultipart`.
- **Khi dịch vụ hết thời gian hoặc bị hủy**, mã gọi `stop(false)` để dừng theo hướng giữ phiên nếu đã có phiên. Dịch vụ trả `START_NOT_STICKY`. Không hứa tự chạy lại sau khi tiến trình bị buộc dừng.

| Thao tác | Đường chạy | Kết quả cần kiểm tra |
|---|---|---|
| Rời màn hình | Không tự gọi `stop` chỉ vì màn hình không còn hiển thị | Với FULL, kiểm tra số phần xác nhận có tăng khi ở nền. |
| Tạm dừng | `stop(false)` hủy tác vụ hiện tại và giữ thông tin phiên | Khi bấm tiếp tục, phải đối chiếu lại các phần. |
| Hủy | `stop(true)` yêu cầu bỏ phiên. Với FULL, sự kiện hủy gọi cả `Call.cancel()` | Lệnh HTTP đang chờ được yêu cầu dừng. Ứng dụng cố hủy phiên từ xa nếu còn có thể. |

**Hai việc khác nhau khi hủy.** Ngắt kết nối đang chờ giúp tác vụ thoát sớm. Dọn phiên trên máy chủ là yêu cầu riêng, có giới hạn 3 giây. Nếu đã lưu khóa hoàn tất, máy chủ có thể đã ghép tệp nên ứng dụng giữ thông tin để xác nhận lại. Không thể kết luận máy chủ đã xóa dữ liệu chỉ vì người dùng bấm Hủy.

**Bằng chứng.** Trong bài máy chủ nhận 64 KiB rồi không trả lời, trung vị thời gian từ lúc yêu cầu hủy đến khi coroutine kết thúc giảm từ 1.497,94 xuống 10,30 ms. Đây là kết quả ngắt yêu cầu đang chờ. Bài đưa ứng dụng xuống nền để kiểm tra có thêm phần được xác nhận là phép thử khác.

**Xem mã** · [UploadExecution.kt · stop L44](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/UploadExecution.kt#L44) · [UploadExecution.kt · start L51](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/UploadExecution.kt#L51) · [UploadExecution.kt · onStartCommand L94](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/UploadExecution.kt#L94) · [UploadExecution.kt · onTimeout L145](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/UploadExecution.kt#L145) · [AndroidUploadHttp.kt · executeUpload L44](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/AndroidUploadHttp.kt#L44) · [FluxioClient.kt · abortPendingMultipart L355](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/FluxioClient.kt#L355) · [MainActivity.kt · xử lý khi dừng L441](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/MainActivity.kt#L441)

#### 33.3 · Mốc 1 — Một phần được đọc từ đâu và cần bao nhiêu bộ nhớ?

**Vấn đề.** Nếu luôn chép tệp vào thư mục tạm, người dùng phải chờ sao chép và máy cần thêm dung lượng. Nếu cứ giả định mọi nguồn cho phép nhảy tới một vị trí bất kỳ, một số tệp do ứng dụng khác cung cấp sẽ không đọc được theo phần.

1. `prepare()` nhận URI, tức địa chỉ Android dùng để mở nguồn. Khi bật đọc trực tiếp, nó thử `Os.lseek(..., 0, SEEK_SET)` để kiểm tra khả năng định vị.
2. Nếu phép thử thành công, Fluxio có thể mở trực tiếp nguồn. Nếu phép thử cho thấy không định vị được, ứng dụng kiểm tra chỗ trống và tạo bản sao tạm. Việc thiếu quyền đọc vẫn có thể gây lỗi.
3. Khi cần gửi một phần, `open(offset)` mở luồng và dùng `input.channel.position(offset)` để đặt vị trí đọc thực tế. Mỗi phần có vị trí riêng.
4. `copyRange()` dùng một mảng 64 KiB cho vòng lặp đọc. Mỗi lần chỉ đọc tối đa số byte còn thiếu của phần đó, cập nhật SHA-256 và ghi vào luồng gửi. Nếu nguồn kết thúc sớm, ứng dụng báo lỗi.

**Tính thử với phần số 3.** Vị trí đầu bằng `(3 − 1) × 1 MiB = 2.097.152 byte`. Phần này dài 1 MiB, cần 16 lần đọc nếu mỗi lần đủ 64 KiB. Bốn tác vụ cùng đọc có thể dùng bốn mảng như vậy, tổng 256 KiB riêng cho các mảng đọc. Đây không phải tổng RAM của ứng dụng.

**Bằng chứng.** Khi tắt rồi bật Mốc 1, trung vị thời gian chuẩn bị nguồn 36 MiB giảm từ 1.053,5 xuống 9 ms. Mẫu được tạo trước khi bấm giờ truyền. Không gộp chi phí tạo mẫu vào mức giảm này.

**Xem mã** · [AndroidUploadSource.kt · prepare L64](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/AndroidUploadSource.kt#L64) · [AndroidUploadSource.kt · open L28](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/AndroidUploadSource.kt#L28) · [AndroidUploadSource.kt · copyRange L115](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/AndroidUploadSource.kt#L115) · [ChunkPlanner.kt · plan L10](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/ChunkPlanner.kt#L10) · [FluxioClient.kt · uploadPart L395](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/FluxioClient.kt#L395)

#### 33.4 · Mốc 2 — 36 phần được giao cho 4 tác vụ như thế nào?

**Vấn đề.** Bản main dùng `Semaphore` để giới hạn số phần chạy đồng thời nhưng chờ cả lô kết thúc mới chuyển lô. Nếu một phần chậm, các tác vụ đã xong có thể phải chờ dù vẫn còn phần ở lô sau.

**Cách tổ chức mới.** `runPartQueue` tách việc xin địa chỉ gửi khỏi việc truyền dữ liệu.

1. Một coroutine lấy danh sách phần còn thiếu, chia thành lô tối đa 32 và xin địa chỉ gửi cho từng phần. Coroutine là một tác vụ Kotlin có thể tạm ngưng và chạy tiếp.
2. Tác vụ này đưa cặp **vùng dữ liệu và địa chỉ gửi** vào `Channel`, tức hàng đợi có giới hạn. Với FULL, hàng đợi chứa tối đa 4 cặp đang chờ. Dữ liệu cả phần chưa được nạp vào hàng đợi.
3. Tối đa 4 tác vụ lấy việc. Tác vụ nào xong trước nhận phần tiếp theo. Nếu chỉ còn 2 phần cần gửi, hàm chỉ tạo 2 tác vụ nhận việc.
4. Sau khi các tác vụ kết thúc, Fluxio sắp xếp kết quả theo số phần để hoàn tất phiên. Phần 4 có thể gửi xong trước phần 2 mà thứ tự ghép vẫn đúng.

**Tình huống minh họa.** Giả sử phần 32 đang chậm và địa chỉ cho phần 33 đã sẵn sàng. Một tác vụ khác có thể bắt đầu phần 33 mà không cần đợi phần 32. Số 32 là giới hạn một lô xin địa chỉ, số 4 là giới hạn tác vụ gửi đồng thời.

**Bằng chứng và giới hạn.** Với mẫu 36 MiB, Tắt Mốc 2 dùng một tác vụ mất 37,387 giây, FULL dùng bốn tác vụ mất 16,473 giây theo trung vị. Cả hai đều dùng hàng đợi mới. Phép đo này cho thấy tác động của số tác vụ, chưa tách được riêng lợi ích của `Channel` so với `Semaphore` trên main.

**Xem mã** · [AndroidUploadPolicy.kt · runPartQueue L47](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/AndroidUploadPolicy.kt#L47) · [AndroidUploadPolicy.kt · NO_M2 L34](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/AndroidUploadPolicy.kt#L34) · [FluxioClient.kt · xin URL và gửi phần L281](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/FluxioClient.kt#L281) · [FluxioClient.kt · sắp xếp kết quả L304](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/FluxioClient.kt#L304)

#### 33.5 · Mốc 3 — Vì sao số phần xác nhận và thanh phần trăm có thể khác nhau?

**Vấn đề.** Với 36 MiB và bộ đệm 64 KiB, nếu luôn đọc đủ thì có 576 lần ghi dữ liệu. Phát một trạng thái giao diện sau mỗi lần ghi tạo nhiều việc cho giao diện, nhất là khi bốn tác vụ cùng gửi.

| Biến trong `UploadMeter` | Ý nghĩa | Khi xảy ra lỗi |
|---|---|---|
| `attempted` | Tổng byte đã ghi vào luồng gửi trong lượt hiện tại, kể cả byte gửi lại | Tiếp tục cộng dồn, có thể lớn hơn dung lượng tệp. |
| `buffered` | Byte đã ghi nhưng chưa chuyển sang trạng thái xác nhận | Được đặt lại khi chuyển sang thử lại. |
| `confirmed` | Byte đã được xác nhận, gồm cả phần đã xác minh và dùng lại | Được tính lại khi đối chiếu với máy chủ. |
| `sent` | Giá trị dùng để vẽ tiến độ, bằng `confirmed + buffered` tại lúc phát trạng thái | Có thể giảm khi bỏ phần chưa được xác nhận. |

**Dòng dữ liệu.** `wrote()` vẫn đếm từng lần ghi. Các hàm cập nhật bộ đếm được đồng bộ bằng `@Synchronized` để các tác vụ không cùng sửa bộ đếm một lúc. Với FULL, cập nhật thông thường chỉ phát khi đã đủ 100 ms từ lần phát trước. `ack()` chuyển số byte tương ứng từ nhóm đang chờ sang nhóm đã xác nhận và phát ngay. Vì vậy **100 ms không phải giới hạn cứng 10 lần phát mỗi giây**.

`UploadExecution` đưa trạng thái vào `StateFlow`, nơi giữ giá trị tiến độ mới nhất. `ProgressPanel` theo dõi nó theo vòng đời màn hình. Compose dùng `derivedStateOf` để tính riêng phần trăm, số phần và tác vụ đang chạy. Nếu có 101 phần, sơ đồ chỉ vẽ 96 ô đầu, bộ đếm vẫn theo dõi đủ 101 phần.

**Bằng chứng.** Trung vị số lần phát giảm từ 615 xuống 121. Số này bao gồm cả xác nhận và chuyển giai đoạn. Không được gọi 121 là số lần vẽ màn hình. Tỷ lệ khung trễ vẫn cao như câu 21 đã phân tích.

**Xem mã** · [AndroidUploadPolicy.kt · wrote L142](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/AndroidUploadPolicy.kt#L142) · [AndroidUploadPolicy.kt · ack L151](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/AndroidUploadPolicy.kt#L151) · [AndroidUploadPolicy.kt · emit L168](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/AndroidUploadPolicy.kt#L168) · [UploadExecution.kt · StateFlow L59](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/UploadExecution.kt#L59) · [ExperimentScreen.kt · ProgressPanel L302](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/ui/screens/ExperimentScreen.kt#L302)

#### 33.6 · Mốc 4 — Sau gián đoạn, Fluxio dựa vào đâu để bỏ qua một phần?

**Khi đang gửi.** `uploadPart` vừa đọc vừa tính SHA-256 cho phần hiện tại. Sau khi máy chủ trả phản hồi thành công và ETag, `store.confirm` lưu bằng chứng từng phần vào Room, rồi `meter.ack` cập nhật giao diện. Room là thư viện lưu dữ liệu cục bộ trên Android. ETag là giá trị nhận diện phần do máy chủ trả về.

**Khi tải tiếp.** Fluxio đọc thông tin phiên đã lưu, xin danh sách phần trên máy chủ và đọc các phần đã xác nhận trong Room. `verifiedPlan` kiểm tra theo thứ tự sau.

1. Danh sách máy chủ phải hợp lệ, không trùng số phần, đúng phạm vi và độ dài dự kiến, có ETag. Nếu cấu trúc sai, mã từ chối kế hoạch đó.
2. Với từng phần hợp lệ, tìm bản ghi cục bộ cùng số thứ tự, kiểm tra ETag, kích thước và sự hiện diện của SHA-256.
3. Đọc lại đúng vùng tương ứng trong nguồn hiện tại và tính lại SHA-256. Chỉ giữ phần có mã băm khớp. Nếu thiếu bằng chứng cục bộ hoặc mã băm khác, phần đó trở lại danh sách cần gửi.
4. Cập nhật lại Room, bộ đếm và hàng đợi từ kết quả kiểm tra. Đổi lại, việc khôi phục tốn thêm thời gian đọc và tính mã băm.

**Ví dụ đã đo.** Mẫu 36 MiB trên slide 24 đã ghi 9,375 MiB nhưng chỉ xác nhận được 8 MiB. Lượt sau dùng lại 8 MiB và gửi 28 MiB. Trong bài khác với MinIO, nhóm sửa byte đầu của tệp 24 MiB sau khi xác nhận hai phần 6 MiB. Chỉ phần 2 còn dùng được, nên gửi lại phần 1 và gửi mới phần 3, 4, tổng cộng 18 MiB.

**Bằng chứng về chi phí ghi.** Khi tắt Mốc 4, mỗi phần 1 MiB ghi tạm sau mỗi 256 KiB, thành 144 lần cho 36 phần. FULL bỏ các lần ghi tạm này và vẫn lưu 36 ACK. Cả hai cấu hình đều chạy kiểm tra khi khôi phục. Tắt Mốc 4 không tắt SHA-256.

**Xem mã** · [FluxioClient.kt · tính SHA-256 L395](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/FluxioClient.kt#L395) · [FluxioClient.kt · lưu ACK L296](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/FluxioClient.kt#L296) · [RoomTransferStore.kt · acknowledgedParts L14](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/persistence/RoomTransferStore.kt#L14) · [RoomTransferStore.kt · confirm L30](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/persistence/RoomTransferStore.kt#L30) · [MultipartResumePlanner.kt · verifiedPlan L9](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/MultipartResumePlanner.kt#L9) · [FluxioClient.kt · đối chiếu phiên L275](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/FluxioClient.kt#L275)

#### 33.7 · Mốc 5 — Khi gửi lỗi, ứng dụng chờ bao lâu và thử lại từ đâu?

**Bước 1. Phân loại lỗi.** Mã 408, 429 và 5xx có thể được thử lại. Với 403 khi gửi phần, mã chỉ nhận diện trường hợp phản hồi có dấu hiệu chữ ký hoặc đường dẫn đã hết hạn. Lỗi nguồn đọc, lỗi SSL và lỗi giao thức được loại khỏi cơ chế thử lại tự động. Lỗi 401 đưa phiên vào trạng thái cần xác thực lại.

**Bước 2. Tính thời gian chờ.** Normal dùng mốc 5 giây. Optimized dùng thời gian chờ tăng gấp đôi sau mỗi thất bại (exponential backoff), cộng thêm 0–249 ms ngẫu nhiên (jitter) để giảm khả năng nhiều lượt cùng thử lại đúng một thời điểm. Nếu máy chủ đặt thời gian chờ tối thiểu qua `Retry-After`, Fluxio tôn trọng mốc đó. Nếu yêu cầu chờ quá 120 giây, mã trả lỗi thay vì tiếp tục chờ trong lượt này.

| Sau thất bại thứ | Khoảng chờ FULL khi không có Retry-After | Cách tính |
|---|---:|---|
| 1 | 500–749 ms | 500 ms cộng độ lệch |
| 2 | 1.000–1.249 ms | 1.000 ms cộng độ lệch |
| 3 | 2.000–2.249 ms | 2.000 ms cộng độ lệch |
| 4 | 4.000–4.249 ms | 4.000 ms cộng độ lệch |

Đây là khoảng chờ tính từ mã, chưa gồm thời gian thực hiện yêu cầu hoặc đợi mạng. Chính sách mặc định cho tối đa 5 lần tính cả lần đầu. `UploadRecovery` được tạo một lần trong `uploadMultipart`. Bộ đếm lỗi dùng chung cho các bước tạo phiên, gửi và hoàn tất trong lần gọi đó. Mỗi phần không có riêng 5 lần thử.

**Bước 3. Xử lý mất mạng.** Với lỗi kết nối phù hợp ngoài địa chỉ vòng lặp cục bộ, sau khoảng chờ ứng dụng kiểm tra mạng mặc định. Nếu chưa có mạng, `NetworkCallback` báo khi có kết nối trở lại. Bước này có giới hạn riêng 120 giây. Có mạng mặc định vẫn chưa bảo đảm máy chủ đã truy cập được.

**Bước 4. Chọn điểm thử lại.** Nếu lỗi xảy ra trong khối gửi phần, ứng dụng quay lại bước lấy danh sách phần và đối chiếu trước khi lập hàng đợi mới. Nếu lỗi ở bước hoàn tất, ứng dụng thử lại yêu cầu hoàn tất đã lưu. Cách xử lý phụ thuộc vào nơi phát sinh lỗi.

**Bằng chứng.** Khi máy chủ thử trả 503 ở lần xin địa chỉ đầu tiên, Normal ghi nhận thời gian chờ theo lịch là 5.000 ms, FULL là 523 ms. Đây là số ứng dụng lên lịch. Trong bài tắt mạng riêng, trung vị từ khi thấy mạng trở lại đến khi gửi thành công là 3.201,5 ms và 638 ms. Hai chỉ số này có điểm bắt đầu khác nhau.

**Xem mã** · [UploadRetryPolicy.kt · UploadRetryPolicy L3](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/UploadRetryPolicy.kt#L3) · [AndroidUploadHttp.kt · canRetryUpload L62](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/AndroidUploadHttp.kt#L62) · [AndroidUploadHttp.kt · run L78](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/AndroidUploadHttp.kt#L78) · [AndroidUploadHttp.kt · awaitDefaultNetwork L102](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/upload/AndroidUploadHttp.kt#L102) · [FluxioClient.kt · UploadRecovery L193](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/FluxioClient.kt#L193) · [FluxioClient.kt · khối gửi lại L265](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/FluxioClient.kt#L265) · [FluxioClient.kt · khối hoàn tất L323](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/FluxioClient.kt#L323)

#### 33.8 · Vì sao đủ 36/36 phần vẫn còn bước xác nhận cuối?

**Có ba thời điểm khác nhau.** Thanh tiến độ đạt 100% khi số byte đã ghi đủ. Bộ đếm đạt 36/36 khi tất cả phần đã được xác nhận. Tệp chỉ được đánh dấu hoàn tất sau khi máy chủ chấp nhận danh sách phần và trả về `fileId`.

Trước khi gửi yêu cầu hoàn tất, Fluxio lưu danh sách phần cùng `completeKey`. Nếu máy chủ đã xử lý nhưng phản hồi bị mất, ứng dụng có thể gửi lại đúng nội dung và cùng khóa `Idempotency-Key` để máy chủ nhận ra yêu cầu lặp. Đây là cơ chế phía ứng dụng. Máy chủ thử Python xóa phiên sau khi hoàn tất, nên riêng bài demo HTTP không chứng minh khả năng xử lý lặp của backend thật.

**Xem mã** · [FluxioClient.kt · completeKey L313](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/FluxioClient.kt#L313) · [FluxioClient.kt · complete L323](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/FluxioClient.kt#L323) · [FluxioClient.kt · COMPLETED L330](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/Fluxio-Android/app/src/main/java/com/example/fluxio/FluxioClient.kt#L330) · [bq_device_fixture.py · kiểm tra danh sách L139](https://github.com/hoangtuyen04work/Fluxio/blob/2a1c53ef93d0b8c716111f77de7419b7c32b42cb/bq-work/bq_device_fixture.py#L139)

#### 33.9 · Nếu giảng viên yêu cầu chứng minh ngay trên máy thì làm gì?

| Điều muốn chứng minh | Thao tác | Dữ liệu cần chỉ ra |
|---|---|---|
| Đọc nguồn và lập lịch | Giữ mẫu 36 MiB, lần lượt chạy FULL, Tắt Mốc 1 và Tắt Mốc 2. | `stagedBytes` cho biết số byte chép tạm. `peakWorkers` cho biết số tác vụ đồng thời cao nhất. Đọc thêm `durationMs` để so tổng thời gian. |
| Giao diện và ghi tạm | So lần lượt FULL với Tắt Mốc 3 rồi Tắt Mốc 4. | `publications`, `progressWrites` và `confirmedParts`. Đối chiếu đủ 36 phần ở lượt thành công. |
| Thử lại | Bật thử lỗi 503 ở cả hai cấu hình so sánh. | `retries` và `scheduledWaitMs`. Muốn kiểm tra mất mạng, dùng bài `DeviceProbeTest.network` riêng. |
| Tiếp tục và hủy | Tắt lỗi, tạm dừng khi đã có phần xác nhận, tiếp tục. Dùng lượt khác để hủy. | `reusedBytes`, `attemptedBytes`, `confirmedBytes`. Thời gian ngắt HTTP khi máy chủ không trả lời cần bài `DeviceProbeTest.cancellation`. |
| Thời gian trước tải | Mở bảng ở câu 11 hoặc chạy Macrobenchmark trên cùng APK Optimized. | Hai chỉ số `timeToInitialDisplayMs` và `FluxioLabReadyFirstMs`. CSV tải tệp không chứa hai chỉ số này. |

**Tư liệu để mở khi trả lời** · [Đo riêng Mốc 1–4](../bq-work/ANDROID_LIVE_2026-12-16.md) · [Ngắt mạng và hủy](../bq-work/ANDROID_DEVICE_2026-12-16.md) · [Thay đổi một byte](../bq-work/ANDROID_PILOT_2026-12-16.md) · [Normal có lỗi 503](../bq-results/bq-lab-7c1a090c/normal-lab.csv) · [FULL có lỗi 503](../bq-results/bq-lab-7c1a090c/optimized-lab.csv) · [Tạm dừng và tiếp tục](../bq-results/bq-lab-7c1a090c/resume-lab.csv) · [Cách đo Mốc 7](../bq-work/PLAN_ART.md)

---

**Cách tập phản biện** — Người hỏi nêu số câu. Người trả lời có 30 giây để nêu kết luận, dẫn một bằng chứng và nói giới hạn. Nếu cần đối chiếu, mở liên kết bên dưới câu trả lời. [Xem slide](Fluxio-30-slide-v2.pptx) · [Lời thuyết trình](Fluxio-Loi-thuyet-trinh-30-slide-v2.docx) · [Hướng dẫn chạy demo](../bq-demo-7/HUONG-DAN.md)
