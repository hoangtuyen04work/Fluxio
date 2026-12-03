# Kịch bản thuyết trình Fluxio

Tài liệu này đi theo đúng thứ tự **16 slide** trong `Fluxio-toi-uu-upload-Android.pptx`. Phần “Có thể nói” là lời dẫn để học và diễn đạt bằng lời của mình. Khi trình bày, nên nhìn khán giả, chỉ vào số liệu đang nói đến và không đọc nguyên văn bảng trên slide.

**Cập nhật ngày 01/12/2026.** Bảng và biểu đồ dùng bộ 50 lượt ghép cặp qua ADB ngày 30/11. Phần CPU và Java heap trong lời đọc đã được đối chiếu với log và cách đo trong AppDiagnostics.kt.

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

Để có điểm đối chiếu, giao diện cho chọn hai chế độ. Chế độ NORMAL gửi cả tệp bằng một request PUT và đọc tệp theo luồng với buffer 64 KiB. Nếu request bị lỗi, người dùng bắt đầu một lượt upload mới.

Chế độ OPTIMIZED cũng đọc theo luồng, nhưng chia tệp thành nhiều part và gửi tối đa bốn part đồng thời. Backend tính kích thước part theo dung lượng tệp, tối đa 32 MiB. Chẳng hạn, tệp 100 MiB được chia đều thành bốn part 25 MiB. Sau gián đoạn, ứng dụng lấy danh sách part được server xác nhận và gửi tiếp phần còn thiếu. Bốn part cùng hoạt động vẫn chia sẻ băng thông và tài nguyên của emulator, host và MinIO.

## Slide 4 — Kiến trúc truyền dữ liệu

**Có thể nói:** “Android gọi backend để xác thực, tạo phiên upload, xin presigned URL và hoàn tất phiên. Nội dung tệp được gửi thẳng từ Android tới MinIO theo URL đó. Backend quản lý metadata và trạng thái trong PostgreSQL, chứ không nhận rồi chuyển tiếp toàn bộ nội dung tệp.”

**Cần hiểu:** Đây là phân tách *control plane* và *data plane*. Backend điều khiển quyền và trạng thái; MinIO nhận các byte của tệp. Khi backend tạm dừng, part đã được MinIO xác nhận vẫn có thể được tìm lại sau khi backend và dữ liệu phiên hồi phục.

## Slide 5 — Công nghệ sử dụng

**Có thể nói:** “Phía Android sử dụng Kotlin, Coroutine để xử lý công việc bất đồng bộ và OkHttp để gửi request. Backend dùng Java 21 với Spring Boot 4. PostgreSQL lưu trạng thái và MinIO lưu tệp. PostgreSQL và MinIO chạy trong Docker Compose, còn backend chạy trên máy host để tiện thử nghiệm và debug.”

**Cần hiểu:** Công nghệ là phương tiện cho thiết kế. Điểm nghiên cứu cần nhấn mạnh là buffer có giới hạn, part có trạng thái riêng và khả năng đối soát khi tiếp tục.

## Slide 6 — Kỹ thuật đã triển khai

Kỹ thuật đầu tiên là streaming. Ứng dụng mở nguồn dữ liệu và đọc dần bằng buffer 64 KiB. Kỹ thuật thứ hai là chunking. Backend tính kích thước part theo tệp, dùng tối thiểu 5 MiB cho part chưa phải part cuối và tối đa 32 MiB trong cấu hình hiện tại. Tệp 100 MiB có bốn part 25 MiB. Android tính offset và độ dài của từng part rồi đọc và gửi qua buffer nhỏ, nên kích thước part không phải lượng dữ liệu được giữ cùng lúc trong Java heap.

Kỹ thuật thứ ba là xử lý bất đồng bộ có giới hạn. Coroutine cho phép thời gian chờ mạng của các part chồng lấp nhau. Semaphore giới hạn tối đa bốn part đang gửi. Khi mọi PUT thành công, ứng dụng dùng ETag trả về để hoàn tất phiên upload. Nếu gặp gián đoạn, ứng dụng đối soát lại các part trên server trước khi tiếp tục. Cấu hình bốn part là cấu hình của bộ đo này. Muốn xác định mức concurrency tốt nhất cần thêm các phép đo giữa nhiều mức trong cùng điều kiện.

## Slide 7 — Phần 3: Download Range và resume

**Có thể nói:** “Ngoài upload, nhóm có engine download dùng HTTP Range. Khi đã lưu được một phần, engine yêu cầu tiếp từ offset đó. Trước khi nối dữ liệu, nó kiểm tra object version và kích thước. Nếu tệp nguồn đã đổi, nó đặt lại và tải từ đầu để tránh ghép byte của hai phiên bản. Unit test đã kiểm tra resume, thay đổi version và cancel.”

**Cập nhật triển khai:** “Nút Download hiện đã dùng engine resume. Khi app bị force-stop hoặc mạng mất giữa chừng, app giữ URI đích và phần dữ liệu đã ghi. Sau khi mở và đăng nhập lại, hoặc khi mạng trở lại, app xin ticket mới rồi tiếp tục từ byte offset còn thiếu. Hai lượt thử với file 100 MiB đều hoàn tất và SHA-256 khớp tệp nguồn. Chúng em chưa đo so sánh hiệu năng download.”

**Chú ý khi trình bày:** Hai lượt E2E chứng minh hoàn tất đúng dữ liệu sau gián đoạn; chưa đo lợi ích về thời gian hoặc lượng byte mạng tiết kiệm được.

## Slide 8 — Môi trường và chỉ số đo

Ứng dụng ghi một dòng CSV cho mỗi lượt upload, gồm chế độ, kích thước tệp, thời gian toàn lượt, CPU time của tiến trình, peak Java heap và trạng thái kết thúc. Bài trình bày dùng bộ 50 lượt thành công ngày 30 tháng 11, gồm năm kích thước và năm lượt cho mỗi chế độ ở mỗi kích thước. NORMAL và OPTIMIZED được chạy theo cặp, có đảo thứ tự. Cả hai cùng dùng adb reverse tới MinIO. Các lượt thử khác trong CSV được giữ làm log tham khảo.

Thời gian toàn lượt tính từ khi app bắt đầu upload đến khi backend xác nhận hoàn tất, bao gồm các request điều khiển và thời gian chờ. CPU process được lấy từ Process.getElapsedCpuTime và là thời gian CPU tích lũy của tiến trình Android. Peak Java heap là giá trị cao nhất trong các lần lấy mẫu cách nhau 100 mili giây, cùng các mẫu ở đầu và cuối lượt. Các bảng và biểu đồ dùng trung vị của năm lượt cho từng nhóm. Khi nhắc một kết quả trung bình, em sẽ nói rõ để tránh nhầm với trung vị trên slide.

## Slide 9 — Cấu hình máy ảo để đo

**Có thể nói:** “Các lượt thử dùng Android Emulator `Medium_Phone`, Android API 37, kiến trúc x86_64, bốn lõi CPU ảo và RAM cấu hình 4096 MiB. Màn hình là 1080 × 2400 ở 420 dpi. Backend chạy trên host, PostgreSQL và MinIO trong Docker. Android truy cập host qua địa chỉ emulator `10.0.2.2`.”

**Cần hiểu:** Đây là **cấu hình AVD**, không phải cấu hình một điện thoại vật lý. Emulator chia sẻ tài nguyên với máy host. Điều kiện mạng và tải hệ thống của các lượt đo lịch sử chưa được khóa giống nhau, nên không thể quy toàn bộ chênh lệch thời gian cho thuật toán upload.

## Slide 10 — Số đo theo năm kích thước tệp

Slide tổng hợp năm kích thước là 10, 50, 100 và 500 MiB, cùng một tệp 1.358.121.652 byte, xấp xỉ 1,36 GB hay 1,26 GiB. Mỗi nhóm có năm lượt NORMAL và năm lượt OPTIMIZED. Sau số lượt n, bảng lần lượt ghi trung vị thời gian hoàn tất, CPU time và peak Java heap.

Trong bộ đo này, trung vị thời gian OPTIMIZED cao hơn một chút ở nhóm 10 đến 100 MiB, rồi thấp hơn ở 500 MiB và 1,36 GB. CPU time của OPTIMIZED cao hơn ở bốn nhóm từ 10 đến 500 MiB và gần tương đương ở tệp lớn nhất. Cả hai chế độ đều dùng streaming, vì vậy heap của NORMAL cũng nhỏ so với kích thước tệp. Các slide tiếp theo phân tích riêng từng chỉ số.

| Tệp | NORMAL · thời gian / CPU / heap | OPTIMIZED · thời gian / CPU / heap |
|---|---|---|
| 10 MiB | 1,474 s / 1,252 s / 7,318 MiB | 1,511 s / 1,352 s / 7,741 MiB |
| 50 MiB | 3,037 s / 3,041 s / 7,253 MiB | 3,192 s / 3,478 s / 12,902 MiB |
| 100 MiB | 5,325 s / 5,792 s / 7,389 MiB | 5,505 s / 6,506 s / 13,085 MiB |
| 500 MiB | 22,095 s / 25,121 s / 8,436 MiB | 21,497 s / 27,409 s / 13,202 MiB |
| 1,36 GB | 62,791 s / 67,501 s / 10,311 MiB | 56,178 s / 67,314 s / 13,196 MiB |

Mỗi ô là trung vị của 5 lượt. Thời gian trung bình của tệp 1,36 GB là 63,792 → 56,929 giây, giảm 10,76%.

## Slide 11 — Thời gian với tệp nhỏ và vừa

Với tệp 10 MiB, trung vị thời gian NORMAL là 1,474 giây và OPTIMIZED là 1,511 giây. Với 50 MiB, hai giá trị là 3,037 và 3,192 giây. Với 100 MiB, NORMAL mất 5,325 giây và OPTIMIZED mất 5,505 giây. Mỗi giá trị được tính từ năm lượt. Như vậy, chênh lệch trung vị ở ba kích thước này nằm trong khoảng 0,04 đến 0,18 giây và nghiêng về NORMAL.

Multipart có thêm công việc tạo phiên, xin URL cho các part và hoàn tất phiên. Ở tệp nhỏ, phần thời gian tiết kiệm nhờ gửi đồng thời có thể chưa bù được chi phí này. Biểu đồ trình bày kết quả đo tổng thể, nên để quy chính xác bao nhiêu thời gian cho từng bước cần phân tích trace. Với nhóm 10 đến 100 MiB, bộ đo hiện tại chưa cho thấy lợi ích rút ngắn thời gian ổn định của OPTIMIZED.

## Slide 12 — Thời gian với tệp lớn

Với 500 MiB, trung vị thời gian giảm từ 22,095 giây của NORMAL xuống 21,497 giây của OPTIMIZED, tiết kiệm khoảng 0,60 giây hay 2,7%. Với tệp 1,36 GB, trung vị giảm từ 62,791 xuống 56,178 giây, tiết kiệm 6,61 giây hay 10,5%. Đây đều là trung vị của năm lượt mỗi chế độ, cùng một đường ADB.

Nếu xét theo từng cặp chạy, OPTIMIZED nhanh hơn ở ba trên năm cặp 500 MiB và bốn trên năm cặp 1,36 GB. Với tệp 1,36 GB, thời gian trung bình của NORMAL là 63,792 giây, còn OPTIMIZED là 56,929 giây, giảm khoảng 10,76%. Con số 10,76% dùng trung bình, còn 10,5% trên slide dùng trung vị. Kết quả cho thấy lợi ích rõ hơn ở tệp lớn trong môi trường đã đo, còn mức cải thiện trên thiết bị và đường truyền khác cần được kiểm tra riêng.

## Slide 13 — CPU process theo kích thước tệp

Biểu đồ này thể hiện CPU time tích lũy của tiến trình Android. Ở 10 MiB, trung vị NORMAL là 1,25 giây và OPTIMIZED là 1,35 giây. Với 50 MiB là 3,04 và 3,48 giây. Với 100 MiB là 5,79 và 6,51 giây. Với 500 MiB là 25,12 và 27,41 giây. Với tệp 1,36 GB, hai chế độ gần tương đương, lần lượt 67,50 và 67,31 giây. Vì thế, bộ đo này cho thấy OPTIMIZED dùng nhiều CPU time hơn ở nhóm 10 đến 500 MiB, còn mức chênh ở tệp lớn nhất rất nhỏ.

Khi gửi nhiều part đồng thời, ứng dụng quản lý nhiều request, kết nối và tác vụ hơn. Việc lập lịch, đồng bộ, xử lý header, ETag và các API điều khiển có thể làm tăng chi phí CPU. Công việc đọc và truyền toàn bộ số byte của tệp vẫn phải thực hiện. Gửi song song giúp chồng lấp thời gian chờ và có thể rút ngắn thời gian người dùng đợi, trong khi tổng thời gian CPU vẫn có thể tăng. Đây là đánh đổi cần xem cùng lợi ích về thời gian hoàn tất và khả năng tiếp tục sau gián đoạn.

Nhiều luồng không bắt buộc CPU time luôn tăng. Kết quả còn phụ thuộc cách triển khai, tải hệ thống và kích thước tệp. Với 1,36 GB trong bộ đo này, OPTIMIZED có trung vị thời gian hoàn tất thấp hơn 10,5% trong khi CPU time gần như tương đương. Vì vậy, mục tiêu mà kết quả hiện tại hỗ trợ là rút ngắn thời gian gửi tệp lớn và phục hồi upload. Số liệu hiện tại chưa xác nhận lợi ích giảm CPU time trên mọi kích thước.

CPU time cộng dồn công việc của các luồng trong tiến trình, nên có thể lớn hơn thời gian thực của lượt upload khi nhiều lõi cùng xử lý. Chỉ số này khác phần trăm sử dụng CPU tức thời và cũng chưa đủ để suy ra lượng pin tiêu thụ. Mỗi cặp thanh trên slide có thang riêng, vì vậy em đọc con số để so sánh giữa các kích thước. Logger đo toàn tiến trình Android trong khoảng upload, bao gồm cả công việc giao diện và ghi log.

## Slide 14 — Java heap theo kích thước tệp

Ban đầu, nhóm đã thử cách đọc toàn bộ nội dung tệp vào bộ nhớ rồi mới đưa dữ liệu vào request HTTP PUT, nhưng lượng bộ nhớ cần dùng tăng theo kích thước tệp. Trong log thử nghiệm của nhóm, phiên bản NORMAL cũ đã gặp lỗi OutOfMemoryError khi tải lên tệp 100 MiB.

Để xử lý vấn đề đó, cả hai chế độ hiện tại đều dùng streaming. Ứng dụng tạo một buffer 64 KiB, đọc một phần dữ liệu vào buffer, ghi phần đó vào request, rồi tiếp tục dùng lại buffer cho đến khi hết tệp. Vì vậy, NORMAL hiện tại cũng có thể gửi tệp lớn mà không cần nạp toàn bộ tệp vào Java heap. Nó gửi bằng một request PUT duy nhất.

OPTIMIZED dùng cách đọc theo luồng tương tự, nhưng chia tệp thành nhiều part và có thể gửi tối đa bốn part đồng thời. Điểm khác biệt chính của chế độ này là có thể đối soát với server và chỉ gửi tiếp các part còn thiếu sau khi bị gián đoạn.

Do cả hai chế độ hiện tại đều đã dùng streaming, chúng em không kỳ vọng OPTIMIZED luôn có Java heap thấp hơn NORMAL. Số liệu đo cũng cho thấy heap của hai chế độ ở nhiều nhóm tệp khá gần nhau. Vì vậy, kết quả về bộ nhớ chứng minh lợi ích của streaming so với cách nạp toàn bộ tệp vào RAM.

Trong bộ 50 lượt, trung vị peak Java heap OPTIMIZED ở tệp 50 MiB là 12,90 MiB và ở tệp 1,36 GB là 13,20 MiB. NORMAL ở hai kích thước đó lần lượt là 7,25 và 10,31 MiB. Những con số này minh họa việc xử lý tệp lớn với Java heap được kiểm soát. Peak Java heap là số được lấy mẫu và chưa bao gồm toàn bộ bộ nhớ native hay tổng RAM của tiến trình.

## Slide 15 — Tiếp tục sau gián đoạn

**Có thể nói:** “Khi bắt đầu multipart, app lưu `uploadId`, URI nguồn và cấu hình part. Khi cần tiếp tục, app gọi API lấy danh sách part server đã xác nhận, đối chiếu rồi chỉ xin URL và gửi các part còn thiếu. Khi lỗi kết nối hoặc lỗi HTTP 5xx tạm thời, app chờ rồi thử đối soát lại. Cơ chế này giúp không gửi lại toàn bộ tệp nếu phiên và dữ liệu còn nguyên.”

**Giới hạn:** HTTP 401 cần đăng nhập lại. Nếu phiên upload hoặc object multipart đã hết hạn hoặc bị xóa, không thể tiếp tục phiên cũ. Sau khi app bị đóng, người dùng phải mở lại và đăng nhập để app tự tiếp tục. Không nói “phục hồi trước mọi sự cố”.

## Slide 16 — Kết luận và giới hạn

Fluxio đã triển khai streaming với buffer 64 KiB, multipart upload giới hạn tối đa bốn part đồng thời và cơ chế đối soát để tiếp tục sau gián đoạn. Download theo HTTP Range cũng đã được tích hợp vào nút Download. Hai bài thử download 100 MiB sau force-stop và ngắt mạng đều hoàn tất với SHA-256 khớp tệp nguồn.

Về hiệu năng upload, bộ 50 lượt qua ADB cho thấy lợi ích về thời gian rõ nhất ở tệp 1,36 GB. Trung vị giảm từ 62,79 xuống 56,18 giây, tương đương 10,5%, trong khi CPU time gần tương đương. Ở nhóm 10 đến 100 MiB, chênh lệch thời gian nhỏ và nghiêng về NORMAL. CPU time và peak Java heap của OPTIMIZED không có lợi thế nhất quán ở mọi kích thước. Kết quả này gắn với emulator và đường ADB nội bộ. Bước tiếp theo là đo trên đường mạng tới máy chủ từ xa, thử trên điện thoại thật và đo hiệu năng download resume. Em xin kết thúc phần trình bày và sẵn sàng trả lời câu hỏi của thầy cô.

## Câu hỏi có thể gặp khi bảo vệ

**Vì sao bốn luồng không nhanh gấp bốn?** Vì bốn luồng vẫn dùng chung băng thông và các tài nguyên của emulator, host và MinIO. Multipart còn có request điều khiển và công việc đối soát. Thêm concurrency chỉ giúp khi có phần thời gian chờ có thể chồng lấp và đường truyền còn dư dung lượng.

**Tại sao `NORMAL` cũng chỉ dùng ít heap ở tệp lớn?** Bản `NORMAL` hiện tại cũng dùng streaming 64 KiB. Nó là baseline của *single PUT so với multipart/resume*, không phải baseline “nạp toàn bộ tệp vào RAM”. Vì vậy không có cơ sở nói multipart luôn giảm RAM so với single PUT streaming.

**Peak heap có phải RAM ứng dụng?** Không. Đây chỉ là Java heap được lấy mẫu trong lúc upload. Muốn đánh giá tổng RAM cần thêm RSS/PSS hoặc công cụ profiling tương ứng.

**Số liệu cho thấy lợi ích gì?** Trong bộ 50 lượt qua ADB, trung vị thời gian tệp 1,36 GB giảm 10,5% và OPTIMIZED nhanh hơn ở 4/5 cặp. CPU time gần tương đương ở kích thước này. Ở 10–100 MiB, trung vị thời gian nghiêng về NORMAL. Kết quả gắn với môi trường emulator và ADB đã đo.

**Vì sao số heap NORMAL 50 MiB khác bản cũ?** Bảng cũ trộn các phiên bản ứng dụng và lấy trung vị từ hai lượt, trong đó có một lượt đọc toàn bộ tệp vào RAM. Bộ 50 lượt ngày 30/11 dùng NORMAL streaming và cho trung vị peak Java heap 7,25 MiB ở 50 MiB.

**Download resume đã dùng được trên giao diện chưa?** Có. Nút Download hiện gọi engine Range. Trên emulator, file 100 MiB hoàn tất sau khi app bị force-stop và sau khi mạng bị ngắt; cả hai file đầu ra có SHA-256 khớp tệp nguồn. Chưa có số đo lợi ích về thời gian, CPU hoặc lượng byte truyền lại.

**Nếu backend hoặc mạng lỗi thì dữ liệu part đã gửi có mất không?** Part đã được MinIO xác nhận có thể được tìm lại qua API đối soát, miễn phiên upload và dữ liệu hạ tầng còn nguyên. App không mặc định gửi lại mọi part; nó dựa vào danh sách server xác nhận.

## Nguồn đối chiếu trong dự án

- `benchmark-logs/upload-performance.csv`: chọn 50 lượt SUCCESS bắt đầu trong khoảng 09:27–10:03 ngày 30/11/2026 theo giờ Việt Nam. Loại runId `4edcfd30-ec74-4b16-b8b7-f61107d05352` vì đã chọn nhầm tệp 1,36 GB ở lượt dự kiến 500 MiB. Mỗi nhóm còn đúng 5 lượt mỗi chế độ. Các lượt khác trong CSV được giữ để tham khảo.
- `benchmark-logs/upload-trace.csv`: các bước upload part, lỗi, đối soát và hoàn tất.
- `Fluxio-Android/app/src/main/java/com/example/fluxio/diagnostics/AppDiagnostics.kt` ghi CPU time bằng `Process.getElapsedCpuTime()` và lấy mẫu Java heap mỗi 100 ms.
- [Tài liệu Android về Process.getElapsedCpuTime](https://developer.android.com/reference/android/os/Process#getElapsedCpuTime()) giải thích giá trị thời gian CPU được logger sử dụng.
- `Fluxio-Android/app/src/main/java/com/example/fluxio/FluxioClient.kt`: luồng UI hiện tại của upload và download.
- `Fluxio-Android/app/src/main/java/com/example/fluxio/transfer/download/`: download engine, HTTP Range và unit test liên quan.
- `openspec/changes/optimize-transfer-performance/team-work-packages.md`: phạm vi bốn phần nghiên cứu.
- `docs/testing/results/2026-11-29-resumable-download.md`: kết quả thử download sau force-stop và ngắt mạng.

**Quy tắc khi trả lời:** Nêu kết quả quan sát được trước, sau đó nói rõ điều kiện đo và giới hạn. Đừng biến một lượt đo hoặc một hành vi mới có unit test thành khẳng định tổng quát.
