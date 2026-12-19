# Nhật ký làm việc Fluxio

Ghi theo thứ tự thời gian, thêm mục mới ở cuối. Thời gian dùng Asia/Saigon. Không ghi credential hoặc signed URL.

## 15/12/2026 — Khảo sát và định hướng nghiên cứu Android

### Yêu cầu và quyết định

- Phân tích chủ đề các nhóm từ workbook; tham khảo báo cáo và slide nhóm 7.
- Android là trung tâm của Fluxio; giữ đề tài truyền tệp.
- Chỉ hai bản Normal/Optimized; Normal là baseline phổ thông xây cho nghiên cứu; Optimized tái sử dụng và phát triển các kỹ thuật có ích.
- Sáu hướng đã chốt: bộ nhớ–I/O, lập lịch, Compose/progress, checkpoint, kết nối/retry, vòng đời/cancellation.
- Người dùng có hai ngày, một mình với AI code. Lịch 30 ngày trong plan phải thu gọn trước triển khai.

### Đã làm

- Đọc nguồn đăng ký, mã cốt lõi Android/backend, đặc tả và benchmark cũ.
- Đọc báo cáo nhóm 7, toàn bộ 15 trang slide và hình minh họa.
- Tạo `docs/research/FLUXIO_ANDROID_RESEARCH_PLAN_A_Z.md`: 26 mục, 26 mốc A–Z, sáu phương pháp, thiết kế hai APK và protocol thực nghiệm.
- Kiểm tra cấu trúc plan: 26 mục theo thứ tự, mốc A–Z đủ, code fence cân bằng, không còn TODO/TBD/FIXME tại thời điểm kiểm tra.
- Tạo và chuyển sang `bq-dev` sau khi lệnh Git ghi `.git` được cho phép. Không commit/push.
- Dọn 19 file tạm trong `tmp/group7-review`; thư mục tmp rỗng được xóa. Giữ tài liệu nguồn, benchmark và thư mục artifact cũ có Git tracking.

### Phát hiện quan trọng

- NORMAL hiện tại đã streaming; không thể dùng nó làm bằng chứng tiết kiệm RAM so với đọc nguyên file khi không có đối chứng đó.
- Luồng UI qua FluxioClient/ViewModel khác engine Room/WorkManager đã xây riêng; cần tích hợp thật trước khi nhận là tính năng đang dùng.
- Concurrency hiện tại cố định; part size cố định trong phiên; không tùy tiện đổi part size khi resume.
- Đo cũ có cả trường hợp multipart chậm hơn; không có bảo đảm cấu hình mới luôn thắng.
- Heap sampler và UID TX có giới hạn; không suy ra toàn RAM, pin hoặc redundant payload chính xác.

### Kiểm chứng và giới hạn

- Có kiểm tra filesystem, Git branch/status và xác nhận target temp đã xóa.
- Chưa sửa mã ứng dụng, chưa tạo flavor/APK mới.
- Chưa chạy build, unit test, Android integration hoặc benchmark mới trong phiên này.
- Mã/doc/report cũ không được coi là đã xác minh runtime bởi lượt đọc này.

### Thay đổi không thuộc assistant cần bảo toàn

- DOCX Meetio được đánh dấu xóa; PPTX minh họa được sửa; PDF minh họa và `thamkhao/` chưa tracked. Không tự restore/xóa các thay đổi này.

## 15/12/2026 — Thiết lập ghi chú bàn giao theo yêu cầu

### Yêu cầu

Ghi report/note sau khi làm và hoàn thành để phiên mới tiếp tục trực tiếp, không đọc toàn dự án từ đầu.

### Tệp tạo

- `AGENTS.md`: hướng dẫn đọc handoff/log trước, rà code theo phạm vi, cập nhật note mỗi giai đoạn và cuối phiên.
- `docs/research/HANDOFF.md`: quyết định mới nhất, hiện trạng, bản đồ mã, Git, việc hoàn thành, bước tiếp theo và giới hạn kiểm chứng.
- `docs/research/SESSION_LOG.md`: lịch sử phiên và mẫu ghi tiếp.

### Kiểm tra

- Xác minh nhánh `bq-dev` và working tree trước khi tạo ghi chú.
- Kiểm tra ba file tạo thành công, các liên kết handoff/log/plan có đích tồn tại.
- Không chạy test ứng dụng vì thay đổi chỉ là tài liệu và hướng dẫn làm việc.

### Tiếp theo

Khi có yêu cầu triển khai, cập nhật lịch hai ngày và kiểm tra môi trường build/thiết bị; bắt đầu flavor/common engine/telemetry. Không tự nhận sáu tối ưu đã hoàn thành.

## 15/12/2026 — Đặt nhãn bq cho thư mục công việc mới

- Yêu cầu: thư mục mới mang nhãn `bq-xxx` để phân biệt với tài nguyên cũ.
- Tạo `bq-work/`, chuyển vào ba file `HANDOFF.md`, `SESSION_LOG.md`, `FLUXIO_ANDROID_RESEARCH_PLAN_A_Z.md`; xóa `docs/research/` vì rỗng.
- Cập nhật đường dẫn bắt đầu phiên trong `AGENTS.md` và quyết định trong handoff; đồng bộ đường dẫn dự kiến trong plan.
- Quy ước tiếp theo: `bq-reports`, `bq-results`, `bq-tmp` khi cần; không đổi tên source, thư mục công cụ hay thư mục cũ.
- Kiểm chứng: ba file tồn tại tại vị trí mới; đường dẫn AGENTS trỏ đúng. Không thay đổi code ứng dụng, không cần chạy test ứng dụng.
- Đường dẫn `docs/research/` trong những mục lịch sử phía trên là vị trí trước khi di chuyển, không phải nơi làm việc hiện tại.

## 15/12/2026 — Dọn tài liệu ngoài đề tài và quay lại tối ưu Android

- Theo yêu cầu người dùng, xóa báo cáo, script, kết quả quét và ghi chú chi tiết về chẩn đoán dung lượng trong workspace.
- Giữ AGENTS.md, kế hoạch A–Z, handoff và lịch sử nghiên cứu Android; nhánh bq-dev. Không sửa mã nguồn hoặc thay đổi khác có sẵn.
- Kiểm tra thư mục chẩn đoán không còn, ba tài liệu bq-work còn đủ. Không chạy test ứng dụng vì chỉ dọn tài liệu.
- Bước tiếp theo: rút kế hoạch triển khai hai ngày, kiểm tra môi trường và phát triển hai bản Normal/Optimized khi được giao.

## Mẫu cho mục tiếp theo

```text
## YYYY-MM-DD — Tên giai đoạn
Yêu cầu / quyết định:
Tệp đã thay đổi:
Đã triển khai:
Kiểm chứng và bằng chứng:
Chưa làm / giới hạn / blocker:
Bước tiếp theo, tệp/lớp cần đọc:
```

## 16/12/2026 — Hai APK Android và kiểm tra truyền tệp

- Yêu cầu bắt đầu lập trình trên bq-dev. Giữ nguyên thay đổi tài liệu có sẵn. Không commit, push hoặc sửa backend.
- Cập nhật lịch hai ngày trong FLUXIO_ANDROID_RESEARCH_PLAN_A_Z.md, đánh dấu đối chứng cũ trong OpenSpec. Xem [hướng dẫn](ANDROID_DEMO.md) và [báo cáo kiểm tra](ANDROID_SMOKE_2026-12-16.md).
- Trong Fluxio-Android đã sửa build.gradle.kts của app, manifest, cấu hình mạng dev, MainActivity, FilesScreen, TransfersScreen, FluxioClient, AppDiagnostics, RoomTransferStore, TransferDao, UploadRetryPolicy và test. Thêm AndroidUploadSource.kt, AndroidUploadPolicy.kt, AndroidUploadHttp.kt. Cùng multipart cho hai flavor. Có preset bỏ từng M1–M6, không thêm ứng dụng.
- Kiểm chứng Gradle build và lintVital thành công sau khi bổ sung includeSubdomains cho mạng cục bộ. 40/40 unit test mỗi bản gồm AndroidUploadTest. 2/2 test Android mỗi bản gồm MultipartAndroidTest trên AVD Android 14 tạm. Cài song song và khởi động cả hai MainActivity thành công. Đã đóng và dọn AVD tạm. git diff --check sạch.
- HTTP thử nghiệm cục bộ, tệp 2.097.305 byte ghép đúng, không PUT trùng khi phát lại complete sau 401. Normal/Optimized phát trạng thái 43/12 lần, ghi tạm 8/0 lần. Mỗi bản mới một lượt, không dùng làm benchmark tốc độ.
- Còn thiếu backend thật, checksum sau download, đo khung hình, kiểm tra mất mạng và phục hồi sau kill. M6 hiện hủy HTTP, chưa có executor nền. Tiếp tục từ mục 9 HANDOFF.md và FluxioClient.uploadMultipart.

## 16/12/2026 — Kiểm chứng trên Spring Boot, PostgreSQL và MinIO

- Tiếp tục triển khai Android. Sửa FluxioClient, AndroidUploadSource, MultipartResumePlanner và test, RoomTransferStore, AppDiagnostics. Băm theo từng phần khi truyền, kiểm tra hash vùng nguồn khi tiếp tục, gửi lại phần thiếu bằng chứng, dọn staging sót khi chuẩn bị nguồn. Không sửa backend.
- Thêm RealStackTest.kt, bq-work/Run-AndroidPilot.ps1, Measure-AndroidPilot.ps1. Sửa lỗi khởi động MinIO trả lời kiểm tra sống trước khi tạo được bucket. Cập nhật ANDROID_DEMO.md, HANDOFF.md và [báo cáo](ANDROID_PILOT_2026-12-16.md). Lưu bq-results/bq-Study-992a9a60.csv và bq-Android-24MiB.html.
- Build Gradle benchmark và lintVital đạt. 42 unit test và 2 Android test hồi quy mỗi bản đều đạt. Maven package offline -DskipTests. 20 lượt RealStackTest đạt gồm 2 làm nóng, 8 đối chứng, 9 thăm dò, 1 phục hồi. Xác minh CSV có 20 runId riêng, 19 hash nguồn đầu giống nhau, lượt cuối khác do sửa một byte. Kiểm tra phép tính PowerShell và 6 lựa chọn biểu đồ bằng JavaScript. Chưa kiểm tra hình thức trên trình duyệt.
- Giới hạn và bước tiếp theo ở mục 9 HANDOFF.md. Đang dùng viewModelScope, chưa đo mạng gián đoạn, độ trễ hủy trên Android, khung hình và process death thực tế. Đã đóng AVD, dọn dữ liệu thử tạm, đóng Docker Desktop như trước phiên. Không commit hay push.

## 16/12/2026 — Đo M3, M5, M6 và kiểm tra khôi phục sau khi tiến trình chết

- Theo yêu cầu làm tiếp, sửa MainActivity, FluxioClient, AppDiagnostics, TransfersScreen. Thêm thẻ Tiếp tục/Bỏ phiên, phát lại complete không cần tệp. Sửa MultipartAndroidTest, thêm DeviceProbeTest, Run-AndroidDeviceProbes.ps1, bq_device_fixture.py. Hướng dẫn ở ANDROID_DEMO.md, số liệu và hạn chế ở [báo cáo thiết bị](ANDROID_DEVICE_2026-12-16.md).
- Build Gradle hai benchmark, lintVital, 42/42 unit test và 2/2 Android test hồi quy mỗi bản. Kiểm tra M3/M5/M6 trên Optimized qua preset. Kết quả bq-results/bq-M3-589cbfa4.csv và .perfetto-trace, bq-M5-160de5c0.csv, bq-M6-589cbfa4.csv, bq-RESTART-4d744f18.csv, bq-SOURCE-55017e45.csv, bq-Android-device.html. Chrome headless 375/1200 px thử 9 nút của 2 trang biểu đồ, không lỗi JS hay tràn chiều ngang.
- Lỗi máy chủ HTTP thử đóng kết nối và mất truy cập URI tạm sau khi kill đã được xử lý bằng Connection close tường minh và chọn tệp SAF với quyền đọc lưu lâu dài. Tiến trình khác chỉ gửi 2/4 MiB còn thiếu. Thử xóa nguồn và bỏ phiên đạt. Không thay đổi backend, không chạy lại thử MinIO. Máy ảo đã tắt chế độ máy bay, dừng và dọn. Không commit/push.
- Bước tiếp theo ở mục 9 HANDOFF.md. Phân biệt FrameMetrics khi phát lại tiến độ, HTTP thử lỗi và MinIO thật. Chưa đo điện thoại vật lý, chưa có tác vụ nền độc lập.

## 16/12/2026 — Đo M1–M4 khi đang truyền tệp và chuẩn bị demo

- Người dùng yêu cầu kiểm tra tiến độ và tiếp tục hoàn thiện. Đã kiểm tra bq-dev, tính lại CSV MinIO, đối chiếu hash hai APK với giai đoạn 3. Không sửa mã ứng dụng, backend hoặc tài liệu cũ của người dùng. Chưa commit/push. Quyền push từng báo 403 ở lần kiểm tra trước.
- Sửa DeviceProbeTest.kt, bq-work/bq_device_fixture.py, Run-AndroidDeviceProbes.ps1. Thêm measure_live.py, test_live.py. Cập nhật ANDROID_DEMO.md, HANDOFF.md, OpenSpec progress.md. Thêm [kết quả](ANDROID_LIVE_2026-12-16.md), [kịch bản 7 phút](ANDROID_DEFENSE.md), bq-results/bq-LIVE-95ce7524.csv và .html. Thêm liên kết giữa trang mới và bq-Android-24MiB.html, bq-Android-device.html.
- Gradle offline thành công 173 tác vụ, 14 chạy mới, unit test dùng lại XML đạt 42/42 mỗi flavor. Chạy lại AndroidJUnitRunner 2/2 mỗi bản trên AVD 34. 22/22 lượt liveUpload đạt, 2 làm nóng, 20 lượt đo. 4/4 test Python đạt, kiểm tra CSV và tái tạo HTML. Chrome 375 và 1200 px mở được 4 mục, 32 thanh, 13 dòng số liệu. Đã dừng máy chủ thử và AVD, dọn dữ liệu thử. Không chạy lại MinIO, phát lại M3, M5, M6 hay bài dừng tiến trình.
- M1/M2 cải thiện 4/4 khối. M3 còn nhiều khung quá hạn, M4 chưa giảm CPU ổn định. Chưa kiểm tra toàn màn hình, máy thật hoặc worker nền độc lập. Bước tiếp theo ở mục 9 HANDOFF.md.

## 16/12/2026 — Trình diễn trực tiếp M1–M6 trong hai APK

- Người dùng muốn ứng dụng tự trình diễn và đo sáu phương pháp. Thêm UploadExecution.kt, UploadService, ExperimentScreen.kt, TransferReport.kt, FileProvider benchmark và hai manifest. Sửa MainActivity, FluxioClient, AppDiagnostics, AndroidUploadHttp/Policy, UiModels, LoginScreen, TransfersScreen, AndroidUploadTest. Thêm ExperimentScreenTest, Run-AndroidLab.ps1, mở rộng bq_device_fixture.py và test_live.py. Xem [phòng thử](ANDROID_LAB.md), [báo cáo](ANDROID_LAB_2026-12-16.md), ANDROID_DEMO, ANDROID_DEFENSE, HANDOFF.
- Gradle offline thành công 173 tác vụ, 44/44 unit test và 2/2 Android test hồi quy mỗi bản. 5 Python test đạt. Một lần AVD bị System UI che và test không tìm được nút. Sửa duyệt cây trợ năng, build lại riêng gói AndroidTest. Đạt 4 kịch bản gồm 503 FULL, pause/resume khi Activity dừng và tạo lại, TWO_WORKERS và Normal. Bấm chọn FULL và xuất CSV qua trình chọn tệp Android ở lượt không có lỗi. Ảnh, bảng điều khiển và CSV trong bq-results/bq-lab-5e6fa660. Đã dừng máy chủ localhost, dọn AVD riêng.
- Mẫu 36 MiB có kiểm tra SHA-256 từng phần. Một lượt mỗi cấu hình không dùng để kết luận mức tăng tốc. Chưa chạy lại MinIO, Perfetto, kill process, thử thiết bị vật lý. Không sửa backend, không commit/push. Việc tiếp theo ở HANDOFF mục 9.
- Đã kiểm tra 6 runId duy nhất trong 5 CSV, các liên kết cục bộ và hash APK. Đóng gói bq-results/bq-Fluxio-Android-20261216.zip, kiểm tra CRC 26 tệp đạt, SHA-256 3E56D2A9A9695D7B4C402548F8E9FE5FF9CB46BB89AEDE6C4ADEB3E62719D61D. Bỏ qua gói ZIP trong Git theo bq-results/.gitignore.

## 16/12/2026 — Hoàn thiện PowerPoint Fluxio nhóm 9

- Theo yêu cầu làm PPTX trước, tham khảo 15 trang PDF của nhóm 7, đối chiếu thành viên và tên đề tài với bảng L03. Tạo [bản thuyết trình](../bq-presentation/Fluxio-Nhom-9.pptx), nguồn bq-work/bq-slides gồm deck.mjs, finish.mjs, Image3.png và .gitignore. Cập nhật HANDOFF mục 9. Dùng Segoe UI vì máy thiếu Be Vietnam Pro. Không ghi tên giảng viên khi chưa xác nhận cho nhóm 9.
- Đã kiểm tra gói, bố cục, nhập lại, mở bằng PowerPoint, xuất và xem 15 trang. Có 15 Notes kèm nguồn, 6 bảng và 2 biểu đồ PowerPoint dùng dữ liệu trực tiếp, 16 giá trị khớp CSV. Không nhúng workbook Excel. Xuất ảnh thử bằng Node bị treo, đã dừng tiến trình này và dùng PowerPoint để kiểm tra.
- Không sửa ứng dụng, không chạy lại benchmark, không commit/push. Dữ liệu máy ảo từ nhiều phiên bản được tách theo từng phép đo. Khi tập demo, dùng Notes trang 14 và ANDROID_LAB.md. Nếu thay APK, cập nhật ảnh và CSV trước khi xuất lại.

## 16/12/2026 — Mở rộng bài trình chiếu lên 24 trang

- Yêu cầu chi tiết hơn trong khoảng 20–25 trang. Đã nhập bản cũ, giữ nguyên tệp gốc, thêm 9 trang và chỉnh nội dung liên quan trong [bản mới](../bq-presentation/Fluxio-Nhom-9-24-slide.pptx). Nguồn bq-work/bq-slides/deck24.mjs, finish24.mjs và .gitignore. Cập nhật HANDOFF mục 9.
- Đã đọc lại phần Kotlin liên quan, kiểm tra gói PPTX và bố cục đạt, PowerPoint xuất đủ 24 trang và đã xem từng trang. Xác nhận 24 Notes, 8 bảng và 4 biểu đồ khớp 32/32 giá trị từ CSV Study, LIVE, M3 và M6. Mã băm bản 15 trang không đổi.
- Số liệu có sẵn trên AVD 34, tách thử nghiệm cũ khỏi APK giao diện mới. Không chạy lại benchmark, không sửa mã ứng dụng, không commit hay push. Bước tiếp theo là tập demo trang 20–23 theo Notes trang 23 và ANDROID_LAB.md.

## 16/12/2026 — Làm rõ kỹ thuật và thực nghiệm trên bản bảo vệ 25 trang

- Người dùng muốn giữ phong cách, linh hoạt bố cục và chứng minh sáu cách tối ưu Android. Tạo [PowerPoint bảo vệ](../bq-presentation/Fluxio-Nhom-9-Bao-ve-25-slide.pptx), bq-work/bq-slides/deck25.mjs, finish25.mjs. Cập nhật .gitignore của bq-slides và HANDOFF mục 9. Bổ sung trích đoạn Kotlin, biểu đồ M1, đối chứng có điều kiện, ba kịch bản demo, tổng hợp và lời phản biện trong Notes.
- PowerPoint mở và xuất đủ 25 trang. Đã xem bố cục, kiểm tra số trang và nguồn ở 25 Notes, 8 bảng, 5 biểu đồ với 40 giá trị khớp CSV Study, LIVE, M3, M6. Gói và bố cục qua kiểm tra. Mã băm hai bản cũ không đổi.
- Không chạy lại benchmark, không sửa mã ứng dụng, không commit hay push. Kết quả máy ảo tách riêng theo đợt. Trước khi bảo vệ, tập chạy theo Notes trang 20–23 và ANDROID_LAB.md, dùng trang 24 để trả lời về phạm vi kết luận.

## 16/12/2026 — Bổ sung khảo sát, thực nghiệm và lời thuyết trình Fluxio

- Mở rộng lên [30 slide](../bq-presentation/Fluxio-Nhom-9-Nghien-cuu-30-slide.pptx) và tạo [Word 18 trang](../bq-presentation/Fluxio-Nhom-9-Loi-thuyet-trinh.docx). Thêm bối cảnh, khảo sát kỹ thuật, ba câu hỏi nghiên cứu, cách tính trung vị, kết quả trái chiều, ba bài demo và bảy câu phản biện. Giữ lại bản 25 slide. Đã cập nhật HANDOFF mục 9, bq-slides/.gitignore, deck30.mjs, finish30.mjs, speech30.txt và speech30.py.
- Đã xuất xem 30 slide PowerPoint, đối chiếu 40 giá trị trong 5 biểu đồ với CSV và thử sửa 11 bảng trên bản sao. Lần cuối chỉ đổi ảnh trang 3 sang Normal và nguồn trong Notes. Đã kiểm tra 30 Notes. Dùng Word xuất kiểm tra vì thiếu LibreOffice, xác nhận đúng 18 trang, 30 tiêu đề slide theo thứ tự, 2 bảng và 4 liên kết Android Developers.
- Chưa chạy lại Android hay đo trên điện thoại. Không thay mã ứng dụng, không commit hoặc push. Giữ riêng dữ liệu MinIO, HTTP, phát lại Compose và phòng thử. Tập demo theo ANDROID_LAB.md, trang 17–18 Word và slide 24–28. Nếu bổ sung số đo, ưu tiên so 1/2/4 tác vụ không lỗi trên cùng thiết bị.

## 16/12/2026 — Định hướng đề tài và mục tiêu tải tệp lớn

- Đối chiếu E36–F36 workbook L03 với MainActivity, UploadExecution, FluxioClient.uploadMultipart, AndroidUploadSource.prepare, AndroidUploadPolicy và JdbcUploadRepository.MAX_FILE_BYTES. Đề xuất tên mở rộng, tách giới hạn 5 GiB với kết quả hiệu năng đã đo. Đã kiểm tra lại averages.csv cũ, mỗi cấu hình chỉ có hai lượt 500 MiB.
- Chỉ cập nhật HANDOFF và SESSION_LOG. Chưa sửa ứng dụng, slide, Word hay đăng ký. Chưa chạy benchmark mới. Bước tiếp theo là kiểm tra thời gian, heap, PSS, lượng gửi lại và SHA-256 theo kích thước tệp trên cùng thiết bị.

## 16/12/2026 — Bàn giao Fluxio, biểu đồ kết hợp và đo tệp 1 GiB

- Người dùng chốt đề tài tệp lớn, yêu cầu kiểm tra Normal và Optimized và kết hợp hai biểu đồ. Sửa MainActivity, ExperimentScreen, ExperimentScreenTest, thêm RateTest. Cột theo khoảng lấy mẫu thực tế, đường trung bình có trọng số 3 giây trong cửa sổ 15 giây, FrameMetrics API 31+. Cập nhật bq_device_fixture.py, test_lab_fixture.py, Run-AndroidLab.ps1, ANDROID_LAB.md và HANDOFF mục 9.
- Build Gradle offline thành công sau khi tắt biên dịch tăng dần. APK ký v2, 46/46 unit test mỗi bản. Cài và thử 12 kịch bản trên Android 14 API 34, gồm 3 lượt 503, 1 bài dừng và tiếp tục kèm kiểm tra nền, 8 lượt sạch với 10, 100, 500, 1024 MiB. Máy chủ kiểm SHA-256 từng phần. Hai test bổ sung của máy chủ đạt. Normal và FULL 500 MiB mất 409,293 và 209,564 giây. 1 GiB mất 580,141 và 323,103 giây. Mỗi cỡ chỉ có một cặp. Chụp PSS một lần khi truyền ở hai cỡ lớn, không xem là đỉnh. Chưa xác nhận giảm RAM, số khung trễ còn cao. Máy ảo lần đầu báo System UI chậm, sau đó đã chạy đủ. Máy chủ thử đã dừng và AVD tạm đã dọn.
- Gói bq-final và bq-Fluxio-Nhom-9-Final.zip gồm 76 tệp có kiểm toàn vẹn. PowerPoint đã mở kiểm tra 30 slide, 11 bảng sửa được, 5 biểu đồ giữ giá trị, Word 18 trang gồm 30 lời thoại, 8 câu phản biện. Đã thử logic HTML với CSV lặp và đầu vào lỗi bằng Node. Bộ dựng ở bq-work/bq-slides, xem HANDOFF. Không commit, push hay thay đổi đăng ký Excel. Nếu bổ sung kết quả cần đo lặp trên điện thoại thật, thử lại luồng ứng dụng với MinIO.

## 16/12/2026 — Dọn các phiên bản thừa sau bàn giao

- Yêu cầu giữ bộ cuối. Đã xóa 294 tệp (58,32 MiB) gồm PPTX/Word cũ, bq-results/bq-Fluxio-Android-20261216.zip, các bản nháp, công cụ dựng phiên bản cũ, ảnh xem trước và log tạm. Bỏ ba thư mục trống bq-presentation, bq-work/bq-final và bq-work/bq-slides/bq-word-preview. Không xóa tệp Git theo dõi.
- Trong bq-work/bq-slides cập nhật .gitignore, deck-final.mjs, finish-final.mjs, bundle_final.py, package_final.py. Đưa mẫu còn dùng vào bq-template.pptx, chuyển 8 ảnh và tệp PSS vào bq-results/bq-lab-07101818 và bq-lab-cb1f07de. Cập nhật HANDOFF mục 9.
- Kiểm tra trước và sau dọn, ZIP bq-Fluxio-Nhom-9-Final.zip giữ nguyên SHA-256, khớp bq-final 76/76 tệp, danh sách SHA-256 đạt 75/75. Kiểm tra cú pháp JS/Python, mã băm mẫu và 5 biểu đồ, đối chiếu 8 tệp với bản bàn giao đều đạt. Chưa dựng lại cả bộ, không chạy lại APK hay benchmark trong đợt dọn. Khi cần chỉnh, xem thứ tự công cụ và dữ liệu ở HANDOFF mục 9.

## 16/12/2026 — Chuẩn bị đẩy bản cuối lên bq-dev

- Người dùng yêu cầu đẩy riêng nhánh bq-dev, không merge main. Trước khi đẩy, GitHub có main tại 634e637 và chưa có bq-dev. Loại các thay đổi có trước tại mục 5 HANDOFF khỏi phạm vi.
- Thêm .gitattributes để bảo toàn nội dung bq-final và bq-results, .gitignore cho tệp khóa Office. Bỏ dòng trống cuối hai tệp deck-final.mjs, finish-final.mjs. Không thay đổi ứng dụng hoặc dựng lại APK. Kiểm tra nội dung Git với ZIP trước khi đẩy, sau đó đối chiếu mã commit hai nhánh từ xa.

### Kết quả đẩy Git

- Commit 951015e (241 tệp) đã lên origin/bq-dev. GitHub xác nhận bq-dev tại 951015e và main vẫn ở 634e637. Nhánh cục bộ theo dõi origin/bq-dev. Không merge, không tạo pull request.
- Đã kiểm tra 76 tệp bàn giao và ZIP khớp từng byte với chỉ mục Git, 75 mục SHA-256 hợp lệ. Không đưa tệp khóa Word đang mở lên Git. Đợt này chỉ kiểm tra đóng gói và Git, không chạy lại benchmark. Commit tiếp theo chỉ đồng bộ HANDOFF và SESSION_LOG. Khi tiếp tục, giữ riêng thay đổi đã có tại mục 5.

## 18/12/2026 — Rà soát để tiếp tục nghiên cứu

- Đọc lại bàn giao, báo cáo các giai đoạn và bq-final/KET-QUA.md. Git bq-dev tại f1d9c3f khớp tham chiếu origin/bq-dev cục bộ. Chỉ sửa bq-work/HANDOFF.md và SESSION_LOG.md.
- ZIP khớp 76 tệp trong bq-final, 75/75 mã SHA-256 hợp lệ. Tám CSV tải mới xác nhận đủ dữ liệu, không retry hoặc dùng lại phần cũ. Mức giảm thời gian tính lại đúng 44,3–48,8%. Chưa chạy lại test hay benchmark. Mỗi cỡ một cặp AVD HTTP. Tiếp theo xem TransferViewModel.startSample và Run-AndroidLab.ps1 để đo lặp trên máy thật, kiểm tra riêng MinIO với bản cuối.

## 18/12/2026 — Mốc 7, ART Baseline Profile và Macrobenchmark

- Yêu cầu tối ưu khởi động và vào phòng thử, giữ nguyên thuật toán, chưa sửa báo cáo hay slide. Nhánh bq-dev. Thay settings.gradle.kts, app/build.gradle.kts, MainActivity.kt, ExperimentScreen.kt, thêm macrobenchmark và app/src/optimizedBenchmark/art/baseline-prof.txt. Nhãn UI ghi Mốc 1 đến Mốc 7. Kế hoạch và lệnh ở PLAN_ART.md, Run-AndroidArt.ps1, check_art.py, compare_art.py và HANDOFF.md.
- FluxioProfile.collect ổn định ở vòng 10, bỏ 3 quy tắc callback cũ còn 327. Đã xác minh profile nhị phân với DEX. Gradle build và 46/46 unit test mỗi bản đạt. FluxioBenchmark.measure dùng None và Partial(Require) không warmup. Đo TTID lạnh và trace từ enterLab đến commit khung có nút Chạy thử. Không tải tệp. Baseline Profile gồm cả quy tắc thư viện.
- AVD API 34. Hai khối bq-results/bq-art-1a766fc7 và bq-art-88e5ded5, mỗi phép 3 lượt mỗi khối trên cùng APK 0a7678e8. Trung vị ms None → Profile, mở lạnh 2474,07 → 2511,67 và 1588,84 → 1700,51. Vào màn hình 329,75 → 169,46 và 248,07 → 179,22. Bỏ bq-art-313b6e4c do thiếu dấu kết thúc trace, chuyển callback từ vẽ sang bố trí. Bỏ bq-art-ef8f4e7f và lượt labNone.failed-1 do Perfetto, chạy lại nguyên phép. JSON và log được giữ, không lưu trace của các khối cuối. Đã dọn AVD tạm.
- Chưa có điện thoại kết nối. Cần đo lại hai thứ tự trên cùng máy thật trước khi kết luận. Chưa đo lần cài mới qua Play hay upload, chưa cập nhật bq-final, chưa commit/push.

## 18/12/2026 — Kiểm tra lần cuối trước khi chốt demo

- Phát hiện bq-final vẫn là hai bản 16/12. Dựng lại hai APK cùng nhánh bq-dev, đóng bq-demo-7 và bq-demo-7.zip (8/8 tệp khớp), chỉnh đường dẫn riêng trong bản sao bq-tools/Run-AndroidArt.ps1. Cập nhật HANDOFF và SESSION_LOG. Không đổi mã app hoặc bộ cũ, 75 mã băm cũ đạt.
- Gradle offline build đạt, unit test dùng lại XML 46/46 mỗi bản. Chữ ký v2, gói riêng. Normal b75fc937, Optimized 0a7678e8 cùng APK ART trước. bq-results/bq-lab-7c1a090c đạt 4/4 trên AVD 34, đủ 36 phần, thử lỗi 503, phục hồi 8 + 28 MiB. Bản đóng gói đo 4/4 phép ART một lượt trong bq-demo-7/bq-results/bq-art-c97b527e. Chỉ kiểm tra vận hành. AVD đã tắt, lệnh dọn bq-tmp/bq-fluxio.avd bị chặn. Chưa đo trên điện thoại, chưa chạy lại MinIO hoặc tách từng preset. Tiếp theo dùng Run-AndroidArt.ps1 và compare_art.py trên máy thật. Chưa commit/push.

## 18/12/2026 — Viết lại PowerPoint cho bảy mốc

- Theo yêu cầu giải thích bài toán, kỹ thuật, hàm nổi bật, kết quả và khả năng áp dụng, xuất bq-presentation/Fluxio-Nhom-9-7-moc.pptx và cập nhật HANDOFF. Giữ nguyên bq-final, Word, mã ứng dụng và số đo.
- Đã mở và xuất ảnh PowerPoint, kiểm tra 30 trang, 13 bảng và 5 biểu đồ gốc, 30 ghi chú có nguồn. Đọc JSON ART hai khối và CSV bq-lab-7c1a090c. Phân biệt các đợt đo, chưa có thử nghiệm trên điện thoại. Không chạy benchmark mới. Lần tới nếu cần lời thoại Word phải theo thứ tự slide mới. Chưa commit/push.

## 18/12/2026 — Đẩy bộ 7 mốc lên bq-dev

- Theo yêu cầu push, đã đẩy 3e1b8d2 gồm 82 tệp trên origin/bq-dev. GitHub xác nhận main vẫn ở 634e637. Không merge, giữ ngoài commit các thay đổi tài liệu có trước trong thư mục gốc, docs/presentation và thamkhao.
- Kiểm tra ZIP 8/8 khớp nội dung Git, PPTX nguyên vẹn, check_art.py và compare_art.py đạt. Chưa chạy lại benchmark. Commit ghi chú chỉ cập nhật HANDOFF.md và SESSION_LOG.md. Khi tiếp tục, dùng bq-presentation và bq-demo-7, xem PLAN_ART.md để đo điện thoại thật.

## 18/12/2026 — Rút gọn nội dung và đồng bộ lời thuyết trình

- Viết lại theo tình huống tệp 36 MiB, giải thích ngắn dưới mỗi đoạn. Tạo bq-presentation/Fluxio-7-moc-thuyet-trinh.pptx và Fluxio-Loi-thuyet-trinh-7-moc.docx. Cập nhật HANDOFF và SESSION_LOG, không thay bản 30 slide.
- Kiểm tra PowerPoint 20 slide, Word 10 trang bằng Microsoft Office, xem ảnh và đối chiếu lời nói. Dùng lại số đo trước, không chạy ứng dụng hoặc benchmark mới. Chưa commit/push. Nếu chỉnh tiếp cần đồng bộ ghi chú PowerPoint với Word.

## 18/12/2026 — Bố cục đầy đủ 30 slide và lời thuyết trình

- Yêu cầu 25–30 slide có bối cảnh, mục tiêu, phân tích, lý thuyết, triển khai và kết quả. Thêm bq-presentation/Fluxio-30-slide.pptx và Fluxio-Loi-thuyet-trinh-30-slide.docx, cập nhật HANDOFF. Word 15 trang, mỗi trang hai hình và phần giải thích sau lời nói.
- Kiểm tra PowerPoint và Word bằng Office, đối chiếu nội dung và ghi chú. Dùng lại bằng chứng cũ, chưa đo thêm hay kiểm chứng trên máy thật. Nếu chỉnh tiếp giữ đồng bộ hai bản này. Không đổi code, chưa commit/push.

## 19/12/2026 — Kiểm tra giới hạn demo
- Đối chiếu sampleSizes, PART_MIB và số đo cũ. Mẫu tối đa 1 GiB. Chỉ cập nhật HANDOFF và SESSION_LOG, chưa sửa code hoặc chạy benchmark. Nếu cần vượt 1 GiB phải mở rộng cả ứng dụng và máy chủ thử.

## 19/12/2026 — Phân biệt mẫu cố định và tệp người dùng
- Kiểm tra MainActivity.kt, FluxioClient.kt, bq_device_fixture.py, TransferConfiguration.java và UploadApplicationService.java. Chỉ sửa HANDOFF và SESSION_LOG. Chưa chạy dịch vụ, tải tệp hay thay mã. Nếu mở rộng phòng thử cho tệp thật, cần thay cả đầu vào và cách xác minh dữ liệu.

## 19/12/2026 — Tệp của người dùng trong Thực nghiệm Android
- Yêu cầu sửa, kiểm thử và cập nhật slide. Thêm LabFile.kt và LabFileTest.kt, sửa MainActivity.selectLabFile, ui/screens/ExperimentScreen.kt, UploadExecution và FluxioClient.uploadMultipart. Mẫu cũ giữ nguyên, tệp ngoài tự động hoặc chọn MiB. Máy chủ thử bq-work/bq_device_fixture.py và test_lab_fixture.py hỗ trợ phần lẻ và trên 99 phần. Không đổi backend thật.
- Build hai bản, 48/48 test mỗi bản, Python 2/2, check_art đạt. AVD bq-fluxio chọn ZIP 104857841 byte trong Downloads. Máy chủ đối chiếu SHA-256 từng phần với tệp Windows. Normal REFERENCE tự động 4/4. Optimized TWO_WORKERS bật 503, tự động 4/4 và thủ công 101/101, cuối 241 byte. Ảnh và log bq-results/bq-device-file-19. Mẫu 10 MiB đạt trên Normal và Optimized FULL tại bq-lab-78484204 và bq-lab-00833c5c, lượt Optimized đầu lỗi takeScreenshot trước upload. Đã dừng AVD và máy chủ.
- Cập nhật bq-demo-7/ và ZIP (9 tệp đã đối chiếu), HUONG-DAN.md, HANDOFF. Slide 19, 22 và lời nói trong bq-presentation/*30-slide-v2* vì bản cũ đang mở. Đã kiểm tra PowerPoint và Word 15 trang. Không chạy lại Macrobenchmark, chưa thử 5 GiB hay máy thật. Các lượt mới chỉ xác minh chức năng. Bước tiếp theo nếu đo tốc độ cần cùng cấu hình chia và trạng thái 503. Chưa commit/push.

## 19/12/2026 — Dọn các bản bàn giao cũ
- Giữ bq-demo-7/ và ZIP, bq-presentation chỉ còn PowerPoint và Word 30-slide-v2. Đóng 5 tài liệu Office đã lưu, chuyển bản cũ, bq-final, ZIP 16/12, bản nháp và ảnh render tạm vào Thùng rác. Giữ tài liệu nguồn, thay đổi riêng trong docs, mã nguồn, máy ảo và dữ liệu đo.
- Chuyển KET-QUA.md, Ket-qua.html và 66 tệp bằng chứng sang bq-results/bq-2026-12-16. Cập nhật README, ANDROID_LAB, HANDOFF. Kiểm tra ZIP 9 tệp, 30 slide và Word. Không sửa ứng dụng, không chạy benchmark mới. Dùng các liên kết trên README khi bàn giao.

## 19/12/2026 — Đẩy bản bàn giao lên GitHub
- Đã push fdad0ca lên origin/bq-dev theo yêu cầu, xác minh SHA từ GitHub. Commit gồm Android, demo 7 mốc, tài liệu v2, dữ liệu kiểm thử và dọn bản cũ. Giữ riêng các thay đổi Meetio, docs/presentation và thamkhao. Cập nhật HANDOFF và SESSION_LOG.
- Chạy lại 2 kiểm thử Python và xác minh 3 phương thức ART trong APK Optimized, đều đạt. Không chạy lại benchmark. Không thay đổi main.

## 19/12/2026 — Phân công học và nghiên cứu
- Tạo bq-presentation/PHAN-CONG-NGHIEN-CUU.md, cập nhật HANDOFF. Đối chiếu 4 tên trên slide bìa, kiểm tra liên kết và đủ 30 slide không trùng. Phân công đề xuất để tập demo và hỏi chéo, chưa chạy phép đo mới.

## 19/12/2026 — Q&A bảo vệ
- Viết bq-presentation/QA-FLUXIO.md và cập nhật HANDOFF. Đối chiếu 30 câu, 91 liên kết tại 28 đường dẫn trong Git 2a1c53e và 4 liên kết cục bộ. Chạy lại compare_art.py trên hai khối 1a766fc7, 88e5ded5, không chạy benchmark mới. Dùng số câu để thảo luận tiếp. Chưa push.

## 19/12/2026 — Q&A so với main trước bảy mốc
- Bổ sung câu 31–32 vào bq-presentation/QA-FLUXIO.md và cập nhật HANDOFF. Sau fetch, origin/main 634e637 là tổ tiên chung của bq-dev 2a1c53e. Đối chiếu luồng tải Android, backend và kiểm tra các liên kết bằng Git. Chỉ so mã, chưa đo trực tiếp hai nhánh. Chưa push.

## 19/12/2026 — Phân tích chi tiết bảy mốc
- Bổ sung câu 33 vào bq-presentation/QA-FLUXIO.md, cập nhật HANDOFF. Đối chiếu luồng chạy, giới hạn phép đo và các liên kết với mã 2a1c53e. Phân biệt thử số tác vụ với so sánh hai bộ lập lịch, ngắt HTTP với hủy phiên. Không chạy benchmark mới, chưa push.

## 19/12/2026 — Tìm báo cáo cũ
- Xác nhận 4 tệp docs/report còn trên máy, git diff với 634e637 không có khác biệt. Chỉ cập nhật HANDOFF và SESSION_LOG. Chưa rà nội dung hay chạy test. Khi cần đối chiếu, xem bản số liệu 03/12.

## 19/12/2026 — Trích mục lục
- Tạo bq-work/MUC-LUC-BAO-CAO-CU.md, cập nhật HANDOFF và nhật ký. Đọc Heading 1–3 từ DOCX, kiểm tra 75/75/79 tiêu đề ở bản gốc, 03/12 và minh họa. Khi so chương 3 tách mẫu mô phỏng khỏi phép đo. Chưa kiểm chứng lại số liệu hay chạy test.

## 19/12/2026 — Rà soát Mốc 7
- Tạo bq-work/RA-SOAT-MOC-7.md, cập nhật HANDOFF và nhật ký. Đối chiếu mã, log lỗi, slide 19–21, Word, phân công, Q&A và APK. check_art.py đạt trên Optimized 3e1b8d2 và demo hiện tại. compare_art.py khớp 24 mẫu, kiểm tra riêng 4 lượt cũ trong demo. Kiểm tự động bảng và liên kết đạt. Không build, chạy Gradle hay benchmark mới. Tiếp theo đo đúng APK mới trên điện thoại theo PLAN_ART.md.

## 19/12/2026 — Báo cáo Nhóm 9 theo hai bài mẫu
- Đọc báo cáo Nhóm 7 và Nhóm 6 ở Downloads cùng bản 03/12. Soạn bq-result/Fluxio-Nhom-9-Bao-cao.docx, PDF và DOI-CHIEU-BAO-CAO-03-12.md. Cập nhật HANDOFF. Bộ dựng tạm bq-tmp/bq-report/build.py, text.txt, export.ps1 và qa.py. Đối chiếu AndroidUploadPolicy.select, runPartQueue, UploadMeter, UploadExecution.start và FluxioBenchmark.measure.
- Microsoft Word xuất 38 trang. Xem ảnh dàn trang, kiểm vị trí tiêu đề và chú thích, tính lại trung vị M1–4 và 8 CSV tải mới. Không chạy benchmark mới. Giảng viên lấy theo hai mẫu, cần xác nhận trước nộp. Kiểm lại số trang mục lục nếu thay bố cục. Không commit hay push.

## 19/12/2026 — Định dạng báo cáo
- Sửa bộ dựng tạm build.py, Word và PDF trong bq-result, HANDOFF và nhật ký. Bỏ đầu chân trang kể cả số trang. Kiểm XML xác nhận chữ đen, 21 bảng viền đen không nền, nội dung giữ nguyên. Kiểm 38 trang PDF và vị trí tiêu đề. Giữ ảnh chụp và logo gốc. Không chạy thử ứng dụng. Nếu dàn lại cần kiểm mục lục.

## 19/12/2026 — Đẩy báo cáo lên Git
- Theo yêu cầu, đẩy 8 tệp tại c0f289d lên origin/bq-dev. git diff --cached --check đạt và git ls-remote xác nhận. Cập nhật HANDOFF và nhật ký. Giữ thay đổi riêng ở docs/presentation, thamkhao và Meetio ngoài commit. Không chạy test ứng dụng vì chỉ đổi tài liệu. Xem bq-result khi cần sửa tiếp.
