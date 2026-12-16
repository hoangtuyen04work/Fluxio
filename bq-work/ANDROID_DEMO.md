# Fluxio Android · hướng dẫn đối chứng hai bản

**Bản mới có [màn hình thực nghiệm trong ứng dụng](ANDROID_LAB.md).** Dùng bài này trước để trình diễn 36 MiB, sơ đồ phần, chuyển cấu hình, thử 503, tạm dừng và xuất CSV. Từ giai đoạn 5, FULL trên giao diện chạy bằng dịch vụ tiền cảnh. RealStackTest và DeviceProbeTest gọi trực tiếp client để đo riêng, không đi qua dịch vụ này.

Phạm vi áp dụng từ 16/12/2026 trên `bq-dev`. Các tài liệu cũ dùng B1 single PUT chỉ mô tả thí nghiệm trước. Normal là baseline xây phục vụ nghiên cứu. Cả hai dùng cùng backend, multipart, quy tắc part size, giới hạn ký 32 phần, buffer 64 KiB, thời gian chờ HTTP, Room, Compose và chẩn đoán. Không có độ trễ giả.

## Build và chạy

Dùng PowerShell trong `Fluxio-Android`, SDK 36, JDK tương thích Gradle. Đặt ANDROID_HOME, JAVA_HOME, GRADLE_USER_HOME nếu máy chưa nhận. Chọn thiết bị bằng ANDROID_SERIAL nếu có nhiều thiết bị. Hai APK benchmark có chữ ký debug dùng nội bộ, không debuggable, profileable, không bật R8.

```powershell
.\gradlew.bat --max-workers=2 -PfluxioTestBuildType=benchmark :app:assembleNormalBenchmark :app:assembleOptimizedBenchmark :app:testNormalBenchmarkUnitTest :app:testOptimizedBenchmarkUnitTest
adb install -r app/build/outputs/apk/normal/benchmark/app-normal-benchmark.apk
adb install -r app/build/outputs/apk/optimized/benchmark/app-optimized-benchmark.apk
```

Để thử với server HTTP giả lập trong app test, chạy riêng trên máy ảo API 29+ dùng một lần. Test sử dụng MediaStore, Room và OkHttp, xóa tệp MediaStore của nó khi kết thúc. Gradle connected test có thể gỡ app sau khi chạy. Không dùng máy có dữ liệu cần giữ.

```powershell
.\gradlew.bat --max-workers=2 -PfluxioTestBuildType=benchmark :app:connectedNormalBenchmarkAndroidTest :app:connectedOptimizedBenchmarkAndroidTest
```

Khi demo thật, kiểm tra backend và storage đều truy cập được từ thiết bị. Bản benchmark chỉ cho HTTP với 10.0.2.2 hoặc 127.0.0.1. Các URL ký cũng phải trỏ tới đích có thể truy cập từ thiết bị. Bản release yêu cầu HTTPS. Chọn cùng tệp, cùng tài khoản thử nghiệm, đăng nhập, tải lên và theo dõi tab Tiến trình. Tải xuống và so SHA-256 với bản gốc trước khi công nhận lượt đo. Đảm bảo đủ quota trước khi lặp.

## Thí nghiệm độc lập

### Kiểm tra với Spring Boot, PostgreSQL và MinIO thật

`RealStackTest` chỉ chạy khi yêu cầu tường minh. Dùng PowerShell 7 tại thư mục gốc, JDK 21, SDK 36, Maven, Docker đã chạy, máy ảo API 34 tạm tên `bq-fluxio` đã khởi động. Thay serial bằng giá trị từ `adb devices`. Không trỏ vào điện thoại có dữ liệu cần giữ. Trên máy 8 GB RAM ưu tiên build xong trước khi bật AVD. Cần hai image có sẵn theo Dockerfile trong infra/e2e. Nếu chưa có, build với tag dưới đây.

```powershell
docker build -t fluxio-e2e-postgres:17 infra/e2e/postgres
docker build -t fluxio-e2e-minio:2025.5.24 infra/e2e/minio
mvn -f fluxio/pom.xml -DskipTests package
Push-Location Fluxio-Android
.\gradlew.bat --max-workers=1 -PfluxioTestBuildType=benchmark :app:assembleNormalBenchmark :app:assembleOptimizedBenchmark :app:assembleNormalBenchmarkAndroidTest :app:assembleOptimizedBenchmarkAndroidTest :app:testNormalBenchmarkUnitTest :app:testOptimizedBenchmarkUnitTest
Pop-Location
.\bq-work\Run-AndroidPilot.ps1 -Serial emulator-5584 -Suite Study
```

Script dùng tài khoản thử ngẫu nhiên theo lượt chạy, hai container riêng không gắn volume cũ và cổng 15432, 18080, 19000 trên localhost. Chạy trực tiếp FluxioClient với MediaStore, Room, AppDiagnostics và OkHttp. Mỗi lượt mở một tiến trình test, tạo cùng dữ liệu 24 MiB từ seed cố định, tải lên bốn phần 6 MiB rồi tải về so SHA-256. Khoảng thời gian đo bao gồm chuẩn bị upload và complete. Đăng nhập, tạo fixture, tải xuống và kiểm tra hash nằm ngoài khoảng này. Không có Compose khi test tự động.

- Smoke chạy thử mỗi bản một lần và kiểm tra RESUME. Resume chỉ kiểm tra khôi phục.
- Pairs có hai lượt làm nóng hạ tầng và bốn cặp AB, BA, AB, BA. Study thêm các lượt tắt riêng từng phương pháp và RESUME. Một lượt tắt từng cơ chế chỉ dùng thăm dò. NO_M5 và NO_M6 khi mạng ổn định không cho biết hiệu quả lúc mất mạng hoặc hủy.
- Dùng `Get-ChildItem bq-results` để chọn CSV. Chạy `./bq-work/Measure-AndroidPilot.ps1 -Path <đường-dẫn-CSV>` để lấy trung vị và chênh lệch theo cặp. Phải kiểm tra log kết thúc thành công và số cặp thực tế. Nếu script gặp lỗi, CSV chỉ có các lượt đã đối chiếu SHA-256 thành công trước đó.
- RESUME dừng coroutine sau ACK thứ hai, thay một byte đầu tệp, giữ nguyên URI, tên và kích thước, khởi tạo client mới. Phần 1 cần gửi lại, phần 2 dùng lại, phần 3–4 còn thiếu. Điều kiện đạt là chỉ gửi 18 MiB và hash sau download bằng tệp vừa sửa. Đây là mô phỏng gián đoạn có kiểm soát, chưa thay cho kill process hay thử mất mạng.

### Chọn cấu hình trong APK

Optimized mặc định FULL. Chỉ launcher bản benchmark Optimized nhận extra `bq_preset` khi tạo Activity mới. Đợi tác vụ trước kết thúc, kiểm tra không còn phiên chờ và lấy log trước khi đổi cấu hình. Thay NO_M2 trong ví dụ bằng mã muốn thử. Cờ -S dừng tiến trình, chỉ dùng giữa các lượt đã hoàn tất. Mở lại với FULL sau khi thử.

```powershell
adb shell am start -S -n com.example.fluxio.optimized/com.example.fluxio.MainActivity --es bq_preset NO_M2
```

| Phép thử với FULL | Thay đổi duy nhất | Quan sát |
|---|---|---|
| REFERENCE | Dùng toàn bộ chính sách Normal để kiểm tra đối chứng | So với APK Normal trên cùng thiết bị |
| NO_M1 | Sao chép trọn tệp vào cache thay cho đọc trực tiếp với nguồn seek được | source_ready, stagedBytes, thời gian tới part_start. Nguồn không seek được có thể phải sao chép ở cả hai bản |
| NO_M2 | 1 thay cho tối đa 4 worker | peakWorkers, các cặp part_start/part_ok, thời gian. Cần trên 32 phần để đánh giá việc bỏ chờ cả lô |
| TWO_WORKERS | Tối đa 2 tác vụ trên cùng hàng đợi | Thử thêm phương án giữa 1 và 4 tác vụ với cùng tệp và điều kiện |
| NO_M3 | Phát tiến độ từng buffer thay cho gộp 100 ms | bufferEvents, publications. ACK và trạng thái luôn phát ngay. Dùng thêm Perfetto để kết luận về khung hình |
| NO_M4 | Thêm ghi Room sau mỗi 256 KiB của một phần | progressWrites chỉ đếm ghi tạm. Cả hai vẫn ghi ACK và đối soát với server khi tiếp tục |
| NO_M5 | Chờ cố định 5 giây thay cho backoff, jitter và theo dõi mạng khi lỗi truyền | recovery_wait, network_available, retries. Cả hai tôn trọng Retry-After và giới hạn chung 4 lần thử lại mỗi lượt |
| NO_M6 | Trên UI dùng ViewModel và không truyền lệnh hủy trực tiếp đến OkHttp Call | Kết hợp hai thay đổi. Dùng bài cancellation của DeviceProbeTest để kiểm tra riêng cầu nối hủy HTTP |

## Đo giao diện, mạng và vòng đời trên AVD riêng

Chỉ chạy trên máy ảo dùng một lần tên `bq-fluxio`, API 34, x86_64, có mạng mặc định, Wi-Fi và dữ liệu di động ở cấu hình mặc định. Script chỉ nhận serial emulator và kiểm tra tên AVD. Nó mở HTTP trên 127.0.0.1:18081 của máy tính, dùng 10.0.2.2 từ Android để kiểm tra đường mạng thật qua emulator. Không dùng ADB reverse hay Docker trong nhóm phép đo này. Cần Python 3, PowerShell 7, SDK platform-tools và APK benchmark cùng gói AndroidTest được build ở bước trên.

```powershell
.\bq-work\Run-AndroidDeviceProbes.ps1 -Serial emulator-5584 -Install
```

Đổi serial cho đúng AVD tạm. Có thể dùng `-Case liveUpload`, `-Case frames`, `-Case network`, `-Case cancellation`, `-Case process` hoặc `-Case missingSource`. Bỏ `-Install` nếu bản hiện tại đã cài. Mỗi lượt có mã ngẫu nhiên trong tên CSV. Script ghi kết quả vào bq-results. Khi chạy lại sau lỗi ở giữa bài process hoặc liveUpload, dùng AVD sạch vì server thử chỉ giữ dữ liệu trong bộ nhớ.

| Bài thử | Thiết kế và phạm vi |
|---|---|
| M1–M4 trong khi upload | liveUpload dùng một tệp MediaStore 36 MiB, 36 PUT thật tới máy chủ thử, mỗi phần 1 MiB. Máy chủ so SHA-256 với mẫu đã biết. Máy chủ này không thực thi giới hạn part size của MinIO. ActiveTransferCard nhận StateFlow từ uploadMultipart. Hai lượt làm nóng, bốn khối gồm FULL và NO_M1 đến NO_M4, chạy đảo thứ tự từng cặp khối. Mỗi khối chỉ có một FULL chung. |
| M3 | Hiển thị ActiveTransferCard thật trong MainActivity. Phát lại 384 lần ghi 64 KiB và 4 ACK trong 3 giây bằng UploadMeter. Bỏ 2 lượt đầu, sau đó đo 4 cặp đảo thứ tự NO_M3 và FULL. FrameMetrics ghi tổng thời gian mỗi khung và deadline tương ứng. Chỉ giữ khung bắt đầu trong cửa sổ đo. Perfetto lưu vết để kiểm tra thêm. Không đánh đồng số khung được vẽ của thẻ tĩnh với FPS hoạt ảnh. |
| M5 | Tắt mạng bằng chế độ máy bay trên AVD. Chờ Android báo mất mạng, thử PUT 64 KiB và yêu cầu khôi phục kết nối sau 7,5 giây. Đo theo thời điểm quan sát được activeNetwork, lấy mẫu 20 ms sau lệnh bật lại. Đối chiếu NO_M5 và FULL hai cặp. Việc có mạng không tự bảo đảm HTTP thành công. |
| M6 | Máy chủ thử nhận trọn PUT nhưng không phản hồi. Hủy khi peer đã nhận 64 KiB. Cả hai dùng cùng giới hạn đọc 1.500 ms trong bài thử. Ghi độ trễ tới job.join và lúc quan sát EOF. Không coi 1.500 ms là timeout của ứng dụng khi dùng thật. |
| Khởi động lại | Dừng chính tiến trình Android thử ngay sau 2 ACK đã ghi Room. Khởi chạy lại AndroidJUnitRunner với PID khác. Máy chủ thử xác minh hash từng phần và từ chối gửi trùng. Phiên khởi tạo dùng một worker và staging để kiểm tra dọn file sót. Lượt tiếp tục dùng FULL. |
| Mất nguồn | Xóa tệp MediaStore do test tạo sau khi dừng phiên, thử tiếp tục, xác minh lỗi nguồn và khả năng bỏ phiên. Khác với thu hồi quyền đọc một URI vẫn còn tồn tại. |

### Đo riêng M1–M4 khi có giao diện

Giữ màn hình AVD sáng, không mở ứng dụng khác trong quá trình chạy. Lệnh sau dùng gói benchmark Optimized và AndroidTest của nó. Python đọc CSV, kiểm tra đủ lượt và xuất HTML cạnh CSV. Khi chạy lại công cụ phân tích, truyền đúng tệp đã ghi thay vì ghép nhiều đợt đo.

```powershell
.\bq-work\Run-AndroidDeviceProbes.ps1 -Serial emulator-5584 -Install -Case liveUpload
$csv = Get-ChildItem .\bq-results\bq-LIVE-*.csv | Sort-Object LastWriteTime -Descending | Select-Object -First 1
python -B -X utf8 .\bq-work\measure_live.py $csv.FullName
```

`prepareMs` đo riêng AndroidUploadSource.prepare. `acceptedBeforeSecondSign` đếm sự kiện part_ok trước sự kiện sign_parts_ok thứ hai, không phải số ACK đã ghi Room. `durationMs` và `cpuMs` do AppDiagnostics ghi. FrameMetrics lọc theo thời điểm bắt đầu khung trong khoảng gọi recordUpload, gồm chi phí ghi log. Cửa sổ này rộng hơn bộ đếm durationMs. Biểu đồ dùng P95 tính riêng từng lượt, không lấy P95 của toàn bộ khung gộp.

## Cách đọc bằng chứng

- Lấy `Android/data/<applicationId>/files/logs/upload-performance.csv` và `upload-trace.csv` trên thiết bị, ghép theo runId. Kiểm tra configuration, multipart_plan, android_metrics, run_end và trạng thái. Không đưa dữ liệu nhận dạng hay URL ký vào báo cáo.
- Dữ liệu ghi vào sink chưa thể hiện server đã lưu. attemptedBytes cộng các lần gửi lại. confirmedBytes theo part ACK hoặc đối soát. Một lần tiếp tục có thể xác nhận dữ liệu của lượt trước. Không lấy tổng dung lượng chia thời gian của lượt tiếp tục làm tốc độ toàn tệp.
- Đo thử trước khi chốt cấu hình. Dùng thứ tự xen kẽ AB/BA, cùng build, tệp, thiết bị, mạng và tải nền. Tối thiểu ghi từng lượt, số mẫu, trung vị và khoảng biến thiên. Tách lỗi, retry và hủy khỏi nhóm thành công. Không suy từ số lần phát StateFlow ra số lần Compose vẽ, từ heap ra tổng RAM hoặc từ CPU ra pin.
- Demo 1 cho thấy cache và worker khi tải tệp lớn. Demo 2 đối chiếu tiến độ, số ghi tạm và Perfetto. Demo 3 thử mất mạng, hủy và mở lại sau gián đoạn. Sau khi tiến trình chết cần đăng nhập lại. Force-stop không phải phép đo chạy nền.
- Kết quả được xác minh nằm ở [HANDOFF.md](HANDOFF.md) và [SESSION_LOG.md](SESSION_LOG.md). Hướng dẫn này không phải kết quả benchmark.
