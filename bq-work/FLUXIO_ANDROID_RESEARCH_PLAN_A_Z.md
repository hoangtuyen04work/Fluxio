# Kế hoạch nghiên cứu và hoàn thiện đề tài Fluxio trên Android

Ngày lập 15/12/2026. Lịch thực thi hai ngày, một thành viên cùng AI. Các mục kỹ thuật là thiết kế và tiêu chí kiểm chứng. Trạng thái thực tế nằm trong HANDOFF.md.

## 1. Kết quả cuối cùng cần đạt

Hoàn thiện đề tài **Tối ưu hiệu năng truyền tải tệp tin trong ứng dụng Android**, sử dụng Fluxio làm đối tượng thực nghiệm. Trọng tâm là cách Android đọc tệp, sử dụng bộ nhớ, điều phối coroutine và request, cập nhật Compose, ghi trạng thái và quản lý tài nguyên theo vòng đời.

Chỉ phát triển và trình diễn hai bản ứng dụng:

- **Fluxio Normal:** bản cơ sở được xây theo cách lập trình phổ thông, ưu tiên dễ hiểu và chức năng cơ bản, chưa áp dụng các chính sách tối ưu đang nghiên cứu.
- **Fluxio Optimized:** bản áp dụng sáu phương pháp tối ưu, có bằng chứng triển khai trên luồng người dùng thực sự sử dụng.

Normal có thể kém hiệu quả rõ ràng về I/O, ghi trạng thái, cập nhật UI hoặc công việc mạng dư thừa. Sự kém hiệu quả phải bắt nguồn từ cách triển khai có thể giải thích, không thêm độ trễ giả, vòng lặp vô ích, bóp mạng riêng hay cố tình làm hỏng dữ liệu.

Mã nguồn hiện tại có một số tối ưu. Theo định hướng của nhóm, không coi đó là đóng góp đã hoàn thành: rà soát, tái sử dụng và chuyển vào Optimized khi phù hợp. Normal là baseline được xây cho nghiên cứu, không tuyên bố là phiên bản lịch sử nguyên trạng.

Đầu ra cuối:

1. Hai APK cài song song được, có mã băm và manifest cấu hình.
2. Sáu hồ sơ nghiên cứu, mỗi hồ sơ có bài toán, giả thuyết, phương án, mã triển khai và kết quả đối chứng.
3. Bộ kịch bản tự động hoặc bán tự động; dữ liệu thô CSV/JSON; trace và video demo.
4. Báo cáo, slide và kịch bản bảo vệ liên kết trực tiếp với mã nguồn và bằng chứng.
5. Bảng kết luận phân biệt phương pháp có lợi, phương pháp chưa có lợi và giới hạn thực nghiệm.

## 2. Phạm vi và giới hạn

### 2.1. Phạm vi bắt buộc

- Upload tệp là hành trình nghiên cứu chính.
- Download hiện có được giữ và kiểm tra hồi quy; không mở thêm đề tài segmented download ở giai đoạn này.
- Sáu hướng: bộ nhớ–I/O; lập lịch song song; Compose và tiến độ; checkpoint; retry theo kết nối; vòng đời và hủy.
- Android client tạo ra thay đổi chính; backend và MinIO dùng chung làm môi trường truyền và xác nhận dữ liệu.
- Giữ giới hạn sản phẩm hiện tại: tối đa 5 GiB/tệp và quota 20 GiB/người dùng, trừ khi nhóm chủ động điều chỉnh bằng thay đổi đặc tả riêng.
- Tệp truyền nguyên vẹn, không nén mất dữ liệu, không thêm mã hóa ứng dụng vào phép so sánh.

### 2.2. Không đưa vào đóng góp chính

- Tối ưu Spring Boot, MinIO, PostgreSQL hoặc tăng cấu hình máy chủ.
- Microservices, Redis, Kafka, đổi giao thức để tăng số lượng công nghệ.
- Bảo mật mở rộng giống nhóm 7; chỉ giữ nền bảo mật chung tương đương.
- Baseline Profiles, R8, khởi động ứng dụng là mở rộng sau sáu hướng chính; không thay thế các hạng mục chưa có số liệu.
- Kết luận tiết kiệm pin chỉ từ CPU hoặc số request; nếu chưa đo năng lượng trên thiết bị phù hợp thì ghi chưa đo.
- Cam kết trước phần trăm cải thiện hoặc bảo đảm mọi cấu hình Optimized luôn nhanh hơn.

### 2.3. Nguyên tắc học từ nhóm 7

Học cách nối vấn đề cụ thể với cơ chế Android, chỉ ra tệp/lớp sửa và đối chứng bằng công cụ. Không sao chép kỹ thuật ảnh, Socket hay bảo mật nếu Fluxio không có cùng bài toán. Không cần phát minh thuật toán hoàn toàn mới; cần khảo sát, lựa chọn, triển khai và đánh giá có phương pháp.

## 3. Hiện trạng đã đối chiếu và phần cần thay đổi

| Vị trí hiện tại | Đã đọc thấy | Quyết định trong kế hoạch |
|---|---|---|
| `FluxioClient.kt` | Single PUT streaming; multipart; seek bằng descriptor riêng; semaphore 4; batch 32; recovery SharedPreferences | Tái sử dụng phần đúng trong engine Optimized; tách chính sách khỏi client; không nhân đôi toàn bộ client |
| `MainActivity.kt` / `TransferViewModel` | UI gọi client trong `viewModelScope` và `Dispatchers.IO` | UI gửi lệnh cho repository; phạm vi thực thi khác nhau qua policy; UI không giữ logic HTTP |
| `MultipartUploadEngine.kt` | Engine riêng có reconcile, retry và giới hạn concurrency | Hợp nhất với luồng UI; xử lý khác biệt với `FluxioClient` thay vì để hai implementation không đồng bộ |
| `StreamingPartUploader.kt` | RequestBody đọc range bằng buffer 64 KiB; gọi HTTP đồng bộ | Bổ sung source abstraction, đo lường và cầu nối cancellation |
| `TransferWork.kt` | Có scheduler/worker; executor qua biến tĩnh nullable | Chưa đủ để phục hồi process độc lập; thay bằng dependency có thể khởi tạo lại từ Application/worker factory |
| `RoomTransferStore.kt` | Lưu transfer/part; mapping offset đang đặt 0 | Kiểm tra invariant offset và sửa mapping khi đưa vào đường chạy chính |
| `TransfersScreen.kt` | Thanh tiến độ không xác định | Xây progress byte cho cả hai bản; khác nhau ở chính sách phân phối cập nhật |
| `FilesScreen.kt` | Có LazyColumn/key; lọc và tổng hợp tại tầng UI | Giữ chức năng; chỉ tối ưu phần chứng minh liên quan đến tiến độ và jank, không nhận LazyColumn là đóng góp mới |
| `AppDiagnostics.kt` | CPU process, heap lấy mẫu 100 ms, UID TX, thời gian | Mở rộng metrics; heap không gọi là toàn bộ RAM; UID TX không gọi là byte payload chính xác |
| `UploadTrace.kt` | Append log đồng bộ ở các mốc HTTP/part | Không ghi từng buffer theo cùng cách; chuẩn hóa telemetry ít gây nhiễu cho hai bản |
| `UploadApplicationService.java` | Part size được quyết định lúc tạo phiên; offset theo part size cố định | Giữ kích thước part cố định trong mỗi phiên; chưa đổi part size giữa phiên |
| `benchmark-logs/20261203-sizes-repeat2` | Hai lượt mỗi chế độ/kích thước; có trường hợp multipart chậm hơn | Bằng chứng thăm dò; không dùng làm kết quả cuối hay ngưỡng chọn chiến lược |
| OpenSpec hiện tại | B0–B4, Normal single PUT, Optimized multipart; giao thức benchmark cũ | Cần cập nhật trước khi lập trình thiết kế mới; xem mục 5 |

Các nhận xét trên là điểm bắt đầu từ đọc mã, không thay thế kiểm thử trên thiết bị. Trước khi sửa, tái xác minh call graph và ghi commit/source fingerprint. `progress.md` cũ không tự chứng minh trạng thái hiện tại.

## 4. Bài toán khoa học và giả thuyết

### 4.1. Bài toán tổng quát

Tệp lớn, nhiều sự kiện tiến độ và kết nối biến động tạo áp lực lên bộ nhớ, I/O, main thread, lưu trữ và hệ thống tác vụ Android. Một ứng dụng vẫn có thể upload thành công nhưng chờ lâu trước khi bắt đầu, giật khi thao tác, ghi database quá nhiều, thử lại vô ích hoặc tiếp tục gửi sau khi người dùng yêu cầu hủy.

Mục tiêu là giảm chi phí và cải thiện trải nghiệm trong các điều kiện đã xác định, đồng thời giữ tính đúng của tệp và trạng thái phiên.

### 4.2. Sáu câu hỏi nghiên cứu

| ID | Câu hỏi | Giả thuyết cần kiểm chứng | Chỉ số chính |
|---|---|---|---|
| RQ1 | Có thể giảm chi phí chuẩn bị tệp mà vẫn giữ bộ nhớ có giới hạn không? | Direct streaming với source capability và buffer hợp lý giảm staging/I/O; RAM không tăng theo kích thước tệp | Chuẩn bị, cache đỉnh, byte đọc/ghi, CPU, PSS/heap |
| RQ2 | Cách lập lịch nào sử dụng tài nguyên hiệu quả hơn? | Worker queue hữu hạn và concurrency phù hợp giảm khoảng chờ so với tuần tự/batch barrier | Thời gian hoàn tất, goodput, utilization, CPU |
| RQ3 | Phân phối tiến độ thế nào để UI mượt nhưng vẫn cập nhật kịp? | Gộp sự kiện và thu hẹp state giảm công việc Compose mà không làm stale quá mức | Frame time, jank, update rate, độ mới tiến độ |
| RQ4 | Lưu checkpoint với tần suất nào là phù hợp? | Gộp progress write giảm giao dịch với chi phí phục hồi có thể kiểm soát | DB writes, transaction time, resume time, resend |
| RQ5 | Retry dựa trên sự kiện có hiệu quả hơn chờ cố định không? | Network callback + phân loại lỗi giảm request vô ích và phản ứng phù hợp khi nối lại | Attempt offline, delay phục hồi, redundant payload |
| RQ6 | Quản lý vòng đời và cancellation tác động thế nào đến công việc dư thừa? | Engine có ownership rõ và HTTP cancellation giảm thời gian dừng, tránh trùng tác vụ | Cancel latency, byte sau hủy, active call/FD, completion |

Không đặt mục tiêu duy nhất là tối đa throughput. Một phương án có thể giảm I/O hoặc jank nhưng tăng một phần thời gian; báo cáo đánh đổi. Không gộp sáu chỉ số thành điểm tổng tùy ý.

## 5. Thiết kế đúng hai bản và xử lý đặc tả cũ

### 5.1. Hai APK từ một codebase

Dùng product flavor dự kiến `normal` và `optimized`, cùng build type benchmark gần release. Tên package dự kiến `com.example.fluxio.normal` và `com.example.fluxio.optimized`; cùng target/min SDK, dependency, R8, ký thử nghiệm và mức instrumentation.

Một flavor cho Normal, một flavor cho Optimized. Debug/release là build type kỹ thuật, không là phiên bản nghiên cứu thứ ba. Chỉ phát hành hai APK được chọn cho bộ bằng chứng cuối.

Chung UI nghiệp vụ, DTO, backend adapter, checksum verifier, thời gian đo, model trạng thái và exporter. Khác nhau ở policy/implementation có chủ đích. Nhãn Normal/Optimized trong nghiên cứu thay cho cách hiểu cũ single PUT/multipart.

### 5.2. Định nghĩa baseline phổ thông

| Trục | Normal mặc định | Optimized mặc định |
|---|---|---|
| Đọc tệp | Copy toàn file vào cache bằng buffer nhỏ cố định, rồi đọc cache để truyền | Đọc trực tiếp nguồn seekable; fallback staging có kiểm soát khi nguồn không đáp ứng |
| Truyền | Multipart tuần tự; part size cùng giá trị cho phép so chính | Worker queue hữu hạn, concurrency từ khảo sát |
| UI | Phát progress mỗi buffer; state quan sát ở phạm vi màn hình | Gộp progress, state theo transfer, thu hẹp composable cập nhật |
| DB | Không batch các progress update đã tiếp nhận; writer chạy ngoài main thread | Coalesce/checkpoint; part ACK và terminal state lưu đúng lúc |
| Retry | Retry theo khoảng chờ cố định và giới hạn lần thử | Theo kết nối và loại lỗi; backoff/jitter/Retry-After |
| Vòng đời | Công việc gắn screen/ViewModel; best-effort hủy ở mức tác vụ | Executor độc lập UI; cancellation tới HTTP; reconcile khi khôi phục |

Normal không giữ toàn bộ tệp trong ByteArray, không cố tình tạo OOM, không chạy network/DB trên main thread, không bỏ đóng stream, không cố ý làm rò Activity, không bỏ xác thực. Copy vào cache là chi phí lưu trữ/I/O, không tự chứng minh RAM tỷ lệ kích thước tệp.

Normal có giới hạn queue để không tăng RAM vô hạn. Nếu progress nhanh hơn writer, áp dụng backpressure đơn giản; đây là baseline chưa tối ưu throughput, không phải chương trình lỗi. Normal có hủy và giải phóng tài nguyên ở `finally`; khả năng dừng HTTP tức thời là nội dung khác biệt cần đo, không giữ request chạy vô thời hạn.

### 5.3. Công bằng về chức năng và giới hạn capability

- Cả hai truyền đúng cùng loại tệp, cùng API multipart, cùng part size cho các so sánh chính, có tiến độ và đường phục hồi sau khi người dùng mở lại.
- Khác nhau về sự liên tục khi rời màn hình được công bố là khác biệt execution model; không gọi đó là cùng capability nền.
- Xoay màn hình không mặc định làm chết ViewModel. Thử xoay để kiểm tra không nhân đôi tác vụ; dùng rời navigation destination/clear ViewModel cho demo screen scope.
- Force-stop là tình huống riêng: không hứa Optimized tự khởi động khi người dùng chưa mở lại. Cả hai phải tuân thủ hạn chế Android.
- Sau process death, nếu token chỉ ở RAM thì vào `AUTH_REQUIRED`, yêu cầu đăng nhập lại rồi resume. Không thêm lưu token chỉ để làm đẹp demo.
- Không cho Normal bất lợi về server, dữ liệu, timeout, băng thông hoặc build type ngoài biến đang thử.

### 5.4. Đo riêng phương pháp mà vẫn chỉ có hai APK

Optimized có cấu hình thí nghiệm nội bộ, chọn từ launcher/test harness trước khi chạy, không đặt vào luồng người dùng thông thường. Preset `REFERENCE` chạy các policy tương đương Normal; preset `FULL` chạy cấu hình cuối; các preset M1…M6 chỉ thay một policy từ reference hoặc loại một phương pháp khỏi FULL.

Preset là cấu hình một APK, không tạo app thứ ba. Mỗi lượt export hash cấu hình. Trước phân tích, xác minh Normal và Optimized/REFERENCE tương đương trong sai số thăm dò; không khẳng định nhị phân giống nhau.

Hai lớp bằng chứng:

1. Normal vs Optimized/FULL: hiệu quả tích hợp.
2. Trong Optimized cùng binary: REFERENCE vs thay một policy hoặc FULL vs bỏ một policy: đóng góp riêng.

### 5.5. Cập nhật OpenSpec

Tạo ghi chú quyết định mới, cập nhật proposal/design/contracts/tasks/progress và traceability trước khi sửa code. Yêu cầu hai APK của người dùng là định hướng hiện tại; không cần thêm cổng xin lại cùng quyết định.

Các điểm phải thay: Normal không còn đồng nghĩa B1 single PUT; B0–B4 chuyển thành tên phép thử lịch sử/preset nếu còn dùng, không phải năm app; bỏ các gate backend capacity khỏi nghiệm thu nghiên cứu Android; giữ integrity/quota/idempotency; sửa retry bound và redundant-byte bound cho nhiều outage; thay ngưỡng throughput tuyệt đối bằng mục tiêu thăm dò trên môi trường được đo. Single PUT hiện có có thể giữ nội bộ làm phép thử phụ, không làm yếu đối chứng sáu tối ưu Android.

Tài liệu này là kế hoạch nghiên cứu mới, không tự sửa các hợp đồng cũ. Bằng chứng cũ được giữ nguyên và gắn nhãn legacy.

## 6. Kiến trúc triển khai dự kiến

### 6.1. Các lớp

```text
Compose screens -> TransferViewModel -> TransferRepository
                                      |
                              TransferCoordinator
                 /           /        |         \             \
        SourceReader   PartScheduler  Progress   Checkpoint   RecoveryPolicy
                 \           |        |         /             /
                      MultipartTransferEngine
                         /             \
                  OkHttp data plane   Retrofit control plane
                         |             |
                       MinIO       Spring Boot

Normal executor: screen/ViewModel scope -> cùng engine + Normal policies
Optimized executor: Android background adapter -> cùng engine + Optimized policies
Telemetry: các lớp -> counters/events -> bounded writer -> CSV/JSON/trace
```

Tên lớp là dự kiến, điều chỉnh sau spike; tránh nhiều module Gradle khi chưa cần. Tách package đủ rõ để một phương pháp có thể thay độc lập.

### 6.2. Gói/lớp dự kiến

| Package | Thành phần | Trách nhiệm |
|---|---|---|
| `transfer/source` | `SourceDescriptor`, `SourceCapabilities`, `SourceReader`, `StagingSourceReader`, `DirectRangeSourceReader` | Metadata, quyền URI, đọc range và fallback |
| `transfer/policy` | `ExperimentConfig`, `TransferPolicyFactory` | Cấu hình bất biến, chọn Normal/Optimized |
| `transfer/scheduling` | `SequentialPartScheduler`, `BoundedWorkerScheduler`, `InFlightBudget` | Hàng đợi và giới hạn tài nguyên |
| `transfer/progress` | `TransferCounters`, `ProgressSnapshot`, `ProgressPublisher` | Đếm attempt/confirmed bytes, phân phối UI |
| `transfer/persistence` | `CheckpointPolicy`, `TransferDao`, store hiện có | Durable state, transaction, migration |
| `transfer/network` | `ConnectivityObserver`, `RetryClassifier`, `RetryCoordinator`, `CancellableCallAdapter` | Network/error/cancellation |
| `transfer/execution` | `TransferExecutor`, `ExecutionAdapter`, `ActiveTransferRegistry` | Ownership, khởi tạo lại, chống chạy trùng |
| `diagnostics` | `RunRecorder`, `MetricsSampler`, `TraceSink` | Đo ít gây nhiễu, flush và export |
| `macrobenchmark` | Module `com.android.test` | UI journey, frame metrics và trace |

### 6.3. Invariant cần giữ

- Part offset/size bất biến theo phiên, hợp lệ với server; không đổi kích thước part giữa phiên.
- Server xác nhận part là nguồn đối soát; byte đã ghi vào socket không đồng nghĩa byte đã xác nhận.
- Mỗi transfer chỉ có một owner đang thực thi trong process; chống duplicate theo ID cả khi enqueue/restart.
- `confirmedBytes` không vượt tổng; `attemptBytes` có thể vượt kích thước tệp do retry.
- UI progress có thể gộp, dữ liệu điều khiển/state machine không được mất vì conflation.
- Cancel khác pause. Pause giữ phiên để tiếp tục; cancel chấm dứt intent, yêu cầu abort và cleanup có kiểm soát.
- Không giữ Activity/Composable trong engine, Room store hoặc HTTP callback.
- Token và presigned URL không ghi vào log; log URI được thay bằng ID/nhãn thử nghiệm.

## 7. M1 — Bộ nhớ và I/O có giới hạn

### 7.1. Bài toán và mô hình chi phí

Staging tạo thêm một lần đọc nguồn, một lần ghi cache và một lần đọc cache. Nó hỗ trợ nguồn không seek nhưng tăng thời gian chuẩn bị và nhu cầu dung lượng. Direct streaming bỏ bản sao trung gian với nguồn phù hợp, đổi lại cần quản lý quyền và khả năng mở lại nguồn.

Mô hình gần đúng: `M_buffer = workers × buffersPerWorker × bufferSize`; `M_process` còn gồm HTTP/TLS, runtime, DB, UI và native. Không dùng công thức buffer để kết luận toàn bộ RAM.

### 7.2. Các bước triển khai

1. Tạo `SourceDescriptor`: URI, tên, size, loại provider, quyền lưu bền và fingerprint metadata.
2. Thử mở descriptor và kiểm tra seek bằng thao tác hợp lệ; không suy ra từ đuôi tệp hoặc scheme.
3. Source seekable: mỗi worker có descriptor độc lập, seek đúng offset; không chia sẻ file position.
4. Source không seekable: chọn staging một lần với quota cache, kiểm tra dung lượng và cleanup. Không lặp skip từ đầu cho mỗi part lớn nếu điều đó gây tổng I/O tăng mạnh.
5. Size không xác định: giữ yêu cầu exact size hiện tại hoặc công bố fallback staging riêng; không âm thầm pre-scan ngoài khoảng đo.
6. Buffer candidates 16/64/256 KiB; thử cấp phát mỗi request và pool hữu hạn nếu profiler cho thấy churn. Không thêm pool chỉ vì tên kỹ thuật.
7. Ràng buộc pool, descriptor và hàng đợi; mọi buffer/descriptor trả lại trong finally kể cả lỗi/cancel.
8. Thu thập source bytes read, staging bytes written, buffer in-flight và FD count ở mốc.

### 7.3. Thực nghiệm M1

- Giữ multipart tuần tự, cùng part size và retry policy; thay duy nhất staging/direct để tách chi phí nguồn.
- Nguồn local seekable và test DocumentsProvider không seekable có dữ liệu xác định; cloud provider là mở rộng có sai số mạng riêng.
- Dùng 100 MiB/1 GiB, thử 5 GiB khi dung lượng cho phép; tính cả cache đầu/cuối và đỉnh.
- Khảo sát buffer trên direct reader riêng, không nhân tất cả cấu hình với mọi network profile.
- Lặp 20 vòng mở–truyền–hủy để kiểm tra FD/bộ nhớ sau ổn định. Không force GC trong phép đo timing chính.

Demo: Normal có pha chuẩn bị/cache tăng; Optimized nguồn local đi vào truyền trực tiếp. Nguồn không seekable cho thấy fallback đúng, không hứa no-cache mọi nguồn.

Đạt: dữ liệu đúng; không rò FD; memory/buffer bound đúng; số đo chứng minh loại chi phí giảm. Nếu RAM gần như bằng nhau thì kết luận I/O/cache, không tuyên bố giảm RAM lớn.

## 8. M2 — Lập lịch và concurrency

### 8.1. Bài toán

Tuần tự dễ triển khai nhưng có thể không khai thác hết đường truyền. Batch barrier có thể để worker rảnh khi chờ part cuối. Concurrency quá cao có thể không tăng goodput và tăng tài nguyên. Các hiệu ứng phụ thuộc server và băng thông, cần đo.

### 8.2. Thiết kế

- Normal: for-loop part tuần tự, thực thi blocking HTTP ngoài main thread.
- Optimized: bounded `Channel<PartTask>` + K worker trong structured concurrency; worker rảnh lấy part tiếp theo.
- Producer ký URL theo cửa sổ nhỏ, luôn tôn trọng giới hạn 32 part mỗi request ký; chữ ký có expiry và refresh.
- Một ngân sách in-flight chung cho coordinator; không tạo semaphore độc lập khiến tổng worker vượt cấu hình khi có nhiều phiên.
- Dùng dispatcher cho blocking I/O; hash CPU nếu có ở dispatcher CPU riêng có giới hạn. Coroutine không tự biến blocking HTTP thành non-blocking.
- Không tăng `Dispatchers.IO` toàn ứng dụng để thay cho thiết kế scheduler.
- Lỗi một worker: coordinator quyết định retry/pause/fail; không để exception không kiểm soát hủy và gửi lại các part đã thành công.
- Chưa thêm thích ứng mặc định. Khảo sát cố định 1/2/4 trước; chỉ mở rộng 1–4 theo throughput/error nếu còn thời gian và có đối chứng rõ.

### 8.3. Thực nghiệm

1. Sequential vs batch barrier vs continuous worker queue trong cùng Optimized binary, cùng K=4 cho phép so batch/queue.
2. Thử K=1/2/4, part 8/16/32 MiB; bước đầu khảo sát trên 100 MiB/1 GiB, chỉ chọn ít cấu hình để xác nhận.
3. Tệp đủ nhiều part vượt một batch nếu muốn đo barrier batch 32; không dùng tệp chỉ có bốn part rồi tuyên bố loại barrier có lợi.
4. Một kịch bản fault injection có độ trễ part cố định tại test proxy, áp dụng y hệt cho hai bản; ghi rõ đây là synthetic straggler, không giả là mạng tự nhiên.
5. Đo thời gian create/sign/read/send/complete, active worker timeline, queue wait, CPU, heap/PSS và goodput.

Demo: Gantt worker theo thời gian, mức active worker và thời điểm hoàn tất. Không coi worker luôn bận là mục tiêu độc lập; phải kiểm tra throughput/CPU/jank.

Chọn cấu hình: loại lỗi tính đúng và vi phạm tài nguyên trước; trong vùng thời gian gần nhau chọn cấu hình nhẹ hơn. Không chọn từ một lượt đẹp nhất.

## 9. M3 — Tiến độ và Jetpack Compose

### 9.1. Bài toán

Ở buffer 64 KiB, một tệp 1 GiB tạo khoảng 16.384 lần đọc/gửi, chưa kể retry. Nếu mỗi lần trở thành state màn hình, notification và DB write, chi phí có thể lớn dù bản thân truyền mạng không cần UI cập nhật dày như vậy.

### 9.2. Pipeline progress

```text
RequestBody counters -> atomic/serialized aggregation
                    -> UI snapshot policy -> StateFlow -> progress composable
                    -> checkpoint policy -> Room
                    -> notification policy
                    -> telemetry counters
```

Đếm `attemptBytes`, `confirmedBytes` và bytes của các attempt đang chạy riêng. Tiến độ hiển thị không vượt 100%, không cộng hai lần attempt thất bại. Tốc độ/ETA được tính trên cửa sổ và có trạng thái chưa đủ mẫu; chỉ báo hoàn tất sau server complete thành công.

Normal phát sự kiện mỗi buffer cho observer trên dispatcher thích hợp; không cố tình đưa read/network lên main thread. Optimized lấy snapshot mỗi 100/250/500 ms để khảo sát, `distinctUntilChanged` theo dữ liệu hiển thị, gộp riêng UI/notification. Terminal event phát ngay.

UI thu thập theo lifecycle. Progress composable nhận state hẹp; các row lịch sử không đọc số byte thay đổi liên tục. Dùng key ổn định; dùng remember/derived state đúng dependency sau khi trace chỉ ra chi phí. Không thêm debounce vào nút Hủy/Pause hoặc trì hoãn terminal event.

### 9.3. Đo độc lập

- Normal vs chỉ bật M3, DB policy giống nhau và được kiểm soát. Nếu cùng giảm DB write thì không quy toàn bộ lợi ích cho Compose.
- Ở phép đo M3 riêng có thể dùng checkpoint policy chung nhẹ để phần DB không che lấp kết quả.
- 100 MiB có thể quá nhanh cho cuộn; chọn 1 GiB hoặc profile mạng đủ dài để hoàn thành journey 30–60 giây.
- Tập danh sách metadata giả lập 1.000 và 5.000 item, seed cố định, có nhãn synthetic. Không cần tạo hàng nghìn object thật để gây tải UI.
- Macrobenchmark journey cuộn/chuyển tab/tìm kiếm cố định; `FrameTimingMetric`, frame duration p50/p95, frame overrun khi API hỗ trợ; trace Compose ở lượt chẩn đoán riêng.
- Độ mới progress = thời điểm snapshot hiển thị trừ thời điểm số đo tương ứng; đo bằng instrumentation, không so số byte từ hai đồng hồ chưa đồng bộ.

Demo: hai video cùng hành trình, overlay frame time và update/sec; UI vẫn đúng và có tiến độ đủ mới. Có thể recomposition giảm mà jank chưa đổi; báo cáo đúng hai loại kết quả.

## 10. M4 — Checkpoint và lưu trữ cục bộ

### 10.1. Bài toán và tính đúng

Progress display là trạng thái tạm; part ACK và remote session là dữ liệu phục hồi. Lưu quá nhiều tạo chi phí DB; lưu quá ít tăng stale state/đối soát. Với multipart lấy server làm nguồn sự thật, bỏ một local ACK không tự làm mất part đã nhận; resume phải ListParts trước khi quyết định gửi lại.

### 10.2. Triển khai

- Room chung schema hai bản; migrations kiểm tra từ dữ liệu hiện tại. Không xóa dữ liệu cũ để né migration.
- Normal: writer nhận từng progress event, cập nhật từng giao dịch không batch, ngoài main thread; queue hữu hạn để tránh runaway memory. Ghi lại blocked/queued time.
- Optimized: coalesce progress; candidate checkpoint 250/1.000/2.000 ms hoặc theo byte, làm thí nghiệm riêng; không mở DB mỗi lần ghi.
- Part ACK: persist đúng part và offset. Các terminal state, remoteUploadId, create/complete idempotency key ghi theo mốc quan trọng, không được bỏ bởi coalescing.
- Transaction cho chuyển trạng thái cần nguyên tử; không gom một transaction giữ lock suốt quá trình truyền mạng.
- Không bật/tắt SQLite durability/WAL tùy tiện giữa hai bản; ghi cấu hình thực tế và kiểm tra Room defaults theo thiết bị.
- Khi khôi phục: load local intent -> kiểm tra quyền/auth -> đối soát server -> tính missing parts -> tiếp tục.
- File nguồn thay nội dung cùng size là rủi ro riêng: khóa tính bất biến cho dữ liệu thử; nếu bổ sung hash fingerprint phải tính chi phí cả hai bản hoặc tách phép thử.

### 10.3. Thí nghiệm

Giữ UI publication policy chung để tách DB. Đo DAO calls, transaction count/time, queue wait, CPU và frame metrics; transaction count không đồng nghĩa số lần ghi vật lý NAND. DB Inspector dùng chẩn đoán, lượt timing chính không attach inspector.

Đóng process ở mốc sau ACK trước local persist, sau checkpoint và trước complete response; dùng hook test công khai trong harness, không chèn wait vào Normal mặc định. Thử khôi phục và kiểm tra không gửi lại confirmed part, không tạo bản ghi/quota trùng.

Demo: bộ đếm giao dịch tăng khác nhau; mở lại ứng dụng vẫn cùng phiên, dữ liệu đúng. Chỉ nói giảm ghi DB ở tầng ứng dụng nếu chưa có số đo physical I/O.

## 11. M5 — Kết nối và retry

### 11.1. Hai chính sách

Normal dùng fixed delay dự kiến 5 giây, số attempt hữu hạn và cùng phân loại lỗi vĩnh viễn cơ bản. Optimized có ConnectivityObserver, điều phối theo network event, backoff có jitter, tôn trọng Retry-After và refresh URL hết hạn khi có bằng chứng lỗi tương ứng.

Không retry mọi lỗi vô hạn; không dựa riêng vào parse chuỗi message. Tạo kiểu lỗi có HTTP code, transport category, server problem code và retry metadata.

| Tình huống | Hành động Optimized |
|---|---|
| Không có đường kết nối phù hợp | Chờ network event; không tăng attempt vô hạn khi chưa gửi request |
| Có mạng nhưng server không tới được | Timeout có giới hạn + backoff; callback không thay thế kiểm tra server |
| 408/429/5xx tạm thời | Retry trong budget; tôn trọng server delay |
| 401 | AUTH_REQUIRED, không loop đăng nhập |
| 403 signed URL | Xác minh nguyên nhân, refresh URL có giới hạn; không coi mọi 403 đều hết hạn |
| 404/410 phiên không còn | Reconcile/fail có giải thích; không tự tạo phiên mới vô hạn |
| URI mất quyền/tệp thay đổi | REQUIRES_RESELECTION hoặc lỗi nguồn, không retry mạng |
| Cancel | Không retry |

Network callback phải unregister theo owner engine, không theo một Activity bất kỳ. Với backend LAN, không yêu cầu `VALIDATED` Internet một cách cứng nhắc khiến mạng local bị từ chối; mô tả điều kiện reachability phù hợp môi trường. Wi-Fi không tự đồng nghĩa nhanh/không tính phí.

### 11.2. Budget

Tách số attempt request khỏi thời gian chờ offline. Candidate: tối đa năm attempt/lỗi phần trong cửa sổ, backoff base 0,5–1 giây, cap 30 giây, tổng thời hạn phiên được cấu hình. Đây là tham số dự kiến cần thăm dò, không phải kết quả tối ưu.

Retry-After lớn hơn local cap: trì hoãn công việc hoặc fail/defer theo policy, không cắt nhỏ rồi gửi sớm trái chỉ dẫn server. Khi mạng vừa trở lại, gộp sự kiện để không phát cả loạt reconnect đồng thời.

### 11.3. Kịch bản

- Offline 10/30/60 giây ở mốc part đã ACK, không chỉ giữa một khoảng thời gian tùy ý.
- Backend down trong khi mạng vẫn có.
- Trả lỗi tạm thời có script tại proxy dùng chung; danh sách lỗi và seed được lưu.
- Signed URL expiry; 401/404/410; nguồn URI không mở lại được.
- Chuyển Wi-Fi/mobile chỉ khi có thiết bị/hạ tầng thật; không giả là đã đo bằng emulator LAN.

Metrics: request attempted offline, request accepted server, payload bytes theo attempt, confirmed bytes, recovery-to-reconcile, recovery-to-first-payload. Không dùng UID TX để suy chính xác redundant payload; đó là metric hỗ trợ gồm control traffic và overhead.

Demo: Normal tạo attempt theo khoảng chờ; Optimized chờ sự kiện khi offline; nối lại rồi đối soát. Nếu outage cực ngắn Normal nhanh hơn ở một lượt thì giữ kết quả đó.

## 12. M6 — Vòng đời, ownership và hủy

### 12.1. Thực thi Android

Normal được screen/ViewModel sở hữu; khi destination thật sự bị loại khỏi back stack, tác vụ bị hủy theo scope, vẫn cleanup. Optimized do execution adapter độc lập UI sở hữu, UI chỉ subscribe và gửi command.

Android API 34+ có UIDT job cho truyền dài do người dùng khởi tạo; spike lựa chọn UIDT nếu phù hợp. API 26–33 cần đường tương thích phù hợp quy định foreground work/service; WorkManager phù hợp công việc có thể trì hoãn/ngắt và recovery được thiết kế. Không triển khai hai cơ chế chạy đồng thời một transfer. Không hứa worker không bị OS giới hạn; Android 16 long-running worker chịu quota.

Kết quả spike phải ghi: API hỗ trợ, notification, permission, thời điểm schedule, stop callback, retry semantics và cách khởi tạo dependency sau process restart. Không giữ `TransferDependencies.executor` trong RAM là nguồn duy nhất.

### 12.2. Cầu nối cancellation

- Request owner giữ `Call`; cancellation hook gọi `Call.cancel()`.
- Có thể dùng OkHttp callback bridge với `suspendCancellableCoroutine`, hoặc cơ chế quản lý Call với blocking execute; phải xử lý race response/cancel và đóng response.
- Read loop kiểm tra cancellation; đóng source để thoát khi provider hỗ trợ, không giả định mọi blocking provider đọc đều ngắt tức thời.
- Coroutine `CancellationException` được truyền tiếp, không biến thành retry/failure thông thường.
- Cancel coordinator dừng producer, cancel worker, chờ cleanup có timeout; persist intent cancel; abort remote qua bước riêng có giới hạn và retry cleanup nếu server offline.
- Pause không abort; checkpoint/đối soát khi tiếp tục. Hủy local không chứng minh remote multipart đã xóa ngay.
- Dùng cleanup scope ngắn cho đóng tài nguyên/persist cần thiết; không bọc toàn bộ upload trong NonCancellable.

### 12.3. State machine

```text
QUEUED -> PREPARING -> RUNNING -> COMPLETING -> COMPLETED
                       |  |          |
                       |  +-> RETRY_WAIT / WAITING_NETWORK -> RECONCILING -> RUNNING
                       +-> PAUSING -> PAUSED -> RECONCILING
active states -> CANCELLING -> CANCELLED
recoverable startup -> AUTH_REQUIRED / REQUIRES_RESELECTION
permanent error or exhausted budget -> FAILED
```

Enum mới cần migration cho trạng thái đang có; không đổi tên state làm crash Room converter. Sau process restart, state RUNNING cũ được reconcile, không tin còn worker sống. Registry trong process cộng unique job identity và state ownership, không chỉ một mutable set.

### 12.4. Thí nghiệm

- 20 lần xoay màn hình: không nhân đôi transfer/callback; không mặc định Normal phải fail.
- Rời màn hình có clear owner: so số công việc phải làm lại và trải nghiệm quay về.
- Home/background, khóa màn hình theo kịch bản được OS hỗ trợ; đo tính liên tục và notification.
- System process death và force-stop tách riêng. Force-stop cần mở lại trước khi resume theo điều kiện hệ điều hành.
- Cancel ở khi đọc source, gửi part, retry wait và complete; kiểm tra trạng thái remote/quota cuối.
- FD, active call, callback registration và retained Activity sau nhiều vòng. Dùng Memory Profiler/heap dump ở lượt chẩn đoán, không kết luận chỉ từ một lần Force GC.

Demo: Hủy rồi quan sát byte/request và CPU dừng; quay lại từ nền không nhân đôi tác vụ; mở lại và đăng nhập resume part thiếu. Hiển thị local cancellation và remote cleanup riêng.

## 13. Backend và hạ tầng hỗ trợ tối thiểu

Giữ create/sign/list/complete/abort, single upload nếu còn phục vụ hồi quy, quota/idempotency và download ticket. Kiểm tra các field part size, ETag, size và session expiry tương thích engine mới. Chỉ sửa contract nếu thiếu thông tin phục vụ tính đúng/đối soát; ghi rõ không tính là đóng góp tối ưu server.

Test proxy/fault controller có manifest seed, lỗi, thời điểm và đối tượng; áp dụng cùng kịch bản hai APK. Không chỉnh MinIO, storage drive, Docker resource hoặc endpoint trong một cặp đo.

Nếu thử qua ADB reverse, ghi rõ đường đi và không dùng tắt Wi-Fi để khẳng định đã cắt data plane. Profile interruption phải tác động lên đúng đường request; ưu tiên LAN/emulator network cho demo mất mạng, proxy cho kịch bản xác định.

Test account/quota riêng mỗi run hoặc reset bằng cơ chế kiểm tra được. Không xóa bucket dùng chung. Dung lượng source + staging + object + logs phải được tính trước thử 5 GiB. SHA-256 được tính ngoài timed section để xác nhận đầu ra, trừ khi checksum là một phần thuật toán đang so và cả hai được tính công bằng.

## 14. Công cụ đo và hạn chế

| Đại lượng | Cách đo dự kiến | Điều không được suy ra |
|---|---|---|
| E2E time | Monotonic clock từ xác nhận bắt đầu đến complete được xác nhận | Không chỉ lấy thời gian PUT để gọi tổng thời gian |
| Prepare/first-byte | Phase trace; byte đầu tại body/HTTP event với định nghĩa cố định | Ghi vào sink chưa chắc đã tới server |
| CPU | Delta process CPU time, CPU profiler/Perfetto ở lượt riêng | Không suy ra pin; one-core equivalent có thể vượt 100% |
| Java/Kotlin heap | Runtime sampler cùng chu kỳ hai bản | Không gọi là toàn bộ RAM; sampler có thể bỏ qua đỉnh ngắn |
| PSS/native/graphics | `dumpsys meminfo` ở mốc; profiler chẩn đoán | Sampling có nhiễu và overhead |
| Cache/I/O | Byte counters ở source/staging + kích thước cache mốc/đỉnh | Không đồng nhất byte ứng dụng với NAND vật lý |
| Frame time/jank | Macrobenchmark, FrameTimingMetric, Perfetto/gfxinfo | Không gọi gfxinfo là FPS hiển thị trực tiếp |
| DB | DAO count, transaction count/time; Inspector ở lượt riêng | Không đồng nhất DAO call với fsync hoặc ghi flash |
| Network | Payload theo attempt/part + ACK, UID TX hỗ trợ, server trace | Không coi UID TX là redundant payload chính xác |
| Cancel | Monotonic t_cancel_command -> last active call ended/source closed | Không chỉ đo lúc UI đổi nhãn |
| Recovery | Network/fault restored -> reconcile/first payload | Đồng hồ host và Android cần marker đồng bộ nếu ghép timeline |
| Tính đúng | Size, SHA-256, part ACK, file record/quota | ETag multipart không mặc định là SHA-256 toàn file |

Instrumentation chung, nhẹ: counter trong hot loop, snapshot định kỳ, event tại phase/attempt/ACK. Không append file hoặc Logcat mỗi buffer. Writer telemetry có giới hạn, đếm dropped diagnostic event; không được mất event tính đúng. Flush cuối run ngoài timed section và ghi chi phí flush riêng.

Chạy đo chính không attach debugger/Inspector và không quay màn hình nếu điều đó gây nhiễu đáng kể. Video demo thu ở lượt riêng với cùng cấu hình; không lấy video thay dữ liệu thô.

## 15. Thiết kế bộ thực nghiệm

### 15.1. Tệp và dữ liệu

| Dữ liệu | Vai trò |
|---|---|
| 10 MiB | Control overhead và trường hợp tối ưu không có lợi |
| 100 MiB | Đo chức năng và smoke benchmark |
| 1 GiB | Truyền kéo dài, UI journey, khảo sát chính |
| 5 GiB | Stability và giới hạn sản phẩm; không bắt buộc quay mọi demo bằng tệp này |
| 1.000/5.000 metadata item | Áp lực UI có kiểm soát, cùng seed |
| Seekable/non-seekable URI | Kiểm tra source policy và fallback |

Nguồn tệp có seed, SHA-256 và dung lượng chính xác; ưu tiên nội dung giả ngẫu nhiên thay tệp toàn zero để tránh compression/dedup môi trường làm sai lệch. Giữ đường storage thống nhất, ghi rõ sparse/compression nếu có.

### 15.2. Network profiles dự kiến

| Profile | Thiết lập đề xuất trước pilot | Mục đích |
|---|---|---|
| N0 local controlled | LAN hoặc emulator path cố định, đo capacity | Phân tích overhead và I/O |
| N1 stable | Giới hạn uplink 20 Mbps, latency 40 ms, không chủ động gây lỗi | Truyền ổn định và UI đủ thời gian |
| N2 constrained | Uplink 5 Mbps, latency 100 ms | Backpressure và concurrency |
| N3 interrupted | N1 + outage xác định 10/30/60 giây | Retry/resume |
| N4 server fault | Có mạng, proxy trả lỗi có seed | Phân loại lỗi và backoff |

Các con số là cấu hình thiết kế, không khẳng định đã áp dụng. Kiểm chứng bandwidth/latency thực tế trước đo; ghi công cụ, chiều giới hạn, RTT hay one-way delay, và fault thực sự tác động data plane. Không chạy toàn ma trận tích Descartes vì quá lớn.

### 15.3. Bốn vòng đo

**Vòng A — tính đúng:** mọi policy chạy smoke 10/100 MiB, success/error/pause/cancel/resume; size/hash đúng trước tối ưu tiếp.

**Vòng B — pilot:** mỗi candidate một warm-up và ba lượt có đo ở ít dữ liệu phù hợp. Tìm metric nhạy, runtime hợp lý, công cụ ít gây nhiễu. Không lấy pilot làm bằng chứng xác nhận cuối.

**Vòng C — phương pháp riêng:** tối thiểu năm lượt mỗi cấu hình chính; M1–M4 ở dữ liệu và profile cần thiết; M5/M6 tối thiểu mười tình huống gián đoạn/hủy cho cấu hình được chọn. Nếu dùng percentile cao với ít mẫu thì chỉ mô tả, không tuyên bố p95 tin cậy.

**Vòng D — tích hợp:** Normal và Optimized/FULL trên 10 MiB/100 MiB/1 GiB, N1 và profile gián đoạn đã chọn; năm lượt stable và mười lượt interrupted trên kích thước đại diện. Thử 5 GiB ba lượt stability nếu đủ tài nguyên; ghi số mẫu thật.

Tối thiểu sáu phép so chính cho phương pháp riêng cộng phép so tổng. Số run cuối phải được lập trong run-catalog sau pilot, tính thời gian và duyệt trong nhóm trước khi đo xác nhận. Không thay cấu hình giữa vòng xác nhận mà không đổi experiment version.

### 15.4. Kiểm soát sai số

- Cùng thiết bị, cùng API, cùng loại build gần release, cùng compiler/R8/dependency.
- Hai APK không chạy transfer đồng thời khi đo so sánh; đóng/force-stop app còn lại theo protocol cố định trước run.
- Cùng account dataset hoặc hai account có quota/dữ liệu tương đương; server cleanup có xác nhận.
- Đảo thứ tự theo block ABBA/BAAB hoặc random seed, không đo hết Normal nóng rồi Optimized khi máy nguội.
- Ghi nhiệt độ, pin, trạng thái sạc, độ sáng, kết nối và app nền. Không tự đổi độ sáng/âm lượng hệ thống trong script demo mà không có cấu hình nhóm thống nhất.
- Cold/warm cache có định nghĩa; không trộn kết quả. Thời gian tạo cache Normal phải nằm trong E2E.
- Cùng kịch bản chạm/cuộn và thời gian đo; N3 trigger theo mốc ACK hoặc payload xác định.
- Profiler, screenshot và screen recording tách lượt timing chính nếu gây nhiễu.
- Không loại bỏ run chậm chỉ vì không đẹp. Run lỗi hạ tầng được gắn nhãn với tiêu chí định trước và lưu cùng lý do.

## 16. Schema bằng chứng và cách tính

### 16.1. Run manifest

Mỗi run có `runId`, experiment/version, app flavor, APK SHA-256, commit/source hash, config hash, device/API/ABI/RAM, backend/MinIO build, endpoint path, storage, file hash/size, network/fault seed, cache condition, warmup flag, bắt đầu/kết thúc và kết quả.

Chưa lấy được commit thì ghi lý do và source fingerprint; không tự sửa global Git config. Môi trường hiện tại từng báo dubious ownership khi đọc git status; xử lý trong bước setup theo quy định workspace, không giả đã có trạng thái Git sạch.

### 16.2. Metrics chính

```text
durationE2E = completeAcknowledged - userStartAccepted
payloadGoodputMbps = sourceBytes * 8 / durationSeconds / 1_000_000
cpuCoreEquivalent = processCpuMillis / wallMillis
relativeReduction = (normal - optimized) / normal * 100%  [normal > 0]
speedup = normalDuration / optimizedDuration
attemptedPayload = tổng byte body qua mọi attempt
redundantPayload = attemptedPayload - unique useful payload   [định nghĩa theo run/series]
cancelLatency = networkAndSourceStopped - cancelCommand
workerUtilization = activeWorkerTime / availableWorkerTime    [ghi capacity cố định/biến đổi]
```

Redundant bytes phải định nghĩa cửa sổ: một run sau resume không thể lấy full source size làm byte hữu ích của riêng run. Dùng `seriesId` gom các phiên trước/sau process death; theo dõi range/part đã truyền và acknowledged ở từng attempt. TCP retransmission không nằm trong counter payload của RequestBody.

Fail giữa chừng không tính goodput bằng toàn bộ size nguồn. Ghi `completed=false`, bytes thực, elapsed và lỗi. Nếu không truy ra metric thì để unavailable, không điền 0.

### 16.3. Cấu trúc thư mục dự kiến

```text
bq-work/
  FLUXIO_ANDROID_RESEARCH_PLAN_A_Z.md
  decisions.md
  M1-source-io.md ... M6-lifecycle.md
  implementation-map.md
  results-analysis.md
bq-results/<experiment-version>/
  protocol.json
  environment.json
  run-catalog.csv
  apk-manifest.json
  runs/<runId>/manifest.json
  runs/<runId>/metrics.json
  runs/<runId>/events.csv
  runs/<runId>/trace.perfetto-trace
  summaries/*.csv
  charts/*.png
  demo/*.mp4
```

Trace/video chỉ có cho run được chọn, không bắt buộc mọi run; manifest ghi có/không. Số liệu synthetic để kiểm tra chart có nhãn và nằm ngoài kết quả đo thật.

## 17. Tiêu chí hoàn thành và ra quyết định

### 17.1. Gate bắt buộc

- Hai APK đúng manifest, cài song song, luồng UI thực sự gọi policy tương ứng.
- Tệp hoàn tất có size/hash đúng; không duplicate file/quota; không lỗi corruption bị che.
- Không cố ý giữ request/tài nguyên vô hạn để tạo chênh lệch; cả hai có cleanup.
- Mỗi phương pháp có ít nhất một phép đo độc lập, mã triển khai và kịch bản tái chạy.
- Bằng chứng ghi đủ environment/config; không lẫn dữ liệu cũ và mới.
- Demo ba cảnh chính chạy thành công trong ít nhất ba buổi rehearsal liên tiếp trước bảo vệ.

### 17.2. Ngưỡng kỹ thuật dự kiến sau pilot

Chốt ngưỡng trước vòng xác nhận: ngân sách buffer/in-flight, progress freshness, cancel timeout, retry count/elapsed, cache quota và regression tolerance. Ví dụ khảo sát progress 250 ms có thể dùng mục tiêu hiển thị trong 500 ms ở điều kiện xác định; đó là mục tiêu thiết kế, không phải số đo hiện có. Terminal state vẫn phát ngay.

Không đặt ngưỡng 75 Mbps hoặc CPU <=50% bất kể thiết bị. Chọn ngưỡng dựa capacity và pilot, không sửa để khớp số đo cuối. Kết quả improvement phải lớn hơn nhiễu quan sát hoặc trình bày chưa đủ bằng chứng.

### 17.3. Cách kết luận từng phương pháp

- **Có lợi trong điều kiện X:** metric chính cải thiện, integrity đạt, tradeoff trong phạm vi chấp nhận đã định.
- **Có đánh đổi:** giảm UI/DB/I/O nhưng tăng thời gian hoặc RAM; nêu số liệu cả hai.
- **Chưa chứng minh lợi ích:** chênh lệch nhỏ hơn biến thiên, mẫu ít hoặc thiếu công cụ.
- **Không phù hợp:** gây regression đáng kể hoặc vi phạm tính đúng; không bật trong FULL.

Kết quả không có lợi vẫn là kết quả nghiên cứu nếu giả thuyết, phương pháp và dữ liệu rõ. Không đổi câu chuyện thành mọi kỹ thuật đều thắng.

## 18. Kế hoạch kiểm thử

### 18.1. Unit/contract tests quan trọng

- Range planner: offset/size, 5 GiB, part count và ACK mismatch.
- Source: short-read, EOF sớm, non-seekable fallback, quyền mất, cleanup.
- Scheduler: in-flight bound, không bỏ task, straggler, retry không nhân đôi ACK, cancel race.
- Progress: retry không vượt 100%, terminal không mất, đồng thời nhiều part, sample/coalesce.
- Checkpoint: migration, transaction invariant, ACK trước/sau persist, terminal state.
- Retry: 401/403/429/5xx, Retry-After, cancellation, offline không busy loop.
- Lifecycle: dependency khởi tạo lại, một owner/transfer, HTTP call bị cancel, resource close exactly once theo ownership.

### 18.2. Android integration/E2E

- Room migration trên dữ liệu thật giả lập.
- DocumentsProvider seekable/non-seekable và persisted permission.
- Hai flavor đi đúng policy, config hash khớp.
- Upload/complete/download xác minh hash; cancel/abort/cleanup/quota.
- Navigation, rotation, background, process death, force-stop/reopen/auth.
- UI benchmark trên thiết bị thật nếu có; nếu chỉ emulator thì ghi giới hạn, không tuyên bố physical performance.

Chạy test phù hợp mỗi thay đổi; không viết test chỉ kiểm tra code gọi cùng hằng số. Không chạy lại toàn bộ benchmark sau sửa tài liệu; thay đổi thuật toán/measurement thì chạy lại các phần ảnh hưởng.

## 19. Phân công một người cùng AI

AI triển khai mã, build, kiểm thử tự động, chuẩn bị bảng đo và ghi chú. Thành viên nhóm 9 chọn thiết bị trình diễn, kiểm tra trải nghiệm, đối chiếu bằng chứng, quay video và bảo vệ. Không giả định có thêm thành viên hoặc thời gian ngoài hai ngày.

## 20. Các mốc A–Z trong hai ngày

- Ngày 1 sáng (A–H) chốt đối chứng, kiểm tra môi trường, hai flavor và luồng chung. Ngày 1 chiều (I–O) tích hợp cơ chế có giới hạn. M6 ưu tiên hủy HTTP và khôi phục sau đăng nhập. Tách executor nền, UIDT và adaptive concurrency dành cho mở rộng.
- Ngày 2 sáng (P–T) kiểm tra toàn vẹn, phục hồi, thử nghiệm, sau đó đo cặp trên cùng thiết bị. Ngày 2 chiều (U–Z) phân tích dữ liệu, quay ba demo, viết kết luận và đóng gói. Các mốc là tiêu chí đích, đánh dấu rõ mục chưa kiểm chứng.

| Mốc | Thời gian | Công việc | Đầu ra / điều kiện kết thúc |
|---|---|---|---|
| A | Ngày 1 sáng | Chốt phạm vi Android, hai APK, sáu RQ, giới hạn chức năng | Scope/decision log; phân công |
| B | Ngày 1 sáng | Rà mã, call graph, dữ liệu cũ, môi trường; lưu source fingerprint | Current-state map; không lẫn code có nhưng UI chưa dùng |
| C | Ngày 1 sáng | Cập nhật OpenSpec và protocol, giải quyết B0–B4/Normal cũ | Contracts mới nhất quán; danh sách invariant |
| D | Ngày 1 sáng | Thiết lập flavor, benchmark build, nhận diện package/config | Hai APK tối thiểu cài song song, cùng build settings |
| E | Ngày 1 sáng | Khóa interface source/scheduler/progress/store/retry/executor | Architecture map; fixture contract tests |
| F | Ngày 1 sáng | Hợp nhất engine với UI, chuẩn hóa state/progress | UI dùng một engine qua policy; hash tệp smoke đúng |
| G | Ngày 1 sáng | Xây Normal phổ thông hoàn chỉnh và instrumentation chung | Normal truyền/hủy/phục hồi theo capability công bố; không giả lag |
| H | Ngày 1 sáng | Chạy preflight hạ tầng, tài nguyên, lỗi, đo overhead telemetry | Environment manifest và smoke catalog |
| I | Ngày 1 chiều | M1 source capability, direct/staging/fallback, buffer | Source tests, demo staging/direct lần đầu |
| J | Ngày 1 chiều | M2 sequential/batch/worker queue và budgets | Scheduler tests, trace worker |
| K | Ngày 1 chiều | M3 progress/state, notification và UI journey | Progress đúng, UI benchmark chạy được |
| L | Ngày 1 chiều | M4 Room migration, ACK/checkpoint policies | Recovery invariant và DB counters |
| M | Ngày 1 chiều | M5 callback, typed errors, retry budget | Offline/server-fault tests, retry timeline |
| N | Ngày 1 chiều | M6 cancellation, executor adapter và auth/restart | Cancel E2E, navigation/background evidence |
| O | Ngày 1 chiều | Tích hợp sáu policy, reference/full config, resolve race | Hai APK feature complete; config manifest đúng |
| P | Ngày 2 sáng | Gate correctness và rehearsal thô ba demo | Không corruption/duplicate; lỗi blocker đóng |
| Q | Ngày 2 sáng | Pilot, khảo sát candidates nhỏ, kiểm tra công cụ | Chọn metric/config; run-catalog xác nhận được khóa |
| R | Ngày 2 sáng | Thực nghiệm M1–M3 với thứ tự đối chứng | Raw results, trace đại diện, checklist đủ mẫu |
| S | Ngày 2 sáng | Thực nghiệm M4–M6 và fault/recovery | Raw results, correctness, fault manifest |
| T | Ngày 2 sáng | So Normal vs FULL, regression download, stability lớn | Integrated results, hash và quota verification |
| U | Ngày 2 chiều | Phân tích thống kê, kiểm tra confound, điều kiện không có lợi | Summary/plots, kết luận từng RQ |
| V | Ngày 2 chiều | Thí nghiệm bổ sung cho câu hỏi còn thiếu, không chạy lại tùy ý | Evidence gap list đóng hoặc ghi limitation |
| W | Ngày 2 chiều | Viết báo cáo từ kết quả và implementation map | Draft hoàn chỉnh, không số liệu minh họa lẫn thật |
| X | Ngày 2 chiều | Slide, video, demo script, bảng phản biện | Slide gọn, link bằng chứng, APK cố định |
| Y | Ngày 2 chiều | Ba lần rehearsal, test máy thuyết trình, phương án offline | Demo ổn định và video dự phòng |
| Z | Ngày 2 chiều | Đóng gói, rà nguồn/số liệu, bàn giao | Hai APK + report + slides + evidence manifest |

Nếu thiếu thời gian: giữ đủ sáu RQ nhưng giảm candidate theo pilot, không cắt correctness và measurement. Bỏ adaptive concurrency trước, rồi bỏ profile mở rộng; không thay sáu kết quả bằng sáu tên kỹ thuật chưa đo. Nếu chưa có điện thoại thật, công bố emulator-only và lập kế hoạch bổ sung, không giả hoàn tất đo physical.

## 21. Checklist theo giai đoạn

### Trước viết code

- [ ] Chốt baseline là phổ thông được xây cho nghiên cứu.
- [ ] Cập nhật đặc tả cũ và tên mode/preset.
- [ ] Xác định thiết bị, API, nguồn URI và đường mạng.
- [ ] Khóa scope, six RQ, interface và phân công.
- [ ] Có source fingerprint; bảo toàn dữ liệu thử và mã hiện tại.

### Trước đo

- [ ] Hai APK đủ tính năng, cùng loại build và telemetry.
- [ ] Source/target hash, quota, cleanup đúng.
- [ ] Fault controller tác động đúng data plane.
- [ ] Run-catalog có warm-up, số lượt, thứ tự và seed.
- [ ] Metric định nghĩa rõ; công cụ không chặn hot path.
- [ ] Candidate được chọn từ pilot, không từ run xác nhận đẹp nhất.

### Trước báo cáo

- [ ] Mỗi RQ liên kết code -> test -> runId -> chart -> kết luận.
- [ ] Có before/after của sáu nội dung và bản FULL.
- [ ] Có limitation, regression và các trường hợp không thắng.
- [ ] Runtime không so debug với release; R8 không là biến ẩn.
- [ ] Không gọi heap là RAM toàn bộ, không gọi UID TX là payload.
- [ ] Không gọi auto resume sau mở lại là chạy xuyên force-stop.

### Trước bảo vệ

- [ ] Hai APK, APK hash và dữ liệu demo đã cố định.
- [ ] Backend/MinIO healthy, disk/quota đủ, account riêng.
- [ ] Có kịch bản thao tác, thời lượng và reset đã thử.
- [ ] Có video và chart dự phòng từ run thật.
- [ ] Mỗi thành viên bảo vệ được phương pháp và đánh đổi.

## 22. Kịch bản demo bảo vệ

### 22.1. Demo 1 — Chuẩn bị tệp và sử dụng tài nguyên, 2–3 phút

Chọn tệp local đủ lớn, cùng network profile. Normal staging rồi gửi; Optimized direct stream. Hiển thị phase, cache bytes, CPU/heap và thời gian bắt đầu. Timeline lịch worker có thể trình bày bằng trace của lượt chuẩn thay vì chờ tệp truyền hết trên sân khấu.

Thông điệp: loại bỏ bản sao trung gian giảm chi phí chuẩn bị; không nói cứ direct là nhanh hơn mọi provider.

### 22.2. Demo 2 — UI và lưu trạng thái khi upload, 2–3 phút

Tệp đang truyền, chạy cùng thao tác cuộn/chuyển tab. Hiển thị progress update/sec, DB writes và frame time. Sau đó đưa chart M3 riêng và M4 riêng để chứng minh hai nguyên nhân không bị gộp.

Thông điệp: pipeline số liệu không cần ép UI/DB chạy theo từng buffer.

### 22.3. Demo 3 — Offline, phục hồi và hủy, 3–4 phút

Ngắt data plane bằng cơ chế đã xác minh. Hiển thị attempts và state. Khôi phục, đối soát part, tiếp tục. Bấm Hủy và quan sát active call/byte dừng; remote cleanup có trạng thái riêng. Navigation/background có thể demo ngắn thêm nếu còn thời gian.

Thông điệp: giảm công việc vô ích, phục hồi theo xác nhận và kết thúc tài nguyên đúng vòng đời.

### 22.4. Trình diễn M2 và M6 chi tiết bằng bằng chứng

Timeline worker và lifecycle trace nên có sẵn để trả lời phản biện. Video quay hai lượt không được dựng thành chạy đồng thời nếu không chạy đồng thời; ghi cấu hình và runId. Không mô tả dữ liệu overlay tổng hợp là số đo live.

## 23. Báo cáo và slide

### 23.1. Bố cục báo cáo

1. Bối cảnh, vấn đề Android, mục tiêu và phạm vi Fluxio.
2. Hiện trạng, kiến trúc hai bản và mô hình tài nguyên.
3. Cơ sở lý thuyết: SAF/I/O/memory, coroutine/scheduler, Compose state, Room/checkpoint, connectivity/retry, lifecycle/cancellation.
4. Sáu phương pháp: cùng cấu trúc bài toán -> giả thuyết -> phương án -> code -> đánh đổi.
5. Thiết kế thực nghiệm: môi trường, dữ liệu, biến, baseline, số mẫu, công cụ và hạn chế.
6. Kết quả từng phương pháp và bản FULL; ảnh/trace có chú thích.
7. Thảo luận: confound, trường hợp không có lợi, tính khái quát và giới hạn.
8. Kết luận và phát triển tiếp theo.
9. Phụ lục: config, run-catalog, implementation map, lệnh chạy, source/APK hash.

### 23.2. Mẫu một mục phương pháp

Mã RQ; màn hình/hành trình; biểu hiện baseline; trace gốc; giải thích cơ chế; ít nhất hai phương án và lý do chọn; tệp/lớp thực thi; sơ đồ/giả mã; invariant; cấu hình; phép thử; bảng trước/sau; tradeoff; điều kiện không có lợi; link runId và kết luận.

### 23.3. Slide dự kiến 16–20 trang

1–2: bài toán/phạm vi Android. 3: hiện trạng và hai APK. 4: architecture + six RQ. 5: protocol. 6–11: sáu phương pháp và bằng chứng. 12–14: demo/tổng hợp. 15–16: đánh đổi, giới hạn, đóng góp. Phụ lục về worker timeline, source fallback, cancellation race và raw results cho phản biện.

Không nhồi mọi API vào slide. Mỗi phương pháp phải có một bằng chứng nhìn được và một con số có nguồn sau khi đã đo.

## 24. Rủi ro và phương án xử lý

| Rủi ro | Xử lý |
|---|---|
| Multipart không nhanh hơn | Phân tích bandwidth/overhead; giữ kết quả; chọn cấu hình nhẹ hơn khi hợp lý |
| Normal quá kém do UI và DB cộng dồn | Đo tách policy, không quy mọi lợi ích cho một kỹ thuật; báo cả queue/backpressure |
| Sáu phương pháp tương tác | Ablation cùng binary; thay từng policy; báo interaction thay vì cộng phần trăm |
| Provider không seek | Fallback staging có quota, phép thử nguồn riêng |
| Android hạn chế nền | Version-aware executor, notification/permission, không hứa xuyên force-stop |
| Auth mất sau process death | AUTH_REQUIRED rồi resume, không âm thầm thêm lưu credential |
| Cache/MinIO hết disk | Preflight dung lượng, cleanup scoped, ghi failure đúng |
| Profiler làm chậm | Lượt đo chính và lượt chẩn đoán riêng, telemetry chung |
| Chỉ có emulator | Kết luận giới hạn host/API đó, không claim pin/radio/thermal |
| Spec và code lệch | Implementation map, contract tests, cập nhật tiến độ theo bằng chứng |
| Không đủ thời gian | Thu hẹp candidates/profile, giữ six questions và gate tính đúng |
| Demo mạng không ổn định | Profile/fault có kiểm soát, video run thật dự phòng |

## 25. Nguồn tham khảo để triển khai

Các trang được đối chiếu khi lập kế hoạch; kiểm tra lại điều kiện API và phiên bản thư viện khi viết mã. Không dùng con số ví dụ trong tài liệu làm số đo Fluxio.

- Android Storage Access Framework: https://developer.android.com/training/data-storage/shared/documents-files
- Android memory overview: https://developer.android.com/topic/performance/memory-overview
- Android threading: https://developer.android.com/topic/performance/threads
- Compose performance codelab: https://developer.android.com/codelabs/jetpack-compose-performance
- Compose best practices: https://developer.android.com/develop/ui/compose/performance/bestpractices
- Macrobenchmark setup: https://developer.android.com/topic/performance/benchmarking/macrobenchmark-overview
- Macrobenchmark metrics: https://developer.android.com/topic/performance/benchmarking/macrobenchmark-metrics
- SQLite performance: https://developer.android.com/topic/performance/sqlite-performance-best-practices
- Connectivity callbacks: https://developer.android.com/develop/connectivity/network-ops/reading-network-state
- Data transfer execution options: https://developer.android.com/develop/background-work/background-tasks/data-transfer-options
- User-initiated data transfer, API 34+: https://developer.android.com/develop/background-work/background-tasks/uidt
- Long-running WorkManager và quota: https://developer.android.com/develop/background-work/background-tasks/persistent/how-to/long-running
- Kotlin cancellation: https://kotlinlang.org/docs/cancellation-and-timeouts.html

Nguồn nội bộ đã đọc: `README.md`; active change `openspec/changes/optimize-transfer-performance/`; các tệp Android/backend nêu ở mục 3; `docs/testing/results/2026-11-29-multipart-recovery.md`; `benchmark-logs/20261203-sizes-repeat2/`; báo cáo và slide nhóm 7 do người dùng cung cấp.

## 26. Việc bắt đầu ngay khi triển khai

1. Chốt scope/decision log và cập nhật protocol cũ theo hai APK.
2. Lập call graph từ nút Upload tới HTTP/Room; xác nhận những engine hiện chưa đi vào UI.
3. Tạo hai flavor và chung instrumentation, không bắt đầu bằng thêm thuật toán phức tạp.
4. Hoàn thiện Normal phổ thông và integrity smoke; nối engine/policy chung.
5. Triển khai M1–M6 theo dependency, mỗi phần có phép so độc lập ngay khi hoàn thành.
6. Pilot rồi mới khóa default, ngưỡng và run-catalog xác nhận.

Đề tài hoàn thành khi nhóm có thể chỉ ra trong Android: chi phí phát sinh ở đâu, phương pháp thay đổi cơ chế nào, mã nguồn nào thực sự chạy, thực nghiệm chứng minh lợi ích gì và điều kiện nào không có lợi. Hai APK và demo là phương tiện trình bày các bằng chứng đó.
