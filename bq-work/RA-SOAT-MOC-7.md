# Mốc 7 · Khởi động và mở phòng thử Android

Rà soát ngày 19/12/2026 tại `2a1c53e`. Đối chiếu mã, APK, JSON, log và tài liệu. Không chạy lại thiết bị, Gradle hay thu profile mới.

**Kết luận dùng trong báo cáo.** Trên máy ảo Android 14, trong hai vòng thử ngày 18/12, khi dùng Baseline Profile, trung vị thời gian từ lúc Fluxio xử lý thao tác vào phòng thử đến lúc gửi khung hình có nút Chạy thử giảm 48,6% và 27,8%. Trung vị thời gian mở lạnh tăng 1,5% và 7,0%. Mỗi điều kiện chỉ có ba lượt mỗi vòng. Chưa xác định nguyên nhân chênh lệch mở lạnh hoặc mức tác động trên điện thoại và APK mới.

## 1. Phạm vi và triển khai

- Mốc 1–6 xử lý truyền tệp. Mốc 7 đo trước khi truyền. Kịch bản đi từ mở ứng dụng đến màn hình đăng nhập, vào Thực nghiệm Android, kiểm tra nút Chạy thử được bật và có vùng hiển thị. Không đăng nhập, chọn tệp hay bấm tải.
- [FluxioProfile.collect và FluxioBenchmark.measure](../Fluxio-Android/macrobenchmark/src/main/java/com/example/fluxio/macrobenchmark/FluxioBenchmark.kt) chạy từ [mô-đun kiểm thử](../Fluxio-Android/macrobenchmark/build.gradle.kts) riêng, API 34+, Macrobenchmark 1.4.1. Không có bản ứng dụng thứ ba.
- [Cấu hình ứng dụng](../Fluxio-Android/app/build.gradle.kts) chỉ thêm [profile riêng](../Fluxio-Android/app/src/optimizedBenchmark/art/baseline-prof.txt) vào optimizedBenchmark. Đếm lại 327 dòng khác nhau thuộc Fluxio, gồm 79 quy tắc lớp và 248 quy tắc phương thức. Theo [nhật ký](SESSION_LOG.md), lần thu ổn định ở vòng 10 và đã bỏ ba quy tắc callback cũ. Chưa tái hiện bước thu.
- Baseline Profile hướng dẫn ART ưu tiên biên dịch trước. Cùng APK Optimized, so `CompilationMode.None()` với `Partial(Require, warmupIterations = 0)`. Profile đóng gói còn có quy tắc thư viện. Phép so sánh không tách được tác động riêng của 327 quy tắc Fluxio hay từng phương thức.
- **Mở lạnh** dùng StartupMode.COLD và StartupTimingMetric, lấy timeToInitialDisplayMs (TTID) đến khung đầu tiên. Không yêu cầu cài mới từng lượt hay chờ toàn bộ giao diện sẵn sàng.
- **Vào phòng thử** khởi động lại tiến trình trong bước chuẩn bị. [LoginScreen](../Fluxio-Android/app/src/main/java/com/example/fluxio/ui/screens/LoginScreen.kt) gọi [TransferViewModel.enterLab](../Fluxio-Android/app/src/main/java/com/example/fluxio/MainActivity.kt) mở trace bất đồng bộ FluxioLabReady. [ExperimentControls](../Fluxio-Android/app/src/main/java/com/example/fluxio/ui/screens/ExperimentScreen.kt) gọi onLabButtonPlaced khi nút được bố trí. Hàm kiểm tra trạng thái bận và đăng ký registerFrameCommitCallback để đóng trace. Lấy FluxioLabReadyFirstMs. Mốc cuối là lúc khung hình được gửi đi, chưa đo thời điểm mắt người nhìn thấy. Thời gian mở ứng dụng, tìm nút và chờ UI Automator ngoài trace được loại khỏi chỉ số.

## 2. Kiểm tra dữ liệu ngày 18/12

[Vòng 1](../bq-results/bq-art-1a766fc7/) và [vòng 2](../bq-results/bq-art-88e5ded5/) dùng máy ảo sdk_gphone64_x86_64 API 34. Vòng 1 chạy labProfile, labNone, coldNone, coldProfile. Vòng 2 đảo thứ tự trong từng cặp, vẫn đo phòng thử trước mở lạnh. Cả tám log chính đều báo OK. Hai chỉ số × hai chế độ × ba lượt × hai vòng = 24 mẫu.

| Phép đo | Vòng | None, ba lượt (ms) | Partial, ba lượt (ms) | Trung vị None → Partial (ms) | Thay đổi |
|---|---|---|---|---|---|
| Vào phòng thử | 1 | 329,75 · 261,20 · 384,72 | 194,86 · 169,46 · 165,97 | 329,75 → 169,46 | −48,6% |
| Vào phòng thử | 2 | 278,21 · 248,07 · 241,34 | 178,22 · 179,22 · 195,88 | 248,07 → 179,22 | −27,8% |
| Mở lạnh | 1 | 2925,09 · 2474,07 · 2452,98 | 2626,98 · 1671,34 · 2511,67 | 2474,07 → 2511,67 | +1,5% |
| Mở lạnh | 2 | 2237,74 · 1558,69 · 1588,84 | 2841,78 · 1650,53 · 1700,51 | 1588,84 → 1700,51 | +7,0% |

[compare_art.py](compare_art.py) tính (trung vị Partial / trung vị None − 1) × 100 từ JSON trước khi làm tròn. Đã chạy lại và đối chiếu định danh APK, APK kiểm thử, bản hệ điều hành, ART và số lượt. Không cộng hai tỷ lệ. Trong từng vòng, cả ba lượt vào phòng thử có profile đều ngắn hơn lượt ngắn nhất của None. Các khoảng thời gian mở lạnh chồng lấn và biến động lớn giữa vòng. Chưa có cơ sở khẳng định profile gây chậm khởi động.

**Loại khỏi bảng** theo log đã kiểm tra

- [313b6e4c](../bq-results/bq-art-313b6e4c/) dùng APK khác, labProfile không đọc được chỉ số trace. [ef8f4e7f](../bq-results/bq-art-ef8f4e7f/) dừng do Perfetto. Cả hai thiếu ca đo.
- Vòng 2 có labNone.failed-1.log do Perfetto. Chỉ lấy ca chạy lại thành công. Không còn trace Perfetto gốc trong hai thư mục chính để xem lại từng khung.
- [c97b527e](../bq-demo-7/bq-results/bq-art-c97b527e/) kiểm tra công cụ một lượt mỗi điều kiện trên APK ngày 18/12. Bốn mẫu này nằm trong gói demo mới nhưng thuộc bản cũ.

## 3. Đối chiếu phiên bản

| Thành phần | SHA-256 rút gọn | Kiểm tra |
|---|---|---|
| Optimized tại Git 3e1b8d2 | 0a7678e837 | Khớp device.json của hai vòng và lượt kiểm tra |
| [Optimized trong demo 19/12](../bq-demo-7/Fluxio-Optimized.apk) | 2de1f79e0b | Khớp APK trong ZIP, đã thay đổi giao diện chọn tệp |
| APK Macrobenchmark | 46b1c1f1ac | Khớp metadata hai vòng và gói demo |

Đã chạy [check_art.py](check_art.py) trên cả hai APK Optimized. Profile nhị phân và metadata có mặt, thông tin DEX khớp, tìm thấy MainActivity.onCreate, TransferViewModel.enterLab và ExperimentScreenKt.ExperimentControls trong danh sách phương thức nóng. Kiểm tra này không xác nhận mọi quy tắc còn khớp hay đo hiệu năng APK mới. Mã bộ đo và tệp 327 quy tắc không đổi giữa hai commit.

## 4. Tài liệu và bước tiếp theo

- [Slide 19–21 và ghi chú](../bq-presentation/Fluxio-30-slide-v2.pptx), [lời thuyết trình](../bq-presentation/Fluxio-Loi-thuyet-trinh-30-slide-v2.docx) và [Q&A 11–12, 33.1](../bq-presentation/QA-FLUXIO.md) nhất quán về chiều thay đổi. Slide 21 và câu 11 khớp các trung vị. Lời nói làm tròn thành 49% và 28%. [Phân công](../bq-presentation/PHAN-CONG-NGHIEN-CUU.md) giao Hoàng Phong phụ trách. Khi trình bày slide 21, bổ sung ngày đo và phiên bản như câu 33.1.
- Không dùng kết quả Mốc 7 để giải thích thời gian tải 36 MiB hoặc 1 GiB. Không suy rộng sang bản release hay hiệu năng sau khi thêm chọn tệp.
- Theo [kế hoạch ART](PLAN_ART.md), đo lại trên cùng điện thoại Android 14+ với APK đã chốt, 10 lượt mỗi điều kiện, hai vòng đảo thứ tự trong từng cặp, tổng 80 mẫu dự kiến. Dùng [script trong demo](../bq-demo-7/bq-tools/Run-AndroidArt.ps1) nếu muốn đo đúng APK đóng gói. Kiểm tra mã băm trong device.json và lưu trace trước khi chạy ca kế tiếp. Nếu thu lại profile cho giao diện mới, build lại và đo cả hai vòng trên cùng bản mới.
