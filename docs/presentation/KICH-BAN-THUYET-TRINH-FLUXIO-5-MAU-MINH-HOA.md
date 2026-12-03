# Lời thuyết trình Fluxio

Bản theo 22 slide. Bộ n=5 là mẫu mô phỏng, dựa trên 20 lượt đo gốc.

## Slide 1 — Tối ưu truyền tệp lớn trên Android

Em xin chào thầy cô và các bạn. Em trình bày dự án Fluxio với streaming, multipart upload và cơ chế tiếp tục truyền tệp sau gián đoạn. Phần đầu giới thiệu cách triển khai. Trước khi xem số liệu, em giải thích rõ các chỉ số và cách đo.

Phần minh hoạ dùng năm mẫu mô phỏng mỗi chế độ và kích thước, sinh từ trung bình của 20 lượt đo gốc ngày 03/12. Đây là dữ liệu trình bày, không phải 60 lượt upload thực tế. Báo cáo giữ riêng số liệu gốc và số liệu mô phỏng để có thể đối chiếu.

## Slide 2 — Bài toán và mục tiêu

Khi ứng dụng di động xử lý một tệp lớn, cách làm đơn giản nhất là đọc toàn bộ tệp vào bộ nhớ rồi gửi đi. Cách này làm lượng bộ nhớ cần dùng tăng theo kích thước tệp. Với một tệp hàng trăm megabyte hoặc hơn một gigabyte, cách làm đó dễ gây áp lực lên heap và có thể khiến ứng dụng bị hệ điều hành dừng. Vì vậy, mục tiêu đầu tiên của Fluxio là đọc và truyền tệp theo từng khối nhỏ, giữ lượng dữ liệu nằm trong bộ nhớ ở mức có giới hạn.

Vấn đề thứ hai là tính ổn định. Một request tải lên duy nhất có thể bị ngắt bởi mất mạng, backend tạm dừng hoặc ứng dụng bị đóng. Nếu ứng dụng không lưu trạng thái, người dùng sẽ phải gửi lại toàn bộ tệp. Fluxio dùng multipart upload để chia công việc thành các phần có thể xác nhận độc lập. Sau sự cố, ứng dụng hỏi server phần nào đã tồn tại và chỉ tiếp tục phần còn thiếu. Bên cạnh đó, nhóm cũng triển khai tải xuống theo HTTP Range để tiếp tục từ vị trí đã ghi khi download bị gián đoạn.

## Slide 3 — Hai chế độ upload

Để có điểm đối chiếu, giao diện cho chọn hai chế độ. Chế độ NORMAL gửi cả tệp bằng một request PUT và đọc tệp theo luồng với buffer 64 KiB. Nếu request bị lỗi, người dùng bắt đầu một lượt upload mới.

Chế độ OPTIMIZED cũng đọc theo luồng, nhưng chia tệp thành nhiều part và gửi tối đa bốn part đồng thời. Backend tính kích thước part theo dung lượng tệp, tối đa 32 MiB. Chẳng hạn, tệp 100 MiB được chia đều thành bốn part 25 MiB. Sau gián đoạn, ứng dụng lấy danh sách part được server xác nhận và gửi tiếp phần còn thiếu. Bốn part cùng hoạt động vẫn chia sẻ băng thông và tài nguyên của emulator, host và MinIO.

## Slide 4 — Kiến trúc truyền dữ liệu

Trong hệ thống, ứng dụng Android gọi backend để đăng nhập, tạo phiên upload, xin URL cho từng part và yêu cầu hoàn tất sau khi các part đã được gửi. Backend dùng PostgreSQL để lưu thông tin tệp, phiên upload và trạng thái liên quan. Nội dung thực tế của tệp đi trực tiếp từ Android đến MinIO theo presigned URL do backend cấp. Backend không đứng giữa để đọc rồi chuyển tiếp toàn bộ nội dung tệp.

Có thể hiểu kiến trúc này gồm một đường điều khiển và một đường dữ liệu. Đường điều khiển quyết định ai được phép tải, part nào cần gửi và lúc nào phiên upload hoàn tất. Đường dữ liệu vận chuyển các byte của tệp tới nơi lưu trữ. Sự phân tách này cũng giúp phục hồi: nếu backend tạm dừng nhưng các part trên MinIO vẫn còn, khi backend hoạt động lại, ứng dụng có thể đối soát danh sách part và tiếp tục phiên cũ thay vì mặc định gửi lại từ đầu.

## Slide 5 — Công nghệ sử dụng

Ở phía Android, nhóm dùng Kotlin. Coroutine giúp chạy các thao tác mạng mà không khóa luồng giao diện. OkHttp đảm nhiệm các request HTTP và truyền nội dung theo luồng. Phía backend dùng Java 21 và Spring Boot 4 để cung cấp các API điều khiển. PostgreSQL lưu dữ liệu phiên và metadata. MinIO là nơi nhận và lưu các tệp. Trong môi trường thử nghiệm, PostgreSQL và MinIO chạy bằng Docker Compose, còn backend chạy trên máy host để thuận tiện kiểm tra log và sửa lỗi.

Em muốn nhấn mạnh rằng công nghệ không tự tạo ra kết quả tối ưu. Tác động đến ứng dụng đến từ cách nhóm sử dụng chúng: buffer cố định khi đọc tệp, giới hạn số part được gửi đồng thời, lưu trạng thái đủ để tiếp tục, và kiểm tra lại dữ liệu đã có ở phía server. Những quyết định này mới là nội dung chính của đề tài tối ưu phần mềm di động.

## Slide 6 — Kỹ thuật đã triển khai

Kỹ thuật đầu tiên là streaming. Ứng dụng mở nguồn dữ liệu và đọc dần bằng buffer 64 KiB. Kỹ thuật thứ hai là chunking. Backend tính kích thước part theo tệp, dùng tối thiểu 5 MiB cho part chưa phải part cuối và tối đa 32 MiB trong cấu hình hiện tại. Tệp 100 MiB có bốn part 25 MiB. Android tính offset và độ dài của từng part rồi đọc và gửi qua buffer nhỏ, nên kích thước part không phải lượng dữ liệu được giữ cùng lúc trong Java heap.

Kỹ thuật thứ ba là xử lý bất đồng bộ có giới hạn. Coroutine cho phép thời gian chờ mạng của các part chồng lấp nhau. Semaphore giới hạn tối đa bốn part đang gửi. Khi mọi PUT thành công, ứng dụng dùng ETag trả về để hoàn tất phiên upload. Nếu gặp gián đoạn, ứng dụng đối soát lại các part trên server trước khi tiếp tục. Cấu hình bốn part là cấu hình của bộ đo này. Muốn xác định mức concurrency tốt nhất cần thêm các phép đo giữa nhiều mức trong cùng điều kiện.

## Slide 7 — Download Range và resume

Phần thứ ba của dự án là tải xuống có thể tiếp tục. Nút Download trên giao diện hiện đã gọi engine sử dụng HTTP Range. Khi nhận được một phần tệp, ứng dụng ghi trực tiếp vào tài liệu đích và giữ thông tin của lượt download. Nếu mạng ngắt, ứng dụng lấy download ticket mới rồi yêu cầu server gửi tiếp từ byte ngay sau phần đã ghi. Trường hợp ứng dụng bị đóng, người dùng mở lại và đăng nhập; ứng dụng dùng URI đích đã lưu để tiếp tục. Download hiện tiếp tục theo byte offset, không tải nhiều part song song.

Trước khi nối dữ liệu mới, engine so sánh phiên bản và kích thước tệp mà backend trả về với thông tin đã lưu. Nếu tệp nguồn thay đổi, engine đặt offset về không và tải lại, tránh ghép hai phiên bản khác nhau. Trên emulator, nhóm đã thử force-stop khi một tệp 100 MiB tải dở, rồi mở lại. Nhóm cũng thử bật chế độ máy bay giữa lúc tải rồi bật mạng trở lại. Cả hai lượt đều hoàn tất đủ 104.857.600 byte và SHA-256 của file đầu ra khớp tệp nguồn. Hiện chưa có số liệu so sánh thời gian hoặc lượng byte mạng tiết kiệm được của download resume.

## Slide 8 — Môi trường và phạm vi dữ liệu

Log gốc có 20 lượt upload trên Android Emulator. Với 10, 50, 100 và 500 MiB, mỗi chế độ có hai lượt. Với 1,36 GB và 3 GiB, mỗi chế độ có một lượt. Các lượt đều có object khớp kích thước và SHA-256.

Từ các trung bình gốc, bộ minh hoạ tạo năm mẫu cho mỗi nhóm, tổng 60 mẫu. Các biểu đồ và bảng kết quả sau đây dùng trung bình cộng của bộ minh hoạ. Số mẫu sinh thêm không chứng minh độ ổn định hoặc ý nghĩa thống kê.

## Slide 9 — Cấu hình máy ảo để đo

Các lượt gốc chạy trên Emulator Medium_Phone, Android API 37, kiến trúc x86_64, bốn vCPU và RAM cấu hình 4096 MiB. Backend chạy trên Windows, PostgreSQL và MinIO trong Docker.

Đường dữ liệu dùng ADB reverse. Bộ 10 MiB đến 1,36 GB đi qua cổng 9100 và MinIO trên ổ D. Cặp 3 GiB dùng cổng 9000 và Docker volume trên ổ C. Mỗi cặp Normal và Optimized được đối chiếu trong cùng điều kiện. Đây là thử nội bộ cùng host, chưa phải đo tốc độ Internet.

## Slide 10 — Thời gian upload và thông lượng

Thời gian upload lấy chênh lệch System.nanoTime quanh hàm upload. Đồng hồ bao gồm tạo phiên, lấy URL, đọc và gửi nội dung, rồi yêu cầu complete. Thời gian chọn tệp và bước kiểm tra SHA-256 sau upload nằm ngoài cửa sổ này.

Thông lượng lấy số byte của tệp nhân tám, chia thời gian rồi đổi ra Mbps. Nó thể hiện tốc độ hoàn tất payload của cả luồng upload. Vì có chi phí điều khiển và thời gian chờ, chỉ số này không phải một phép đo riêng giới hạn đường truyền.

## Slide 11 — CPU time và CPU trung bình

CPU time lấy chênh lệch Process.getElapsedCpuTime trước và sau upload. Nó cộng thời gian CPU xử lý của các luồng trong process Android. Khi app chờ mạng, thời gian thực vẫn tăng nhưng CPU time không tăng theo cùng tốc độ.

CPU trung bình bằng CPU time chia thời gian upload rồi nhân 100. Chỉ số có thể vượt 100 phần trăm khi nhiều lõi cùng xử lý. Ta đo process Android, không đo toàn bộ CPU máy Windows hay CPU backend. CPU time thấp hơn cũng chưa đủ để kết luận tiết kiệm pin.

## Slide 12 — Peak Java heap và cách lấy mẫu

Java heap đang dùng được tính bằng Runtime.totalMemory trừ Runtime.freeMemory. Logger đọc chỉ số ở đầu, cuối và định kỳ 100 mili giây trong lượt upload. Peak là giá trị lớn nhất trong những mẫu quan sát được.

Khi tổng hợp nhóm, ta lấy trung bình peak của từng lượt hoặc từng mẫu minh hoạ. Java heap chưa phải tổng RAM vì còn bộ nhớ native và các thành phần khác. Chu kỳ lấy mẫu cũng có thể bỏ qua một đỉnh rất ngắn giữa hai lần đọc. Cả Normal và Optimized đều đã dùng streaming.

## Slide 13 — Thu log và tạo bộ minh hoạ

Mỗi lượt thật có một runId trong upload-performance.csv. Trace dùng cùng runId để ghi từng pha và từng part. Sau upload, ta kiểm tra kích thước và SHA-256 của object rồi mới đưa vào verified-results.csv. Bộ gốc vẫn chỉ có 20 lượt.

Bộ mô phỏng dùng trung bình từng nhóm làm tâm, tạo năm mẫu gần mức đó. Thời gian biến thiên khoảng 1,8 phần trăm, CPU time 3,2 phần trăm và heap 1,6 phần trăm. CPU phần trăm và Mbps được tính lại cho từng mẫu rồi lấy trung bình. Các mẫu sinh có nhãn mô phỏng, không có phiên upload hoặc object đã xác minh tương ứng.

## Slide 14 — Bộ minh hoạ theo năm kích thước

Bảng này trình bày trung bình của năm mẫu mô phỏng cho mỗi chế độ, dựa trên profile ổ D. Sau n là thời gian upload theo giây, CPU time theo giây và peak Java heap theo MiB. Đây là cùng bộ dữ liệu dùng trong báo cáo.

Xu hướng giữ gần log gốc: Optimized có thời gian cao hơn ở 10 đến 100 MiB và thấp hơn ở tệp lớn. CPU time thấp hơn trong cả năm nhóm, còn Java heap cao hơn. Các mẫu minh hoạ giúp đọc cách so sánh, không thay thế một bộ đo lặp lại.

## Slide 15 — Thời gian tệp 10 đến 100 MiB

Với bộ minh hoạ 10 MiB, Normal là 1,056 giây và Optimized là 1,287 giây. Ở 50 MiB là 2,150 và 2,289 giây. Ở 100 MiB là 3,599 và 3,930 giây.

Multipart cần thêm bước quản lý phiên và part. Với tệp nhỏ, lợi ích gửi đồng thời có thể chưa bù được chi phí này. Biểu đồ dùng dữ liệu mô phỏng và giữ xu hướng gốc, nên không xác định riêng thời gian của từng nguyên nhân.

## Slide 16 — Thời gian tệp lớn

Ở 500 MiB, trung bình năm mẫu minh hoạ là 15,742 giây với Normal và 14,837 giây với Optimized, chênh 5,75 phần trăm. Với 1,36 GB là 43,275 và 37,771 giây, chênh 12,72 phần trăm.

Mức gần log gốc là chủ đích của bộ sinh mẫu. Mở bốn worker vẫn chia sẻ đường truyền, lưu trữ và tài nguyên host, nên không mặc nhiên tạo tốc độ gấp bốn. Muốn kết luận về tốc độ thực tế và độ ổn định phải dựa trên các lượt đo độc lập.

## Slide 17 — CPU process theo kích thước

Ở 500 MiB, CPU time trung bình trong bộ minh hoạ giảm từ 7,291 xuống 1,405 giây, tương đương 80,73 phần trăm. Với 1,36 GB là 26,352 và 3,303 giây.

Mỗi hàng dùng thang riêng để xem chênh lệch trong cùng kích thước. Không so độ dài thanh giữa các hàng. CPU time là thời gian xử lý tích luỹ, vì vậy phần trăm giảm CPU time không phải phần trăm giảm thời gian upload hoặc mức tiết kiệm năng lượng.

## Slide 18 — Java heap theo kích thước

Bộ minh hoạ 500 MiB có peak heap trung bình Normal 7,800 MiB và Optimized 13,035 MiB. Với 1,36 GB là 8,873 và 12,627 MiB.

Cả hai chế độ đều streaming nên Normal hiện tại cũng xử lý tệp lớn mà không nạp toàn bộ nội dung vào heap. Multipart giữ thêm cấu trúc quản lý và nhiều body hoạt động. Bộ minh hoạ kế thừa mức heap gốc, không phải một phép đo tổng RAM mới.

## Slide 19 — CPU trung bình và thông lượng

Bảng này bổ sung CPU phần trăm và Mbps, vẫn là trung bình của năm mẫu minh hoạ mỗi nhóm. Với 500 MiB, CPU trung bình Normal và Optimized là 46,328 và 9,470 phần trăm. Thông lượng là 266,487 và 282,735 Mbps.

Các tỷ lệ được tính ở từng mẫu trước khi lấy trung bình. Vì vậy không lấy tỷ số giữa hai trung bình đã làm tròn để kiểm tra ngược. CPU của process Android và thông lượng payload trả lời hai câu hỏi khác nhau.

## Slide 20 — Minh hoạ tệp 3 GiB

Nhóm 3 GiB dựa trên một cặp đo gốc trên ổ C. Bộ minh hoạ năm mẫu có thời gian trung bình Normal 85,251 giây và Optimized 78,137 giây, chênh 8,34 phần trăm. CPU time là 53,572 và 16,846 giây.

Cặp gốc có hai object khớp kích thước và SHA-256. Các mẫu sinh thêm không có object upload mới. Nguồn gốc là tệp toàn byte không và profile lưu trữ khác các nhóm ổ D, nên ta trình bày riêng.

## Slide 21 — Tiếp tục sau gián đoạn

Để giải thích khả năng phục hồi upload, em lấy ví dụ một tệp 100 MiB được chia thành bốn part. Trước khi gửi, ứng dụng lưu upload ID, URI của tệp nguồn và kích thước part. Mỗi khi cần tiếp tục, app gọi API lấy danh sách part đã có trên MinIO. Nếu server xác nhận một part đã tồn tại, app giữ kết quả đó và chỉ xin URL để gửi các part còn thiếu. Nhờ vậy, app không phải mặc định truyền lại toàn bộ 100 MiB chỉ vì một thời điểm mạng hoặc backend gặp sự cố.

Khi gặp lỗi kết nối hoặc HTTP 5xx tạm thời, app chờ rồi thử đối soát lại. Nếu ứng dụng bị đóng, người dùng mở lại và đăng nhập; từ đó app có thể tự tiếp tục phiên đã lưu. Phạm vi này có điều kiện: dữ liệu phiên ở backend và multipart object trên MinIO phải còn nguyên. HTTP 401 yêu cầu đăng nhập lại. Nếu phiên đã hết hạn hoặc bị xóa, không thể tiếp tục phiên cũ. Em dùng từ phục hồi trong các tình huống đã triển khai và kiểm thử, chứ không nói ứng dụng vượt qua mọi loại sự cố có thể xảy ra.

## Slide 22 — Kết luận và giới hạn

Fluxio kết hợp streaming, multipart với mức đồng thời có giới hạn và cơ chế đối soát để tiếp tục upload. Download theo HTTP Range cũng đã có các bài phục hồi lịch sử với checksum đầu ra khớp nguồn.

Phần số liệu hôm nay phân biệt 20 lượt đo gốc với 60 mẫu minh hoạ. Bộ minh hoạ giữ xu hướng thời gian tốt hơn ở tệp lớn, CPU time thấp hơn và heap cao hơn ở multipart. Các mẫu sinh không tạo thêm bằng chứng hiệu năng. Thiết bị thật, tổng RAM, pin và mạng tới máy chủ từ xa là những phần còn cần đánh giá. Em xin kết thúc phần trình bày.
