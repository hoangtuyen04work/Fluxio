# Hướng dẫn làm việc với Fluxio

## Bắt đầu hoặc tiếp tục phiên

1. Đọc `bq-work/HANDOFF.md` trước khi khảo sát mã nguồn.
2. Đọc phần mới nhất của `bq-work/SESSION_LOG.md`.
3. Kiểm tra nhánh và working tree bằng Git. Đối chiếu ghi chú với mã hiện tại; ghi chú không thay thế bằng chứng chạy thực tế.
4. Chỉ đọc các tệp liên quan đến công việc tiếp theo trong handoff. Không quét/đọc lại toàn dự án nếu không có thay đổi lớn, ghi chú thiếu hoặc bằng chứng mâu thuẫn.
5. Khi cần, đọc mục liên quan trong kế hoạch A–Z và OpenSpec; không mặc định tiến độ trong tài liệu cũ vẫn đúng.

## Ghi chép bắt buộc theo yêu cầu người dùng

- Sau mỗi giai đoạn có ý nghĩa, cập nhật `HANDOFF.md`: trạng thái hiện tại, quyết định, việc đã làm, kiểm chứng, vấn đề còn mở và bước kế tiếp.
- Cuối phiên hoặc khi bàn giao, thêm một mục vào `SESSION_LOG.md`: yêu cầu, tệp thay đổi, kết quả kiểm tra, hạn chế và việc tiếp theo. Không ghi đè lịch sử.
- Tách rõ kế hoạch, mã đã triển khai và kết quả đã đo. Chưa chạy test/benchmark phải ghi chưa chạy.
- Ghi đường dẫn và tên lớp/hàm cần đọc tiếp để phiên sau tiếp tục trực tiếp.
- Không ghi token, mật khẩu, presigned URL hoặc dữ liệu nhạy cảm vào note/report.
- Giữ ghi chú đủ ngắn để đọc trước; chi tiết dài nằm trong kế hoạch hoặc báo cáo chuyên đề và được liên kết.

## Quy ước thư mục mới

- Các thư mục công việc mới phải có tiền tố `bq-` để phân biệt với tài nguyên cũ. Kế hoạch, handoff và nhật ký hiện nằm trong `bq-work/`.
- Dùng các tên rõ mục đích như `bq-reports`, `bq-results`, `bq-tmp` khi cần; không tạo thư mục trước khi có nhu cầu.
- Không ghi kết quả mới vào thư mục benchmark/report cũ hoặc đổi tên thư mục cũ hàng loạt.
- Đường dẫn mã nguồn, package và thư mục sinh bởi Gradle/Android tuân thủ cấu trúc công cụ; quy ước này không yêu cầu đổi tên `src`, `build` hoặc sao chép dự án.
- `AGENTS.md` ở root là điểm vào hướng dẫn; tài liệu làm việc nằm trong thư mục `bq-`.

## Định hướng nghiên cứu đã chốt

- Android là trung tâm; backend/MinIO là hạ tầng hỗ trợ.
- Chỉ hai bản ứng dụng: Normal phổ thông, ít tối ưu và Optimized áp dụng các phương pháp được kiểm chứng.
- Baseline Normal là bản xây cho nghiên cứu, không tuyên bố là lịch sử nguyên trạng. Không thêm độ trễ giả hoặc cố tình làm sai dữ liệu để tạo kết quả.
- Sáu hướng: bộ nhớ–I/O, lập lịch, Compose/progress, checkpoint, kết nối/retry, vòng đời/cancellation.
- Người dùng làm một mình với AI hỗ trợ và chỉ có hai ngày làm việc. Lịch 30 ngày trong kế hoạch cũ chưa phải lịch thực thi hiện tại.
- Không tự khôi phục/xóa thay đổi của người dùng. Không commit, push hoặc chạy dịch vụ chỉ vì ghi chú đề cập; thực hiện theo nhiệm vụ được giao.
