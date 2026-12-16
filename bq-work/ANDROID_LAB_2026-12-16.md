# Fluxio · Kết quả kiểm tra trên giao diện Android

16/12/2026 · [Cách chạy](ANDROID_LAB.md) · [Thư mục ảnh và CSV](../bq-results/bq-lab-5e6fa660/)

## Bốn kịch bản tự động

Trên một AVD Android 14 API 34, 720 × 1280, 2 lõi ảo, mỗi lần chạy một bản benchmark. Hai APK cùng thiết bị và cùng mẫu 36 MiB. Tệp được tạo trong cache riêng trước khi bắt đầu đồng hồ. Máy chủ Python qua 10.0.2.2 kiểm tra SHA-256 các phần và danh sách hoàn tất. Không có Spring Boot hoặc MinIO trong các lượt này.

| Cơ chế | [Normal](../bq-results/bq-lab-5e6fa660/normal-lab.csv) | [Optimized 2 tác vụ](../bq-results/bq-lab-5e6fa660/two-lab.csv) | [Optimized FULL](../bq-results/bq-lab-5e6fa660/optimized-lab.csv) |
|---|---:|---:|---:|
| M1 · Sao chép thêm vào cache | 36 MiB | 0 | 0 |
| M2 · Số tác vụ đồng thời lớn nhất | 1 | 2 | 4 |
| M3 · Số lần phát tiến độ | 653 | 164 | 167 |
| M4 · Số lần ghi tạm | 144 | 0 | 0 |
| M5 · Chờ đã lên lịch sau một lỗi 503 | 5.000 ms | 720 ms | 704 ms |
| M6 · Chủ sở hữu lượt truyền | ViewModel | Dịch vụ tiền cảnh | Dịch vụ tiền cảnh |
| Thời gian của lượt | 44,458 s | 24,660 s | 28,636 s |
| Thời gian CPU tiến trình | 11.724 ms | 7.645 ms | 8.360 ms |
| Tệp hoàn tất | 36/36 phần | 36/36 phần | 36/36 phần |

Ba lượt này đều bật lỗi 503 ở lần xin URL đầu và có chụp ảnh trong lúc truyền. Mỗi cấu hình chỉ có một lượt. Việc hai tác vụ xong trước bốn tác vụ là quan sát cần kiểm tra thêm, chưa đủ để đổi mặc định. Thứ tự thật là FULL, tạm dừng và tiếp tục FULL, TWO_WORKERS, Normal. Không dùng các lượt này để ước lượng mức tăng tốc trung bình hoặc thay thế các đối chứng trước.

**M6 · Kịch bản riêng không bật 503.** [Bảng tạm dừng và tiếp tục](../bq-results/bq-lab-5e6fa660/resume-lab.csv) có hai dòng. Lượt đầu ghi vào luồng 8,25 MiB, chỉ 7 MiB được xác nhận. Thời gian từ yêu cầu tạm dừng đến thoát khối truyền là 273 ms. Khi tiếp tục, ứng dụng đối soát và dùng lại 7 MiB, gửi 29 MiB còn lại. Bài thử chuyển Activity về CREATED, xác nhận thêm dữ liệu được ACK khi màn hình dừng, sau đó mở lại và tạo lại Activity. Đã quan sát UploadService ở trạng thái foreground trên AVD. Không đồng nghĩa có thể tiếp tục chạy sau khi tiến trình bị hệ điều hành kết thúc.

## Bằng chứng

| Normal | Optimized |
|---|---|
| ![Normal đang chạy](../bq-results/bq-lab-5e6fa660/normal-running.png) | ![Optimized đang chạy](../bq-results/bq-lab-5e6fa660/optimized-running.png) |

Xem [cấu hình](../bq-results/bq-lab-5e6fa660/optimized-controls.png), [hai tác vụ](../bq-results/bq-lab-5e6fa660/two-running.png) và [sau khi tạm dừng](../bq-results/bq-lab-5e6fa660/resume-paused.png). Các ảnh là thời điểm lấy mẫu, có thể nằm giữa hai lần nhận phần. Biểu đồ tốc độ cùng các chỉ số CPU và heap lấy mẫu độc lập với lần cập nhật ACK. Thẻ lịch sử chung vẫn ghi MB theo phép chia 1.024, bảng đo chuyên biệt dùng MiB. Lấy số byte trong CSV làm chuẩn.

## Bản đã chạy

- Normal SHA-256 `37CEDDF5365FCEE43D595946DC3F46594B58A436FD5587958840DE76E2568226`
- Optimized SHA-256 `CC993715A6380392A37DBFEC18CD76032622CEB54D4EF1D2CE406A57BCA925F5`
- 44 unit test và 2 kiểm thử Android hồi quy mỗi bản đạt. 5 kiểm thử công cụ Python đạt. Lần đầu công cụ không tìm thấy nút vào phòng thử. Đã sửa cách duyệt cây trợ năng và chạy lại đủ bốn kịch bản. Không sửa APK ứng dụng giữa các lượt.
- Bằng chứng cũ trên các bản APK khác được giữ riêng. Chưa đo lại MinIO, Perfetto, mất mạng bằng chế độ máy bay, tiến trình chết hoặc thử điện thoại thật trên hai APK này.

## Kiểm tra xuất tệp độc lập

Sau suite, mở lại ứng dụng, dùng menu đổi từ TWO_WORKERS về FULL, tắt lỗi 503 và chạy một lượt mới. Cuộn xuống, mở [Xem chi tiết M1–M6](../bq-results/bq-lab-5e6fa660/full-details.png), dùng **Xuất CSV** và lưu vào Downloads bằng trình chọn tệp của Android. [CSV xuất trực tiếp](../bq-results/bq-lab-5e6fa660/full-export.csv) khớp mã 82450bdd trên thẻ, thời gian 17.628 ms, CPU 4.873 ms, 36/36 phần, 123 lần phát và 0 lần retry. Đây là một lần kiểm tra luồng xuất tệp, không ghép vào nhóm có 503.
