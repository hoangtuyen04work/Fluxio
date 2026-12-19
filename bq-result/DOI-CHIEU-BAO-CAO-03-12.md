# Đối chiếu báo cáo Fluxio ngày 03/12 với bản bảy mốc

[Bản gốc 03/12](../docs/report/FLUXIO_Nhom_9_Bao_cao_Toi_uu_Tai_len_Android_so_lieu_20261203.docx) · [Bản mới](Fluxio-Nhom-9-Bao-cao.docx) · [Bản in](Fluxio-Nhom-9-Bao-cao.pdf)

## Cách vận dụng hai bài tham khảo

- **Nhóm 7, MyQuizApp.** Bài đi từ hạn chế cụ thể của ứng dụng tới cơ chế Android, nêu vị trí sửa trong mã và bàn về sai số của phép đo. Bản Fluxio dùng cùng cách đặt câu hỏi cho từng mốc ở chương 3 và trả lời bằng dữ liệu ở chương 4. Ví dụ, số lần phát trạng thái và tỷ lệ khung vượt hạn được giải thích riêng ở trang 16 và 25.
- **Nhóm 6, SocialApp.** Bài tách nền tảng lý thuyết khỏi kiến trúc triển khai, dùng ví dụ tính toán và bảng đối chiếu cuối chương. Bản mới minh họa cách chia tệp ở trang 9, kiểm chứng lại bằng phần dư 241 byte ở trang 32 và tổng hợp giới hạn từng mốc ở trang 34.
- **Trình bày.** Dùng bố cục năm chương, bìa Học viện và Khoa, biểu trưng từ bài Nhóm 7, thông tin giảng viên theo hai bài mẫu. Tên đề tài, lớp, họ tên và mã sinh viên lấy từ slide Nhóm 9. Bản 03/12 để trống tên giảng viên nên cần xác nhận tên ThS. Lê Bá Cường trước khi nộp. Không lấy kết quả đo của hai nhóm làm bằng chứng cho Fluxio.

## Phần giữ và phần thay

| Mục trong bản 03/12 | Quyết định biên tập và căn cứ | Trang mới |
|---|---|---|
| Mở đầu và 1.1–1.3 | Giữ bài toán tệp lớn, mở bằng trường hợp ghi 9,375 MiB nhưng chỉ có 8 MiB được xác nhận. | 2, 6 |
| 1.4 và 2.1–2.2 | Giữ nguyên lý đọc theo luồng, bộ đệm 64 KiB, URI và multipart. Bổ sung định vị nguồn, đường sao chép dự phòng và xác minh phần bằng SHA-256. | 9, 11, 14, 17 |
| 1.5 | Bỏ mô tả Normal là single PUT. Hai bản nghiên cứu đều gọi uploadMultipart. Phân biệt hai bản ứng dụng với các cấu hình trong Optimized. | 7–8, 13 |
| 2.3 | Thay ví dụ semaphore theo lô bằng runPartQueue với hàng đợi có giới hạn. Tách M3, M4, M5 và M6. Mô tả dịch vụ tiền cảnh cùng giới hạn sau khi tiến trình chết. | 15–19 |
| 2.4 | Rút gọn quota và quản trị máy chủ. Giữ sơ đồ trách nhiệm giữa Android, dịch vụ điều khiển và MinIO bằng mô tả và bảng so môi trường. | 7 |
| Nội dung mới | Thêm ART, profile, TTID và trace vào phòng thử. Thêm chọn tệp, điều khiển phần và lưu kết quả. | 12, 20–22, 28, 32 |
| 3.1–3.5 | Thay số liệu 03/12, tệp 3 GiB và so sánh đường mạng bằng dữ liệu 16–19/12. Tách đo riêng từng mốc, đo tổng hợp, thử lỗi và kiểm tra chức năng. | 23–32 |
| 3.6–3.8 | Giữ mục tiêu phục hồi. Dùng ca sửa một byte, mở lại tiến trình, tạm dừng và tiếp tục. Công bố cỡ mẫu, ảnh hưởng môi trường và giới hạn phiên bản. | 26, 31–33 |
| Kết luận, tài liệu và phụ lục | Giới hạn kết luận theo từng chỉ số, bổ sung địa chỉ mã, CSV, JSON và cách lặp bài thử. | 34–38 |

## Phạm vi đã kiểm tra

Đọc mã tại 2a1c53e, các bản ghi CSV, JSON và nhật ký hiện có. Không chạy lại benchmark. Số đo ART thuộc APK 0a7678e8 ngày 18/12. Bản thêm chọn tệp 2de1f79e ngày 19/12 đã kiểm tra chức năng và đóng gói profile. Chưa đo lại hiệu năng trên APK này hay trên điện thoại thật. Mục lục có liên kết nội bộ với số trang theo bản đã xuất. Nếu dàn lại Word, kiểm tra lại số trang trong mục lục và danh mục.
