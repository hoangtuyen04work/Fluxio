# Kịch bản thuyết trình Fluxio

Tài liệu này đi theo đúng thứ tự **16 slide** trong `Fluxio-toi-uu-upload-Android.pptx`. Phần “Có thể nói” là lời dẫn để học và diễn đạt bằng lời của mình. Khi trình bày, nên nhìn khán giả, chỉ vào số liệu đang nói đến và không đọc nguyên văn bảng trên slide.

**Cập nhật:** Download resume đã được nối vào nút Download và đã thử trên emulator. Slide 7 và 16 hiện phản ánh trạng thái triển khai này.

## Ý chính cần nhớ trước khi trình bày

- Bài toán là truyền tệp lớn trong ứng dụng Android khi bộ nhớ có hạn và kết nối có thể gián đoạn.
- `NORMAL` gửi cả tệp bằng một PUT, nhưng **vẫn đọc theo luồng với buffer 64 KiB**. Đây là baseline công bằng hơn cách nạp toàn bộ tệp vào RAM.
- `OPTIMIZED` cũng streaming, chia tệp thành part 32 MiB và gửi tối đa 4 part đồng thời. Nó lưu phiên, hỏi server part nào đã có rồi chỉ gửi phần còn thiếu.
- Số liệu hiện có cho thấy median CPU process của `OPTIMIZED` thấp hơn trong cả 5 nhóm kích thước. Thời gian hoàn thành **không luôn thấp hơn**. Java heap của `OPTIMIZED` **không luôn thấp hơn** `NORMAL`.
- Đây là các lượt đo lịch sử trên emulator, khác thời điểm, có thể khác tải mạng và bản APK. Số lượt giữa hai chế độ không đều. Không dùng chúng để khẳng định hiệu năng tổng quát trên mọi thiết bị.
- Download Range và resume đã được nối vào nút Download. Test thực tế đã xác nhận tiếp tục sau force-stop và sau mất mạng với file 100 MiB; SHA-256 cuối khớp tệp nguồn. Chưa có phép đo hiệu năng download để so sánh.

## Slide 1 — Tối ưu truyền tệp lớn trên Android

**Có thể nói:** “Em trình bày dự án Fluxio trong môn Tối ưu phần mềm di động. Bài toán của nhóm là truyền tệp lớn trên Android mà vẫn kiểm soát tài nguyên và có khả năng tiếp tục sau gián đoạn. Phần trình bày sẽ đi từ cách triển khai, môi trường thử nghiệm đến kết quả đo `NORMAL` và `OPTIMIZED`.”

**Cần hiểu:** “Tối ưu” ở đây gồm cách dùng CPU, bộ nhớ và khả năng hoàn thành khi có sự cố. Không đồng nghĩa mọi lượt tải lên đều nhanh hơn.

## Slide 2 — Bài toán và mục tiêu

**Có thể nói:** “Nếu đọc toàn bộ tệp lớn vào RAM trước khi gửi, bộ nhớ sẽ tăng theo kích thước tệp. Nếu kết nối đứt giữa một request upload duy nhất, người dùng phải gửi lại từ đầu. Vì vậy chúng em dùng streaming với buffer cố định, chia tệp thành các part và lưu trạng thái để tiếp tục.”

**Cần hiểu:** Android có thể dừng tiến trình hoặc mạng có thể lỗi giữa chừng. Thiết kế phải giữ đủ thông tin để khởi động lại công việc mà không phụ thuộc vào bộ nhớ của tiến trình cũ.

## Slide 3 — Hai chế độ upload

**Có thể nói:** “`NORMAL` là một request PUT cho cả tệp. Nó vẫn streaming với buffer 64 KiB, nên không phải ví dụ nạp hết tệp vào RAM. Khi request này lỗi, bản hiện tại phải bắt đầu upload mới. `OPTIMIZED` chia tệp thành các part 32 MiB, gửi tối đa bốn part cùng lúc và có thể tiếp tục các part còn thiếu sau gián đoạn.”

**Cần hiểu:** Bốn luồng không đồng nghĩa nhanh gấp bốn. Chúng cùng dùng đường truyền của emulator, host, MinIO và CPU. Multipart còn thêm bước tạo phiên, xin URL, đối soát và hoàn tất. Ở tệp nhỏ, chi phí điều khiển này có thể chiếm tỷ lệ lớn.

## Slide 4 — Kiến trúc truyền dữ liệu

**Có thể nói:** “Android gọi backend để xác thực, tạo phiên upload, xin presigned URL và hoàn tất phiên. Nội dung tệp được gửi thẳng từ Android tới MinIO theo URL đó. Backend quản lý metadata và trạng thái trong PostgreSQL, chứ không nhận rồi chuyển tiếp toàn bộ nội dung tệp.”

**Cần hiểu:** Đây là phân tách *control plane* và *data plane*. Backend điều khiển quyền và trạng thái; MinIO nhận các byte của tệp. Khi backend tạm dừng, part đã được MinIO xác nhận vẫn có thể được tìm lại sau khi backend và dữ liệu phiên hồi phục.

## Slide 5 — Công nghệ sử dụng

**Có thể nói:** “Phía Android sử dụng Kotlin, Coroutine để xử lý công việc bất đồng bộ và OkHttp để gửi request. Backend dùng Java 21 với Spring Boot 4. PostgreSQL lưu trạng thái và MinIO lưu tệp. PostgreSQL và MinIO chạy trong Docker Compose, còn backend chạy trên máy host để tiện thử nghiệm và debug.”

**Cần hiểu:** Công nghệ là phương tiện cho thiết kế. Điểm nghiên cứu cần nhấn mạnh là buffer có giới hạn, part có trạng thái riêng và khả năng đối soát khi tiếp tục.

## Slide 6 — Kỹ thuật đã triển khai

**Có thể nói:** “Thứ nhất, streaming đọc từng khối 64 KiB thay vì giữ toàn tệp trong heap. Thứ hai, chunking xác định offset và độ dài của mỗi part, hiện cấu hình 32 MiB. Thứ ba, Coroutine cho phép các part chạy bất đồng bộ, còn Semaphore giới hạn tối đa bốn part hoạt động cùng lúc. Giới hạn này giúp tránh tạo vô số request và buffer.”

**Cần hiểu:** Part 32 MiB **không** có nghĩa Android tạo một mảng RAM 32 MiB cho part. Mỗi part được đọc theo luồng bằng buffer nhỏ. Với bốn part, bộ nhớ còn có chi phí của network stack, coroutine và ứng dụng; không thể suy tổng RAM chỉ bằng `4 × 64 KiB`.

## Slide 7 — Phần 3: Download Range và resume

**Có thể nói:** “Ngoài upload, nhóm có engine download dùng HTTP Range. Khi đã lưu được một phần, engine yêu cầu tiếp từ offset đó. Trước khi nối dữ liệu, nó kiểm tra object version và kích thước. Nếu tệp nguồn đã đổi, nó đặt lại và tải từ đầu để tránh ghép byte của hai phiên bản. Unit test đã kiểm tra resume, thay đổi version và cancel.”

**Cập nhật triển khai:** “Nút Download hiện đã dùng engine resume. Khi app bị force-stop hoặc mạng mất giữa chừng, app giữ URI đích và phần dữ liệu đã ghi. Sau khi mở và đăng nhập lại, hoặc khi mạng trở lại, app xin ticket mới rồi tiếp tục từ byte offset còn thiếu. Hai lượt thử với file 100 MiB đều hoàn tất và SHA-256 khớp tệp nguồn. Chúng em chưa đo so sánh hiệu năng download.”

**Chú ý khi trình bày:** Hai lượt E2E chứng minh hoàn tất đúng dữ liệu sau gián đoạn; chưa đo lợi ích về thời gian hoặc lượng byte mạng tiết kiệm được.

## Slide 8 — Môi trường và chỉ số đo

**Có thể nói:** “Ứng dụng ghi một dòng CSV sau mỗi lượt upload: thời gian toàn lượt, CPU process, peak Java heap và trạng thái thành công hoặc thất bại. Trace riêng ghi các bước như gửi part, lỗi, đối soát và hoàn tất. Các biểu đồ sau chỉ dùng những lượt `SUCCESS`.”

**Cách giải thích chỉ số:**

- **Thời gian toàn lượt:** thời gian thực từ lúc bắt đầu đến khi hoàn tất. Nó gồm cả request điều khiển, chờ mạng và xử lý phía client.
- **CPU process:** tổng thời gian CPU mà tiến trình Android dùng trong lượt đó, tính bằng giây. Đây không phải phần trăm CPU.
- **Peak Java heap:** giá trị heap Java cao nhất trong các lần lấy mẫu. Nó không phải tổng RAM hoặc RSS của tiến trình.
- **Median:** giá trị giữa sau khi sắp xếp; với số lượt chẵn, lấy trung bình hai giá trị giữa. Median không sửa được sai lệch do điều kiện thử khác nhau.

## Slide 9 — Cấu hình máy ảo để đo

**Có thể nói:** “Các lượt thử dùng Android Emulator `Medium_Phone`, Android API 37, kiến trúc x86_64, bốn lõi CPU ảo và RAM cấu hình 4096 MiB. Màn hình là 1080 × 2400 ở 420 dpi. Backend chạy trên host, PostgreSQL và MinIO trong Docker. Android truy cập host qua địa chỉ emulator `10.0.2.2`.”

**Cần hiểu:** Đây là **cấu hình AVD**, không phải cấu hình một điện thoại vật lý. Emulator chia sẻ tài nguyên với máy host. Điều kiện mạng và tải hệ thống của các lượt đo lịch sử chưa được khóa giống nhau, nên không thể quy toàn bộ chênh lệch thời gian cho thuật toán upload.

## Slide 10 — Số đo theo 5 kích thước tệp

**Có thể nói:** “Bảng tổng hợp năm nhóm tệp: 10, 50, 100, 500 MiB và tệp 1.358.121.652 byte, khoảng 1,3 GB. Mỗi ô ghi số lượt thành công `n`, median thời gian, median CPU process và median peak Java heap. Số mẫu rất khác nhau: 10 MiB có 3 lượt `NORMAL` nhưng 1 lượt `OPTIMIZED`; 100 MiB có 5 và 13 lượt; tệp lớn nhất chỉ có 1 lượt mỗi chế độ. Vì vậy bảng cho thấy các quan sát hiện có, chưa phải một thí nghiệm đối chứng đủ mạnh.”

**Số cần nắm:**

| Tệp | `NORMAL`: n; thời gian; CPU; heap | `OPTIMIZED`: n; thời gian; CPU; heap |
|---|---|---|
| 10 MiB | 3; 10,4 s; 3,0 s; 7,2 MiB | 1; 10,0 s; 2,7 s; 8,5 MiB |
| 50 MiB | 2; 50,4 s; 37,9 s; 63,2 MiB | 1; 43,5 s; 7,7 s; 8,6 MiB |
| 100 MiB | 5; 42,7 s; 22,8 s; 7,5 MiB | 13; 71,9 s; 15,5 s; 9,2 MiB |
| 500 MiB | 2; 262,5 s; 109,9 s; 8,6 MiB | 6; 382,3 s; 44,0 s; 9,4 MiB |
| ~1,3 GB | 1; 942,3 s; 221,3 s; 10,9 MiB | 1; 519,4 s; 129,3 s; 12,8 MiB |

**Lưu ý đặc biệt:** Median heap 50 MiB `NORMAL` là 63,2 MiB vì hai lượt rất khác nhau: một lượt bản cũ khoảng 119,3 MiB, lượt sau khoảng 7,1 MiB. Không dùng con số 63,2 MiB để tuyên bố `OPTIMIZED` chắc chắn tiết kiệm RAM hơn.

## Slide 11 — Thời gian của tệp 10–100 MiB

**Có thể nói:** “Ở 10 MiB, thời gian median gần bằng nhau, 10,4 giây và 10,0 giây. Ở 50 MiB, số liệu hiện có là 50,4 và 43,5 giây, nhưng `OPTIMIZED` mới có một lượt. Đến 100 MiB, median `OPTIMIZED` là 71,9 giây, dài hơn `NORMAL` 42,7 giây. Một số lượt `OPTIMIZED` 100 MiB còn gặp mạng chậm, mất hơn 400 giây. Kết quả nhắc rằng nhiều part chạy đồng thời không bảo đảm thời gian ngắn hơn trên emulator.”

**Cách diễn giải:** Không nói “`OPTIMIZED` nhanh hơn ở file nhỏ”. Dữ liệu 10–50 MiB quá ít và bản `NORMAL` cũ có một số lượt rất khác bản sau.

## Slide 12 — Thời gian của tệp 500 MiB–1,3 GB

**Có thể nói:** “Ở 500 MiB, median thời gian là khoảng 262,5 giây cho `NORMAL` và 382,3 giây cho `OPTIMIZED`; trong nhóm này multipart chậm hơn. Với tệp khoảng 1,3 GB, một lượt `OPTIMIZED` hoàn thành sau 519,4 giây, còn một lượt `NORMAL` là 942,3 giây. Đây chỉ là một cặp, nên không thể kết luận file lớn luôn được tăng tốc. Điều chắc chắn từ log là cả hai chế độ đã hoàn tất tệp kích thước này.”

**Cần hiểu:** Median 500 MiB `NORMAL` được tính từ hai lượt 161,1 và 363,9 giây, thể hiện biến động rất lớn. Bất kỳ phần trăm tăng tốc nào dựa trên số liệu này đều dễ gây hiểu nhầm.

## Slide 13 — CPU process theo kích thước tệp

**Có thể nói:** “Trong cả năm nhóm kích thước, median CPU process của các lượt `OPTIMIZED` thấp hơn `NORMAL`. Chênh lệch rõ hơn ở nhóm 100 MiB trở lên: 100 MiB là 22,8 so với 15,5 giây; 500 MiB là 109,9 so với 44,0 giây; tệp khoảng 1,3 GB là 221,3 so với 129,3 giây. Đây là tín hiệu có lợi cho mục tiêu dùng CPU, nhưng vì các lượt chưa được ghép cặp và chuẩn hóa môi trường, em trình bày như xu hướng trong log, không như mức cải thiện đã được xác nhận.”

**Cần hiểu:** Mỗi cặp bar trên slide dùng thang riêng để so sánh trong cùng một kích thước. Không so độ dài bar giữa hàng 10 MiB và hàng 1,3 GB; hãy đọc con số bên phải.

## Slide 14 — Java heap theo kích thước tệp

**Có thể nói:** “`OPTIMIZED` đã hoàn thành tệp khoảng 1,3 GB với peak Java heap đo được 12,8 MiB. Điều này phù hợp với cách đọc theo luồng và buffer có giới hạn. Tuy nhiên, so với `NORMAL`, heap của `OPTIMIZED` cao hơn ở nhiều nhóm: 100 MiB là 9,2 so với 7,5 MiB; 500 MiB là 9,4 so với 8,6 MiB. Mục tiêu em có thể chứng minh là khả năng xử lý tệp lớn với heap được kiểm soát, **không phải** giảm RAM so với `NORMAL`.”

**Cần hiểu:** 50 MiB `NORMAL` có lượt bản cũ heap cao bất thường; không chọn riêng điểm này để quảng bá lợi ích. Java heap không bao gồm toàn bộ bộ nhớ native, network stack và bộ nhớ hệ thống dành cho ứng dụng.

## Slide 15 — Tiếp tục sau gián đoạn

**Có thể nói:** “Khi bắt đầu multipart, app lưu `uploadId`, URI nguồn và cấu hình part. Khi cần tiếp tục, app gọi API lấy danh sách part server đã xác nhận, đối chiếu rồi chỉ xin URL và gửi các part còn thiếu. Khi lỗi kết nối hoặc lỗi HTTP 5xx tạm thời, app chờ rồi thử đối soát lại. Cơ chế này giúp không gửi lại toàn bộ tệp nếu phiên và dữ liệu còn nguyên.”

**Giới hạn:** HTTP 401 cần đăng nhập lại. Nếu phiên upload hoặc object multipart đã hết hạn hoặc bị xóa, không thể tiếp tục phiên cũ. Sau khi app bị đóng, người dùng phải mở lại và đăng nhập để app tự tiếp tục. Không nói “phục hồi trước mọi sự cố”.

## Slide 16 — Kết luận và giới hạn

**Có thể nói:** “Dự án đã triển khai streaming, chia part, bất đồng bộ có giới hạn và cơ chế tiếp tục upload. Download Range đã được nối vào giao diện; bài thử force-stop và mất mạng với file 100 MiB đều hoàn tất đúng dữ liệu. Về hiệu năng upload, median CPU của `OPTIMIZED` thấp hơn trong các nhóm đã đo, còn thời gian và heap không có lợi thế nhất quán. Bước tiếp theo là đo các cặp `NORMAL` và `OPTIMIZED` trong cùng điều kiện, lặp đủ số lần và đo hiệu năng download.”

## Câu hỏi có thể gặp khi bảo vệ

**Vì sao bốn luồng không nhanh gấp bốn?** Vì bốn luồng vẫn dùng chung băng thông và các tài nguyên của emulator, host và MinIO. Multipart còn có request điều khiển và công việc đối soát. Thêm concurrency chỉ giúp khi có phần thời gian chờ có thể chồng lấp và đường truyền còn dư dung lượng.

**Tại sao `NORMAL` cũng chỉ dùng ít heap ở tệp lớn?** Bản `NORMAL` hiện tại cũng dùng streaming 64 KiB. Nó là baseline của *single PUT so với multipart/resume*, không phải baseline “nạp toàn bộ tệp vào RAM”. Vì vậy không có cơ sở nói multipart luôn giảm RAM so với single PUT streaming.

**Peak heap có phải RAM ứng dụng?** Không. Đây chỉ là Java heap được lấy mẫu trong lúc upload. Muốn đánh giá tổng RAM cần thêm RSS/PSS hoặc công cụ profiling tương ứng.

**Số liệu đã chứng minh `OPTIMIZED` tối ưu hơn chưa?** Đã có bằng chứng về chức năng xử lý tệp lớn và tiếp tục các part còn thiếu. CPU process có xu hướng thấp hơn trong log. Chưa đủ phép đo cùng điều kiện và số lần lặp để khẳng định thời gian hoặc CPU luôn tốt hơn trên mọi máy.

**Vì sao tệp 50 MiB `NORMAL` có median heap cao?** Chỉ có hai lượt thành công, một lượt bản cũ khoảng 119,3 MiB và một lượt sau khoảng 7,1 MiB. Median của hai số là 63,2 MiB, nhưng nó không đại diện tốt cho phiên bản hiện tại.

**Download resume đã dùng được trên giao diện chưa?** Có. Nút Download hiện gọi engine Range. Trên emulator, file 100 MiB hoàn tất sau khi app bị force-stop và sau khi mạng bị ngắt; cả hai file đầu ra có SHA-256 khớp tệp nguồn. Chưa có số đo lợi ích về thời gian, CPU hoặc lượng byte truyền lại.

**Nếu backend hoặc mạng lỗi thì dữ liệu part đã gửi có mất không?** Part đã được MinIO xác nhận có thể được tìm lại qua API đối soát, miễn phiên upload và dữ liệu hạ tầng còn nguyên. App không mặc định gửi lại mọi part; nó dựa vào danh sách server xác nhận.

## Nguồn đối chiếu trong dự án

- `benchmark-logs/upload-performance.csv`: thời gian, CPU process, peak Java heap, trạng thái các lượt upload.
- `benchmark-logs/upload-trace.csv`: các bước upload part, lỗi, đối soát và hoàn tất.
- `Fluxio-Android/app/src/main/java/com/example/fluxio/FluxioClient.kt`: luồng UI hiện tại của upload và download.
- `Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/download/`: download engine, HTTP Range và unit test liên quan.
- `openspec/changes/optimize-transfer-performance/team-work-packages.md`: phạm vi bốn phần nghiên cứu.
- `docs/testing/results/2026-11-29-resumable-download.md`: kết quả thử download sau force-stop và ngắt mạng.

**Quy tắc khi trả lời:** Nêu kết quả quan sát được trước, sau đó nói rõ điều kiện đo và giới hạn. Đừng biến một lượt đo hoặc một hành vi mới có unit test thành khẳng định tổng quát.
