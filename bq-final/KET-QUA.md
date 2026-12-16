# Kết quả kiểm tra hai bản Fluxio trên Android

## Phạm vi và điều kiện

Hai APK benchmark trên cùng một máy ảo Android 14 API 34 x86_64, 2 lõi ảo, RAM 2.048 MiB, màn hình 720 × 1.440, kết xuất bằng phần mềm. Máy chủ thử Python chạy trên máy tính, nhận từng phần qua HTTP và xác minh SHA-256 theo đúng số phần, dung lượng và nội dung mẫu. Máy chủ không lưu tệp người dùng. Kết quả không mô tả tốc độ mạng di động, dịch vụ lưu trữ thật hoặc thiết bị vật lý.

Normal là bản đối chứng được xây dựng cho nghiên cứu. Cả hai dùng multipart và bộ đệm 64 KiB. Normal xử lý một phần mỗi lần và chép nguồn vào bộ nhớ đệm. Optimized FULL có thể đọc trực tiếp nếu nguồn cho phép định vị, dùng tối đa bốn tác vụ và điều tiết tiến độ. Tệp nguồn do ứng dụng tạo bên ngoài đồng hồ. Thời gian tải tính cả chuẩn bị nguồn, truyền, chờ mạng và hoàn tất.

## Tải mới không gây lỗi

Mỗi bản chạy đúng một lần cho từng dung lượng. Thứ tự chạy là Normal trước với 100 và 1.024 MiB, Optimized trước với 10 và 500 MiB. Mỗi dòng đều hoàn tất, không thử lại, không dùng lại dữ liệu cũ. Không ghép các lượt có lỗi hoặc các đợt thử trước vào bảng.

| MiB | Bản | Giây | MiB/s | CPU ms | Heap đỉnh MiB | PSS tại một thời điểm MiB | Lần phát | Ghi tạm | Xác nhận |
|---:|---|---:|---:|---:|---:|---:|---:|---:|---:|
| 10 | Normal | 21,058 | 0,47 | 5972 | 8,05 | Chưa lấy | 183 | 40 | 10/10 |
| 10 | Optimized | 11,319 | 0,88 | 3554 | 11,11 | Chưa lấy | 46 | 0 | 10/10 |
| 100 | Normal | 86,806 | 1,15 | 36540 | 9,56 | Chưa lấy | 1728 | 400 | 25/25 |
| 100 | Optimized | 47,653 | 2,10 | 12092 | 10,61 | Chưa lấy | 309 | 0 | 25/25 |
| 500 | Normal | 409,293 | 1,22 | 170699 | 8,49 | 60,53 | 8553 | 2000 | 50/50 |
| 500 | Optimized | 209,564 | 2,39 | 48150 | 9,39 | 63,89 | 1356 | 0 | 50/50 |
| 1024 | Normal | 580,141 | 1,77 | 298490 | 8,50 | 60,08 | 17475 | 4096 | 64/64 |
| 1024 | Optimized | 323,103 | 3,17 | 88746 | 9,22 | 59,04 | 2359 | 0 | 64/64 |

- Tệp 10 MiB có thời gian tải giảm 46,2%. Dữ liệu của cặp 1 nằm trong [run2-normal](bq-results/run2-normal-lab.csv) và [run2-optimized](bq-results/run2-optimized-lab.csv).
- Tệp 100 MiB có thời gian tải giảm 45,1%. Dữ liệu của cặp 1 nằm trong [run1-normal](bq-results/run1-normal-lab.csv) và [run1-optimized](bq-results/run1-optimized-lab.csv).
- Tệp 500 MiB có thời gian tải giảm 48,8%. Dữ liệu của cặp 1 nằm trong [run3-normal](bq-results/run3-normal-lab.csv) và [run3-optimized](bq-results/run3-optimized-lab.csv).
- Tệp 1024 MiB có thời gian tải giảm 44,3%. Dữ liệu của cặp 1 nằm trong [run4-normal](bq-results/run4-normal-lab.csv) và [run4-optimized](bq-results/run4-optimized-lab.csv).

Tốc độ hữu ích bằng dung lượng được xác nhận mới chia cho thời gian cả lượt. Mức giảm thời gian bằng 100 × (1 − thời gian Optimized / thời gian Normal). Ở tệp 1024 MiB, đỉnh heap lấy mẫu tăng từ 8,50 lên 9,22 MiB. Optimized bỏ được bản sao trên đĩa với nguồn mẫu. Không thể dùng lượng byte tránh ghi trên đĩa để suy ra lượng RAM tiết kiệm.

Heap phản ánh vùng nhớ Java/Kotlin và được lấy mẫu 100 ms. PSS là số đo từ dumpsys meminfo của tiến trình, có phân bổ phần bộ nhớ chia sẻ. Tệp có đuôi -pss.txt lưu đúng một lần đọc trong lúc truyền, không phải đỉnh hoặc trung bình. Mẫu PSS lấy gần thời điểm chụp ảnh, ở các mức tiến độ có thể khác nhau. Hai phép đo không đại diện cho cùng loại bộ nhớ. Thời gian CPU cũng có thể chồng lên thời gian chờ nên không cộng hai đại lượng.

Các kích thước dùng cách chia phần riêng. Hai bản cùng kích thước dùng cùng số phần. Không lấy chênh lệch giữa hai cỡ tệp để quy nguyên nhân cho một kỹ thuật. Số liệu mới chỉ đủ mô tả từng lần thử. Cần lặp và đảo thứ tự tại mỗi cỡ tệp trên điện thoại thật để đánh giá độ ổn định.

## Thử lỗi và phục hồi

- Máy chủ từ chối đúng một lần xin địa chỉ đầu tiên. Normal, TWO_WORKERS và FULL lần lượt mất 50,694, 24,976 và 20,270 giây. Cả ba đều thử lại đúng một lần và xác nhận đủ 36 phần. Lịch thử lại khác nhau khiến kết quả này phụ thuộc vào cả chính sách xử lý lỗi.
- Optimized tạm dừng khi đã ghi 12,5 MiB vào luồng, dùng lại 11 MiB và gửi tiếp 25 MiB. Kiểm thử đưa Activity xuống nền, xác minh có thêm phần được xác nhận, mở lại và tạo lại Activity. Không kiểm tra tự khởi chạy sau force-stop.
- Ảnh trực tiếp ở 500 MiB cho thấy 849/861 khung quá hạn tại thời điểm quan sát trên Optimized. Đây là số khung được báo trong thời gian bảng hiển thị. Máy ảo còn chậm khi vẽ và số khung trễ cao. Chưa đủ bằng chứng để khẳng định giao diện mượt hơn hoặc kết luận nguyên nhân duy nhất.
- Tên lịch sử đôi khi dùng MB hoặc GB cho các giá trị chia theo 1.024. Hãy dùng số byte CSV và đơn vị MiB, GiB trên bảng thực nghiệm. Một MiB bằng 1.048.576 byte.

## Kiểm tra bản dựng

Hai APK có mã gói riêng và chữ ký v2 hợp lệ. Mỗi bản đạt 46/46 kiểm thử đơn vị. Hai bài kiểm tra máy chủ thử xác minh quy tắc chia mẫu, phát hiện phần sai và từ chối hoàn tất thiếu dữ liệu. Dữ liệu từ các phép đo MinIO và tách M1 đến M6 trong các slide 8–23 thuộc các bản trước, chỉ dùng với đúng phạm vi của từng phép đo. Chưa chạy lại toàn bộ hệ thống Spring Boot và MinIO trên APK bàn giao.

