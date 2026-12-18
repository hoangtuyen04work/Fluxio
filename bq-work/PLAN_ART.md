# Mốc 7 – Khởi động và mở Thực nghiệm Android

1. Giữ Mốc 1 đến Mốc 6 cho truyền tệp. Mốc 7 chạy trước truyền, so cùng một APK optimizedBenchmark, không đổi preset, backend, số tác vụ hoặc dữ liệu. Nhãn giao diện viết đầy đủ, giữ khóa kỹ thuật để tương thích.
2. Tạo mô-đun kiểm thử ngoài tiến trình. Trên Android 14 trở lên, dùng BaselineProfileRule thu luồng launcher → đăng nhập (không nhập tài khoản) → Thực nghiệm Android → nút Chạy thử khả dụng. Không bấm tải. Dùng thiết bị thử không có phiên đang chạy. Chỉ đóng gói quy tắc của ứng dụng vào optimizedBenchmark vì phòng thử chỉ tồn tại ở benchmark. Kiểm tra quy tắc, assets/dexopt và SHA-256 APK.
3. Đo Macrobenchmark riêng từng chỉ số. StartupTimingMetric đo TTID mở lạnh. TraceSectionMetric đo từ xử lý click tới khung hình chứa nút khả dụng được gửi để hiển thị. Loại thời gian dò nút, mở app và chờ UI Automator khỏi chỉ số thứ hai. Mỗi lượt mở lại tiến trình. Không coi mở lạnh là cài mới từng lượt.
4. Cùng thiết bị, cùng APK. None so với Partial(Require, 0 warmup), gồm cả profile thư viện đóng gói. Mặc định 10 lượt mỗi phép trên điện thoại, đảo thứ tự ở khối tiếp theo. Máy ảo chỉ chạy thử quy trình. Giữ mẫu gốc, so trung vị, kiểm tra thiếu mẫu và biến động. Không kết luận trước về tốc độ.
5. Kiểm tra build, unit test, xác minh profile, cả hai chế độ và hai chỉ số. Lưu dữ liệu riêng, cập nhật handoff và nhật ký. Không sửa bộ bàn giao, báo cáo, slide hay thuật toán.

## Lệnh thực nghiệm

Chạy PowerShell 7 tại root, đặt ANDROID_HOME, đưa adb vào PATH. Dùng máy thử Android 14 trở lên đã mở khóa, không có phiên truyền hay khôi phục chờ xử lý. Giữ nguyên thiết bị và điều kiện nhiệt giữa hai khối. Lệnh đo cài đè bản benchmark cùng chữ ký và đặt lại trạng thái biên dịch qua Macrobenchmark. Chỉ máy ảo bỏ cảnh báo EMULATOR.

```powershell
Set-Location Fluxio-Android
.\gradlew.bat -PfluxioTestBuildType=benchmark :app:assembleOptimizedBenchmark :macrobenchmark:assembleBenchmark :app:testNormalBenchmarkUnitTest :app:testOptimizedBenchmarkUnitTest --max-workers=2
Set-Location ..
python bq-work/check_art.py Fluxio-Android/app/build/outputs/apk/optimized/benchmark/app-optimized-benchmark.apk
adb devices
$serial = Read-Host 'ADB serial'
./bq-work/Run-AndroidArt.ps1 -Serial $serial
./bq-work/Run-AndroidArt.ps1 -Serial $serial -Reverse
```

Truyền hai đường dẫn thư mục kết quả vừa in cho `python bq-work/compare_art.py`. Mức âm nghĩa là giảm thời gian. Script từ chối khối thiếu mẫu và không ghép hai APK khác nhau. JSON lưu từng lượt. Trace gốc nằm trên thiết bị trong Android/media/com.example.fluxio.macrobenchmark và có thể bị dọn khi chạy ca tiếp theo.

Khi cần thu lại profile, dùng `./bq-work/Run-AndroidArt.ps1 -Serial $serial -Action Collect`, kiểm tra baseline-prof.txt, thay bản ở Fluxio-Android/app/src/optimizedBenchmark/art rồi build lại trước cả hai khối. Mã nguồn ở FluxioBenchmark.kt. Profile do thư viện và ứng dụng cung cấp cùng được biên dịch ở Partial. Không quy mức chênh riêng cho 3 phương thức kiểm tra.

[Tạo Baseline Profile](https://developer.android.com/topic/performance/baselineprofiles/create-baselineprofile) · [Đo bằng Macrobenchmark](https://developer.android.com/topic/performance/baselineprofiles/measure-baselineprofile)
