# Bàn giao hiện trạng Fluxio

19/12 — Đã đẩy báo cáo 38 trang, đối chiếu và Q&A lên origin/bq-dev tại c0f289d, xác minh bằng git ls-remote. Xem bq-result/ và bq-presentation/QA-FLUXIO.md.

19/12 — Đã cập nhật Word và PDF trong bq-result. Bỏ đầu trang, chân trang và số trang, chữ đen, 21 bảng không tô nền, giữ 38 trang. Bộ dựng tạm bq-tmp/bq-report/build.py có kiểm tra nội dung trước khi ghi.

19/12 — [Báo cáo Word](../bq-result/Fluxio-Nhom-9-Bao-cao.docx) · [PDF 38 trang](../bq-result/Fluxio-Nhom-9-Bao-cao.pdf) · [Đối chiếu 03/12](../bq-result/DOI-CHIEU-BAO-CAO-03-12.md). Word xuất đủ 38 trang. Xác nhận tên giảng viên theo mẫu L03 trước khi nộp. Nếu sửa dàn trang kiểm lại số trang mục lục. Chưa đo mới.

19/12 — Đã đối chiếu bài Nhóm 6, Nhóm 7 và báo cáo 03/12 để viết báo cáo năm chương. Giữ cơ sở đọc luồng và multipart, thay mô tả Normal và phương pháp đo. Đích bq-result, bộ dựng tạm bq-tmp/bq-report.

19/12 — [Rà soát Mốc 7](RA-SOAT-MOC-7.md). 24 mẫu chính và 4 lượt kiểm tra đi kèm demo thuộc APK 0a7678e837. APK hiện tại 2de1f79e0b qua check_art.py, chưa đo lại. Xem FluxioBenchmark.measure và bq-demo-7/bq-tools/Run-AndroidArt.ps1 để đo trên điện thoại.

19/12 — [Mục lục ba báo cáo cũ](MUC-LUC-BAO-CAO-CU.md). Khi đối chiếu dữ liệu xem 3.2.2, B.1 và phụ lục E riêng của bản minh họa.

19/12 — Báo cáo Fluxio cũ còn tại [docs/report](../docs/report/), 3 Word và 1 PDF khớp main 634e637. Tra bản *so_lieu_20261203* khi cần số liệu cũ.

Cập nhật: 19/12/2026, múi giờ Asia/Saigon. Nhánh đã xác minh: `bq-dev`.

Đã đẩy bản demo, mã nguồn, kết quả và tài liệu lên origin/bq-dev tại fdad0ca ngày 19/12. Đã xác minh qua git ls-remote. Các thay đổi riêng có trước trong docs/presentation, thamkhao và tệp Meetio vẫn ở máy.

[Phân công học và nghiên cứu cho 4 thành viên](../bq-presentation/PHAN-CONG-NGHIEN-CUU.md) theo slide bìa. Đây là đề xuất chuẩn bị bảo vệ.

[Q&A 33 câu](../bq-presentation/QA-FLUXIO.md) gồm 12 câu theo phân công, 18 câu phản biện và câu 31–32 so bản main 634e637 trước tối ưu với bq-dev 2a1c53e. Câu 33 đi theo lượt tải 36 MiB, giải thích bảy mốc và cách kiểm chứng trên máy.

## 19/12 — Bản giữ lại sau khi dọn

[Demo](../bq-demo-7.zip) · [Hướng dẫn](../bq-demo-7/HUONG-DAN.md) · [PowerPoint](../bq-presentation/Fluxio-30-slide-v2.pptx) · [Word](../bq-presentation/Fluxio-Loi-thuyet-trinh-30-slide-v2.docx). Các bản bàn giao cũ đã dọn. Dữ liệu 16/12 chuyển sang bq-results/bq-2026-12-16. Các ghi chú ngày trước chỉ để tra cứu lịch sử.

## 19/12 — Tệp trên máy trong phòng thử

Đã thêm LabFile.kt, selectLabFile, ExperimentControls, UploadExecution, FluxioClient.uploadMultipart và bq_device_fixture.py cho tệp có kích thước xác định đến 5 GiB. Tệp mẫu giữ nguyên. Gradle đạt 48/48 mỗi bản, Python 2/2, check_art xác nhận 3 phương thức. AVD Normal đạt mẫu 10 MiB và ZIP ngoài 104857841 byte (4/4 SHA-256). Optimized FULL đạt mẫu 10 MiB khi chạy lại sau lỗi chụp màn hình. Optimized TWO_WORKERS vượt 503, ZIP tự động 4/4 và thủ công 1 MiB 101/101, cuối 241 byte. Xem bq-results/bq-device-file-19/verification.log. Chưa đo lại hiệu năng hay chạy 5 GiB. Bàn giao bq-demo-7.zip, slide và Word *30-slide-v2* ở bq-presentation. Muốn đo tiếp dùng cùng tệp, cùng kích thước phần và cùng trạng thái 503. ETag là SHA-256 chỉ theo quy ước máy chủ thử, không áp dụng cho MinIO.

## 1. Đọc nhanh trước khi làm

Đang triển khai Android trên bq-dev. Xem mục 9 để kiểm tra trạng thái mới nhất. Mục 4 là mốc tham chiếu trước khi sửa mã.

Người dùng yêu cầu duy trì report/note sau khi làm và hoàn thành để phiên sau không phải đọc lại toàn dự án. Đọc file này và mục mới nhất của [SESSION_LOG.md](SESSION_LOG.md), kiểm tra Git rồi đi vào công việc cụ thể.

## 2. Quyết định của người dùng

- Đề tài: tối ưu hiệu năng truyền tải tệp trong ứng dụng Android Fluxio.
- Android là trung tâm: RAM, CPU, I/O, coroutine, main thread/Compose, Room và vòng đời tác vụ. Không chuyển thành tối ưu server.
- Hai bản duy nhất: **Normal** và **Optimized**. Có thể dùng policy/preset nội bộ trong Optimized để đo riêng phương pháp, không tạo bản ứng dụng thứ ba.
- Normal xây theo cách phổ thông, ít chú trọng tối ưu. Có thể chuyển phần tối ưu sẵn có sang Optimized. Phải công bố đây là baseline nghiên cứu, giữ tính đúng và không tạo chậm giả.
- Sáu nội dung: M1 bộ nhớ–I/O; M2 lập lịch; M3 Compose/progress; M4 checkpoint; M5 kết nối/retry; M6 vòng đời/hủy.
- Cần bài toán, phân tích nguyên nhân, phương án, kỹ thuật triển khai, đo riêng và demo trước/sau cho mỗi phần.
- Thời gian thực tế: **hai ngày làm việc**, một người + AI. Chưa biết ngày bắt đầu/hạn nộp cụ thể. Ưu tiên sáu cơ chế vừa sức, tái sử dụng code; chưa cam kết adaptive concurrency, thay part size giữa phiên hay viết lại toàn bộ execution model.
- Người dùng yêu cầu tạo/chuyển sang `bq-dev`; đã hoàn thành.
- Thư mục công việc mới dùng tiền tố `bq-`. Toàn bộ plan/note của phiên đã chuyển vào `bq-work/`; `AGENTS.md` đã cập nhật đường dẫn. Dùng `bq-reports`, `bq-results`, `bq-tmp` khi thực sự cần. Không đổi cấu trúc source/Gradle hiện có.

## 3. Tài liệu và bằng chứng cần biết

- [Kế hoạch A–Z](FLUXIO_ANDROID_RESEARCH_PLAN_A_Z.md): đã tạo, 26 mục, 26 mốc; đã rút lịch thành hai ngày, một người cùng AI. Nội dung kiến trúc/phương pháp còn dùng được, đọc theo phần cần thiết.
- `openspec/changes/optimize-transfer-performance/` đã đánh dấu phần B0–B4 là thí nghiệm cũ. Đọc ANDROID_DEMO.md cho hai flavor multipart hiện tại.
- `README.md`: kiến trúc/backend và cách chạy local; có chi tiết endpoint. Không sao chép credential sang note.
- `docs/testing/results/2026-11-29-multipart-recovery.md`: bằng chứng cũ resume sau mở lại/đăng nhập; chưa có worker độc lập chạy xuyên vòng đời trên luồng UI.
- `benchmark-logs/20261203-sizes-repeat2/averages.csv`: kết quả cũ hai lượt mỗi cấu hình; multipart không luôn nhanh hơn. Không dùng làm kết quả mới.
- Báo cáo/slide nhóm 7 và file đăng ký từng được đọc. Người dùng đã tổ chức tài liệu vào `thamkhao/`; xác minh tên hiện tại khi cần. Không cần trích xuất lại nếu chưa có câu hỏi mới.

## 4. Bản đồ mã đã đọc

Đường dẫn dưới đây tính từ repo; chỉ tái kiểm tra tệp thuộc phạm vi thay đổi.

| Tệp | Kết luận từ đọc mã, chưa phải kiểm chứng runtime mới |
|---|---|
| `Fluxio-Android/app/src/main/java/com/example/fluxio/MainActivity.kt` | ViewModel gọi `FluxioClient.uploadSingle/uploadMultipart` qua IO, tác vụ thuộc viewModelScope; nút Hủy gọi coroutine cancel |
| `Fluxio-Android/app/src/main/java/com/example/fluxio/FluxioClient.kt` | Luồng UI chính; single PUT streaming 64 KiB; multipart 4 tác vụ, batch 32, descriptor riêng và seek; recovery SharedPreferences; một số retry chờ 5 giây |
| `.../transfer/upload/MultipartUploadEngine.kt` | Engine riêng có reconcile/semaphore/retry; chưa thấy nối vào UI lúc khảo sát |
| `.../transfer/upload/StreamingPartUploader.kt` | Buffer 64 KiB, range source, blocking `execute()`; cần cancellation tới HTTP |
| `.../transfer/upload/StreamingPutBody.kt` | Streaming, không đọc toàn tệp vào RAM |
| `.../transfer/upload/MultipartResumePlanner.kt` | Server parts làm cơ sở xác định missing; kiểm tra size/ETag |
| `.../transfer/upload/ChunkPlanner.kt` | Part offset/size cố định theo phiên |
| `.../transfer/upload/UploadRetryPolicy.kt` và `OutageRetry.kt` | Có policy khác nhau giữa engine và client; cần thống nhất, typed errors thay parse message |
| `.../transfer/work/TransferWork.kt` | Có WorkManager primitives, executor qua biến tĩnh nullable; chưa đủ chứng minh phục hồi độc lập process |
| `.../transfer/persistence/TransferEntities.kt`, `TransferDao.kt`, `RoomTransferStore.kt` | Có schema/store riêng; mapping offset ở RoomTransferStore đang 0, cần xác minh khi tích hợp |
| `.../ui/screens/TransfersScreen.kt` | Thanh tiến độ chưa xác định; progress byte cần triển khai |
| `.../ui/screens/FilesScreen.kt` | Có LazyColumn/key; không nhận thêm LazyColumn là đóng góp mới |
| `.../diagnostics/AppDiagnostics.kt` | CPU process, heap sampler 100 ms, UID TX, thời gian; heap không bằng toàn RAM |
| `.../diagnostics/UploadTrace.kt` | Append file ở phase/part; không dùng cho hot-loop mỗi buffer |
| `fluxio/src/main/java/com/example/fluxio/transfer/application/UploadApplicationService.java` | Backend chọn part size lúc tạo phiên, offset cố định; không đổi size giữa phiên |
| `Fluxio-Android/app/build.gradle.kts`, `gradle/libs.versions.toml` | Chưa thiết lập hai flavor nghiên cứu lúc đọc; cần xác minh trước sửa |

`...` trong bảng là tiền tố `Fluxio-Android/app/src/main/java/com/example/fluxio`.

## 5. Trạng thái Git ban đầu và thay đổi cần bảo toàn

Lần kiểm tra cuối trước ghi note:

```text
branch: bq-dev
 D Meetio_Nhom_4_Bao_cao_Mang_va_Bao_mat_final.docx
 M docs/presentation/Fluxio-toi-uu-upload-Android-minh-hoa-5-mau.pptx
?? docs/presentation/LOI-THUYET-TRINH-FLUXIO-5-MAU-MINH-HOA.pdf
?? docs/research/
?? thamkhao/
```

Các thay đổi DOCX/PPTX/PDF/thamkhao đã có khi kiểm tra, không phải thao tác dọn của assistant; không restore/delete. File AGENTS và hai note được tạo sau snapshot trên; kiểm tra live status trước làm tiếp.

Git từng báo dubious ownership do tài khoản chạy khác chủ repo. Đã dùng override theo từng lệnh `git -c safe.directory=C:/Users/Admin/Desktop/TUPMDD/Fluxio ...`, không sửa config global. Việc tạo branch cần quyền ghi `.git` và đã được chấp thuận/thực hiện thành công. Không mặc định mọi Git write tiếp theo đều có quyền.

## 6. Lịch sử trước giai đoạn triển khai ứng dụng

- Đọc workbook đăng ký đề tài, phân tích nhóm và điều chỉnh nhận định sau phản hồi pass/fail thực tế.
- Đọc mã Android/core backend và số liệu cũ; phát hiện khác biệt engine riêng và đường UI.
- Đọc báo cáo nhóm 7, 15 trang slide và hình; rút cách trình bày cơ chế/code/đối chứng, nêu hạn chế phương pháp đo.
- Tạo kế hoạch A–Z; chưa sửa application code.
- Chuyển ba tài liệu phiên từ `docs/research/` sang `bq-work/` theo quy ước mới; xóa thư mục nguồn vì rỗng. Các đường dẫn `docs/research/` trong lịch sử chỉ vị trí cũ.
- Tạo và chuyển nhánh `bq-dev`.
- Xóa **19 file tạm** do assistant tạo trong `tmp/group7-review`, giải phóng 3.799.242 byte; xóa `tmp` vì rỗng.
- Giữ `.artifact-update-20261204`: dữ liệu từ trước, được Git theo dõi, không phải temp của phiên hiện tại.
- Không commit/push; không chạy dịch vụ hoặc benchmark mới.

## 7. Lịch thực thi

Xem mục 19–20 của kế hoạch A–Z, hai ngày. Mốc A–Z là mục tiêu. Tiến độ đã kiểm chứng ghi ở mục 9.

## 8. Quy tắc cập nhật

Cuối mỗi phần việc, sửa trạng thái ngắn tại đây và append session log. Ghi rõ file thay đổi, test đã chạy/chưa chạy, blockers, số đo thật, bước tiếp theo và nguồn bằng chứng. Giữ lịch sử chi tiết trong log để file handoff không phình dài.

## 9. Trọng tâm hiện tại

**19/12 · Tệp thật** · Phòng thử sinh dữ liệu cố định bằng startSample(), máy chủ thử so expected_digest(). Luồng đăng nhập dùng OpenDocument và model.upload(). UploadApplicationService chọn kích thước phần theo dung lượng với ngưỡng 5–32 MiB. Chưa thử tệp cá nhân.

**19/12/2026** · Phòng thử hai bản có mẫu tới 1 GiB. Xem TransferViewModel.sampleSizes và PART_MIB trong bq-demo-7/bq_device_fixture.py. Số đo 500 MiB và 1 GiB ở bq-final/KET-QUA.md thuộc ngày 16/12. Chưa chạy lại tệp lớn trên bộ 7 mốc.

**Bản trình bày đầy đủ 18/12** · Ưu tiên [PowerPoint 30 slide](../bq-presentation/Fluxio-30-slide.pptx) và [lời thuyết trình 15 trang](../bq-presentation/Fluxio-Loi-thuyet-trinh-30-slide.docx). Trang chiếu 1–6 dẫn nhập và lý thuyết, 7–21 bảy kỹ thuật, 22–26 demo và số liệu, 27–30 áp dụng và kết luận. Bản 20 slide và bản 30 slide đầu giữ để đối chiếu. Nguồn dựng tạm bq-tmp/bq-ppt/full.mjs, defend.mjs và word30.py. Chưa push bản này.

**Bản thuyết trình rút gọn 18/12** · Dùng cùng nhau [PowerPoint 20 slide](../bq-presentation/Fluxio-7-moc-thuyet-trinh.pptx) và [Word 10 trang](../bq-presentation/Fluxio-Loi-thuyet-trinh-7-moc.docx). Hai slide mỗi trang, giải thích thuật ngữ ngay dưới lời nói. Mốc 7 ở slide 15–17. Giữ bản 30 slide cũ để đối chiếu. Bộ dựng tạm bq-tmp/bq-ppt/talk.mjs và word.py. Chưa push hai tệp mới.

**Git 18/12/2026** · Đã xác nhận [3e1b8d2](https://github.com/hoangtuyen04work/Fluxio/commit/3e1b8d290cecbe8a4a0cb362ee79dfe66e2b615d) trên origin/bq-dev, gồm mã ART, kết quả, demo và PowerPoint 7 mốc. Main vẫn ở 634e637. Commit kế tiếp chỉ cập nhật bàn giao và nhật ký. Giữ nguyên các thay đổi tài liệu cũ ngoài phạm vi.

**PowerPoint 18/12** · [Bản 7 mốc, 30 slide](../bq-presentation/Fluxio-Nhom-9-7-moc.pptx) thay cho slide cũ khi trình bày, giữ nguyên bq-final. Mốc 7 ở trang 19–21, thử 36 MiB ngày 18/12 ở 22–23, số liệu cũ ở 24–25, áp dụng cho dự án khác ở 26–27. Có ghi chú thuyết trình và nguồn trên từng trang. Nếu chỉnh tiếp, nhập PPTX này hoặc dùng bq-tmp/bq-ppt/build.mjs và finish.mjs khi còn tệp tạm. Lời thoại Word cũ chưa đồng bộ.

**Kiểm tra trước chốt 18/12** · [Gói demo 7 mốc](../bq-demo-7.zip) tách biệt bq-final ngày 16/12. Normal b75fc937, Optimized 0a7678e8. Hai ứng dụng cho Mốc 1–6. Mốc 7 đo riêng Optimized bằng bq-demo-7/bq-tools/Run-AndroidArt.ps1 và APK kiểm thử. Demo.ps1 -Install chạy phòng thử trên AVD. Build đạt, chữ ký v2, [4 ca 36 MiB](../bq-results/bq-lab-7c1a090c/) và [4 phép ART một lượt](../bq-demo-7/bq-results/bq-art-c97b527e/) đạt. Không trộn lượt kiểm tra với 24 mẫu. Chưa đo máy thật. Không thay bq-final, ZIP cũ hay slide.

**Mốc 7 ngày 18/12/2026** · [Kế hoạch và lệnh ART](PLAN_ART.md). Chỉ optimizedBenchmark có profile riêng. Không đổi truyền tệp hay bộ bàn giao 16/12. FluxioProfile.collect ổn định vòng 10 trên AVD 34. Giữ 327/330 quy tắc sau khi bỏ ba quy tắc của callback cũ. check_art.py kiểm tra ba phương thức trong APK. Unit test 46/46 mỗi bản.

- [Khối đầu](../bq-results/bq-art-1a766fc7/) và [đảo thứ tự](../bq-results/bq-art-88e5ded5/) dùng cùng APK 0a7678e8, 24 mẫu. Trung vị vào phòng thử giảm 48,6% và 27,8%, mở lạnh tăng 1,5% và 7,0%. Chỉ là thử quy trình trên máy ảo. Bỏ hai khối dở 313b6e4c, ef8f4e7f và lượt Perfetto lỗi đã chạy lại. AVD tạm đã dọn. Chưa đo điện thoại.
- Đọc FluxioBenchmark.kt trong Fluxio-Android/macrobenchmark, TransferViewModel.enterLab/onLabButtonPlaced, ExperimentScreen.kt và bq-work/Run-AndroidArt.ps1. Tiếp theo chạy hai khối 10 lượt mỗi phép trên cùng điện thoại Android 14+, dùng compare_art.py kiểm tra. Không lấy thời gian upload. Chưa commit/push.

**18/12/2026** · Rà soát tại f1d9c3f. ZIP khớp 76 tệp, SHA-256 đạt 75/75. Tính lại 8 CSV run1–4 khớp [báo cáo cuối](../bq-results/bq-2026-12-16/KET-QUA.md). Chưa chạy lại APK. Nếu đo tiếp, bắt đầu ở TransferViewModel.startSample và bq-work/Run-AndroidLab.ps1, ưu tiên lặp 1/2/4 tác vụ và kiểm tra khung quá hạn trên máy thật. Các mục giai đoạn 1–5 bên dưới là lịch sử.

**Git ngày 16/12/2026** · Đã đẩy bản bàn giao [951015e](https://github.com/hoangtuyen04work/Fluxio/commit/951015e7e243cd77dcc178c3a880db58803af9c9) lên origin/bq-dev và thiết lập theo dõi nhánh. Đã xác nhận main vẫn ở 634e637, không merge. Phạm vi gồm Android, OpenSpec, AGENTS.md, bq-work, bq-results, bq-final và ZIP. Các thay đổi có trước ở mục 5 vẫn nằm ngoài commit. .gitattributes giữ nguyên byte của bộ bàn giao và số liệu khi clone. .gitignore loại tệp khóa Office trong bq-final. Kiểm tra trạng thái từ xa bằng git ls-remote --heads origin refs/heads/bq-dev refs/heads/main.

**Bản cuối ngày 16/12/2026** · Đã lưu bản cũ tại commit 951015e. [Kết quả](../bq-results/bq-2026-12-16/KET-QUA.md) và [đối chiếu CSV](../bq-results/bq-2026-12-16/Ket-qua.html). Đã mở bằng PowerPoint, Word, kiểm ZIP 76 tệp. Giữ nguyên bảng đăng ký. Bản cuối trình bày “Nghiên cứu và tối ưu hiệu năng truyền tải tệp tin dung lượng lớn trên nền tảng Android”.

- Hai APK benchmark ký v2, unit test 46/46 mỗi bản, 2/2 test máy chủ thử. Cả hai đã cài và chạy trên AVD 34. Suite lỗi 503 và tải tiếp bq-lab-0b71d9de, cặp 100 MiB bq-lab-8efb7d7a, 10 MiB bq-lab-b2768e49, 500 MiB bq-lab-07101818, 1024 MiB bq-lab-cb1f07de. Mỗi cỡ một cặp. 1 GiB từ 580,141 về 323,103 giây, 64/64 xác nhận. Không kết luận giảm RAM hoặc mượt hơn. Chưa đo lại MinIO trên bản cuối, chưa chạy máy thật. Đã dọn AVD tạm.
- Xem TransferViewModel.startSample, ExperimentScreen.RuntimePanel, RateTest, ExperimentScreenTest, bq_device_fixture.py, Run-AndroidLab.ps1. Nếu build lỗi incremental, dùng Gradle offline với "-Pkotlin.incremental=false" --no-build-cache --no-configuration-cache. Bộ dựng tại bq-work/bq-slides gồm package_final.py (đầu vào 5 thư mục trên theo đúng thứ tự), deck-final.mjs, finish-final.mjs (cần đích mới), speech-final.py, report_final.py, bundle_final.py và checkhtml.cjs. Nếu đổi APK cần đo và đóng gói lại. Việc tiếp theo nếu nghiên cứu tiếp là đo lặp 1/2/4 tác vụ trên máy thật và kiểm tra khung quá hạn.

**Dọn sau bàn giao 16/12/2026** · Bản này đã được thay thế ngày 19/12. Xóa 294 tệp cũ hoặc tạm (58,32 MiB), gồm bản PPTX, Word và ZIP cũ. Kiểm lại 76/76 tệp trong ZIP khớp thư mục và 75/75 mục SHA-256 hợp lệ. Không dựng lại APK hay đo mới.

- Giữ [mẫu nội bộ 25 trang](bq-slides/bq-template.pptx) cho deck-final.mjs và finish-final.mjs, Image3.png và speech30.py/txt cho bộ dựng. bundle_final.py kiểm mã băm của 5 biểu đồ. package_final.py đọc ảnh và PSS có tiền tố bq- trong bq-lab-07101818 và bq-lab-cb1f07de. Đã đối chiếu 8 tệp với run3/run4. Không cần khôi phục bq-presentation hoặc bq-work/bq-final. Lịch sử các bản cũ nằm trong SESSION_LOG.md.

16/12/2026, giai đoạn 5. [Phòng thử](ANDROID_LAB.md) · [Kết quả và mã băm](ANDROID_LAB_2026-12-16.md) · [Ảnh và CSV](../bq-results/bq-lab-5e6fa660/index.html). Mã ở MainActivity, UploadExecution/UploadService, ExperimentScreen, TransfersScreen, TransferReport, UploadMeter và AppDiagnostics. Hai APK benchmark dùng FileProvider riêng, mẫu 36 MiB và bq_device_fixture.py. Normal dùng ViewModel. FULL trên UI dùng foreground service với thông báo. Tác vụ sau khi tiến trình chết vẫn cần khôi phục. Không dùng số đo giai đoạn 2–4 cho bản này.

- Run-AndroidLab.ps1, ExperimentScreenTest. Gradle offline, 44/44 unit test và 2/2 Android test mỗi bản, 5/5 Python và 4 kịch bản AVD đều đạt. Android 14, HTTP thử. Một lượt 503 mỗi cấu hình Normal, TWO_WORKERS và FULL. Tạm dừng giữ 7 MiB, gửi 29 MiB, thêm ACK khi Activity dừng. Mở chi tiết và lưu CSV qua Downloads ở lượt FULL riêng. Đã dọn AVD tạm. Không chạy lại MinIO hoặc Perfetto. Chưa commit/push.
- Ưu tiên tiếp theo là đo lại trên hai APK mới, chạy 1/2/4 tác vụ đảo thứ tự không lỗi, kiểm tra xác nhận sau kill với MinIO, hoàn thiện báo cáo và slide. Lịch sử thử chỉ tồn tại trong phiên, cần xuất CSV trước khi thoát. Các mô tả hai bản cùng chạy ViewModel dưới đây là lịch sử.

16/12/2026, giai đoạn 4. [Kịch bản demo 7 phút](ANDROID_DEFENSE.md) · [Báo cáo M1–M4](ANDROID_LIVE_2026-12-16.md) · [Biểu đồ](../bq-results/bq-LIVE-95ce7524.html). DeviceProbeTest.liveUpload chạy 22/22 lượt đạt, 36 phần cùng ActiveTransferCard qua HTTP thử trên 10.0.2.2, kiểm tra SHA-256 từng phần. Loại hai lượt làm nóng, bốn khối đảo thứ tự trong APK Optimized. M1 chuẩn bị nguồn 1.053,5 → 9 ms. M2 một → bốn tác vụ 37,387 → 16,473 s. M3 P95 giảm 3/4 khối nhưng tỷ lệ vượt hạn 85,5% → 86,9%. M4 ghi tạm 144 → 0, CPU thấp hơn 2/4 khối.

- Gradle offline build thành công, hash hai APK ứng dụng giữ nguyên so với giai đoạn 3. Unit test UP-TO-DATE (XML 42 đạt mỗi bản), chạy lại 2/2 Android test mỗi bản đạt. Đọc DeviceProbeTest.withCard, frameStats, liveUpload, bq-work/Run-AndroidDeviceProbes.ps1, bq_device_fixture.py và measure_live.py. test_live.py 4/4 đạt. Đã dọn AVD tạm. Phiên kiểm tra Git trước đó bị 403 khi mô phỏng push. Chưa kiểm tra lại quyền, chưa commit hay push.

16/12/2026, giai đoạn 3. [Báo cáo M3/M5/M6](ANDROID_DEVICE_2026-12-16.md) · [Biểu đồ thiết bị](../bq-results/bq-Android-device.html). APK mới qua 42/42 unit test và 2/2 Android test hồi quy mỗi bản. Thêm PendingUploadCard ở TransfersScreen, TransferViewModel.retryPendingUpload/abandonPendingUpload và FluxioClient.pendingUpload. Cho phép phát lại complete khi nguồn không còn. Hash APK mới khác bản thử MinIO giai đoạn 2.

- DeviceProbeTest trong app/src/androidTest, bq-work/Run-AndroidDeviceProbes.ps1, bq_device_fixture.py. AVD API 34 riêng đã dọn. Đo 4 cặp M3 với thẻ Compose thật phát lại tiến độ, trung vị P95 117,94 → 59,59 ms nhưng FULL còn 78,3% khung vượt hạn. 2 cặp M5 qua 10.0.2.2, mất mạng bằng chế độ máy bay trên AVD, chờ sau khi thấy mạng 3.201,5 → 638 ms. 4 cặp M6 chờ phản hồi, timeout thử 1.500 ms, hủy tới khi coroutine dừng 1.497,94 → 10,30 ms.
- Đã kiểm tra process death với quyền đọc lưu qua ACTION_OPEN_DOCUMENT, PID mới chỉ gửi 2/4 MiB còn thiếu, dọn file staging. Xóa nguồn riêng cho kết quả SourceFailure và bỏ được phiên. Môi trường HTTP thử lỗi tách biệt Spring Boot/MinIO. Chưa vận hành nền độc lập.

16/12/2026, giai đoạn 2. [Kết quả có giới hạn đo](ANDROID_PILOT_2026-12-16.md) · [Biểu đồ](../bq-results/bq-Android-24MiB.html) · [CSV](../bq-results/bq-Study-992a9a60.csv). Hai bản benchmark mới đã qua 42/42 unit test và 2/2 Android test hồi quy mỗi bản. 20 lượt RealStackTest với backend thật (Maven/JDK 21 -DskipTests), PostgreSQL 17 và MinIO trên AVD 34 qua ADB reverse đều khớp SHA-256 sau download. Bốn cặp 24 MiB có thời gian trung vị 10,057 → 2,878 giây nhưng heap đỉnh 5,77 → 7,14 MiB. NO_M1…6 mỗi cấu hình một mẫu. Chưa suy rộng ra máy thật. AVD và container tạm đã dọn, Docker Desktop trở về trạng thái tắt.

Giai đoạn 1. [Hướng dẫn chạy và đo độc lập](ANDROID_DEMO.md). Hai bản trước thay đổi SHA-256 đã qua 40/40 unit test và 2/2 Android test mỗi bản trên máy ảo API 34. [Bằng chứng và giới hạn của bản cũ](ANDROID_SMOKE_2026-12-16.md).

- Luồng thực tế là MainActivity.kt → TransferViewModel.upload → FluxioClient.uploadMultipart → AndroidUploadSource.prepare, runPartQueue, UploadMeter, RoomTransferStore và UploadRecovery. Cả hai gọi multipart. Code single PUT và MultipartUploadEngine cũ không nằm trên đường này.
- Trong transfer/upload/, AndroidUploadPolicy.kt có chính sách, hàng đợi, bộ đếm. AndroidUploadHttp.kt xử lý lỗi, mạng, executeUpload. Cả hai còn dùng viewModelScope. M6 ưu tiên Call.cancel và tiếp tục sau đăng nhập. Chưa có tác vụ nền độc lập.
- Đã tách recovery theo endpoint/tài khoản, lưu lại yêu cầu complete để phát lại. Room theo dõi ACK, offset và SHA-256. Chỉ dùng lại phần khớp server, Room và nguồn. Không coi ETag là SHA-256. Chưa bảo đảm tính bất biến nếu nguồn bị thay đổi trong lúc đang truyền.
- Gradle cần ANDROID_HOME và GRADLE_USER_HOME trỏ tới SDK và cache tài khoản Admin. Trên máy RAM 8 GB chạy build và emulator tuần tự. Bản benchmark có ký nội bộ. APK trong Fluxio-Android/app/build/outputs/apk/{normal,optimized}/benchmark/.
- Khôi phục sau sửa 1 byte đã thành công, gửi 18/24 MiB. Đọc FluxioClient.uploadPart, MultipartResumePlanner.verifiedPlan, AndroidUploadSource.digestOf, RealStackTest.roundTrip và bq-work/Run-AndroidPilot.ps1. AndroidUploadSource cũng dọn file cache dang dở khi chuẩn bị lần tới.
- Tiếp theo dùng ANDROID_DEFENSE.md và ba báo cáo để hoàn thiện slide, báo cáo nộp. Nếu tiếp tục code, ưu tiên so 1/2/4 tác vụ bằng liveUpload, bấm thử PendingUploadCard sau mất quyền đọc, đăng nhập lại sau kill với MinIO và lặp trên điện thoại nếu có. Tách MinIO, HTTP thử và phát lại tiến độ.
