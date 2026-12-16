# Fluxio · Nhóm 9 · Lớp L03

## Mở bản bàn giao

Giải nén gói trước khi chạy. Mở Fluxio-Nhom-9.pptx và Fluxio-Loi-thuyet-trinh.docx để trình bày. Mở Ket-qua.html bằng trình duyệt để xem lại ảnh trên Android và kết quả đã lưu khi không thể chạy máy ảo.

Hai tệp cài đặt là Fluxio-Normal.apk và Fluxio-Optimized.apk. Đây là bản benchmark ký nội bộ, cùng cài được trên một máy. Ứng dụng không yêu cầu quyền vẽ đè lên ứng dụng khác. Phòng thử dùng tệp do Fluxio tạo, không lấy tài liệu cá nhân.

## Chạy trên máy ảo Android

1. Mở một máy ảo trong Android Studio, ưu tiên API 34. Để trống ít nhất 2,5 GiB trong máy ảo nếu chọn mẫu 1 GiB trên Normal. Chờ Android khởi động xong. Máy tính cần Python 3.
2. Mở PowerShell tại thư mục vừa giải nén. Nếu chính sách PowerShell cho phép chạy script, dùng lệnh dưới để cài hai APK và bật máy chủ thử. Khi đã cài, bỏ tham số -Install. Nếu nhiều máy ảo đang chạy, thêm -Serial emulator-5554 và thay số theo adb devices.

       .\Demo.ps1 -Install

3. Cách thủ công tương đương là kéo lần lượt hai APK vào cửa sổ máy ảo, sau đó chạy lệnh sau trong thư mục này.

       python -B .\bq_device_fixture.py

4. Chờ dòng “Fluxio HTTP lab ready”, giữ cửa sổ đó mở. Chọn Thực nghiệm Android ở màn hình đầu của mỗi ứng dụng. Cho phép thông báo trên Optimized khi được hỏi. Phòng thử không cần tài khoản. Máy ảo kết nối đến 10.0.2.2 qua cổng 18081. Máy chủ thử chỉ lắng nghe trên máy tính tại 127.0.0.1, giữ phiên trong RAM và kiểm tra SHA-256 từng phần. Khi trình diễn xong, xuất CSV trước khi thoát rồi dừng máy chủ bằng Ctrl+C.
5. Nếu cài đặt báo chữ ký không khớp, hãy thử trên một máy ảo mới. Không cần gỡ ứng dụng đang giữ dữ liệu. Nếu cổng bận, kiểm tra có cửa sổ máy chủ thử đang mở hay không. Tránh bật đồng thời hai bản máy chủ.

## Kịch bản trình diễn tại lớp

- Tải mới. Cùng chọn 36 MiB trên Normal và Optimized FULL. Tắt lỗi 503, chạy từng bản một. Chờ đủ 36 xác nhận, mở Xem chi tiết M1–M6, xuất CSV. Có thể tăng lên 100 hoặc 500 MiB nếu đủ thời gian. Không chạy đồng thời hai bản khi muốn so tốc độ.
- Mất phản hồi tạm thời. Bật Thử lỗi HTTP 503 cho cả hai. Máy chủ từ chối lần xin URL đầu tiên của một phiên mới. Mở chi tiết, so số lần thử và thời gian hẹn. Đây là lỗi máy chủ trả về, khác với việc cắt mạng.
- Tiếp tục. Tắt 503, chạy FULL với 36 MiB. Bấm Home rồi mở lại, chờ vài ô xanh, bấm Tạm dừng, sau đó Tiếp tục. Đừng bấm Hủy vì lệnh này yêu cầu bỏ phiên. Ở lượt tiếp tục, đối chiếu lượng dùng lại, lượng gửi mới và số phần xác nhận cuối. Không tắt máy chủ thử giữa chừng.
- So tác vụ. Trong Optimized, chọn NO_M2, TWO_WORKERS, FULL để so 1, 2, 4 tác vụ. Các tùy chọn NO_M1 đến NO_M6 lần lượt tắt từng nhóm kỹ thuật. Chọn lại FULL trước khi trình diễn chính.

## Cách đọc biểu đồ

Cột xanh biểu diễn tốc độ ghi dữ liệu vào luồng gửi, tính theo số byte tăng lên trong khoảng lấy mẫu thực tế, thường khoảng 500 ms. Cột có thể gồm dữ liệu gửi lại. Đường vàng biểu diễn trung bình có trọng số thời gian trong 3 giây gần nhất, khi mới bắt đầu thì dùng phần thời gian đã có. Hai dấu hiệu này dùng chung thang MiB/s. Biểu đồ cuộn trong 15 giây và tự điều chỉnh trục đứng. Khi đối chiếu hai ứng dụng, đọc giá trị số và thang đo.

Heap là vùng nhớ Java/Kotlin đang sử dụng. CPU / mẫu là số mili giây CPU của tiến trình giữa hai lần lấy mẫu. Khung trễ là khung có thời gian xử lý vượt hạn riêng do Android cung cấp từ API 31. Mẫu chỉ thu khi bảng hiển thị, bắt đầu lại sau khi trở về từ nền. Khung tĩnh không phát sinh liên tục. Số báo cáo FrameMetrics bị mất hiển thị riêng nếu có. Các số này giúp quan sát trực tiếp, không đại diện cho toàn bộ màn hình điện thoại. CSV tổng hợp cả lượt, không ghi chuỗi mẫu biểu đồ hoặc chỉ số khung.

Ô vàng là phần đang truyền, ô xanh là phần có xác nhận. Tốc độ trung bình cuối lượt lấy (confirmedBytes − reusedBytes) chia cho 1.048.576 rồi chia cho durationMs / 1.000. Không dùng lượt có lỗi, tạm dừng hoặc tiếp tục làm phép so sánh tải mới.

## Phạm vi

Phòng thử có năm mẫu, lần lượt là 10 × 1 MiB, 36 × 1 MiB, 25 × 4 MiB, 50 × 10 MiB và 64 × 16 MiB. Hai bản dùng cùng tệp mẫu với từng kích thước. Normal có thể cần một bản sao đĩa cùng kích thước. Tệp thử nằm trong cache riêng, ứng dụng thay mẫu khi đổi cỡ. Đồng hồ tải không tính lúc tạo mẫu.

Để tải tệp của người dùng, cần hạ tầng ứng dụng Fluxio với Spring Boot, PostgreSQL và MinIO cùng tài khoản hợp lệ. Máy chủ Python chỉ phục vụ phòng thử trên Android Emulator. Giới hạn 5 GiB/tệp của backend không phải mức đã kiểm chứng bằng phòng thử. APK benchmark dành cho trình diễn, chưa phát hành trên cửa hàng ứng dụng.

Trong bq-results, normal-lab.csv, two-lab.csv, optimized-lab.csv và resume-lab.csv là các kịch bản lỗi và tạm dừng. Các cặp tải mới có tên bắt đầu bằng run. Các CSV có tiền tố bq- là bằng chứng của các đợt đo trước, tách riêng theo môi trường ở slide 8–23. summary.json liên kết các lượt của hai bản bàn giao. Mã SHA-256 tập tin được ghi trong SHA256SUMS.txt.
