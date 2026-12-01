"""Build the verbatim Vietnamese speaker script for the Fluxio slide deck."""

from pathlib import Path
from docx import Document
from docx.shared import Inches, Pt, RGBColor


ROOT = Path(__file__).resolve().parents[2]
OUTPUT = ROOT / "docs" / "presentation" / "LOI-THUYET-TRINH-FLUXIO.docx"

SECTIONS = [
    (
        "Slide 1  Tối ưu truyền tệp lớn trên Android",
        [
            "Em xin chào thầy cô và các bạn. Hôm nay em trình bày đồ án Fluxio trong môn Tối ưu phần mềm di động. Nội dung của đồ án là truyền tệp lớn trên Android bằng các kỹ thuật streaming, chia nhỏ dữ liệu và xử lý bất đồng bộ. Nhóm không chỉ quan tâm việc tải lên có nhanh hay không, mà còn quan tâm ứng dụng sử dụng CPU và bộ nhớ như thế nào, và người dùng có phải làm lại từ đầu khi kết nối bị gián đoạn hay không.",
            "Bài trình bày đi theo ba bước. Trước hết, em giới thiệu bài toán và cách Fluxio hoạt động. Sau đó, em giải thích các kỹ thuật đã triển khai, bao gồm cả tải lên và tải xuống. Cuối cùng, em trình bày môi trường thử nghiệm, số liệu thực tế và những giới hạn của kết quả đo. Các số liệu trên slide lấy từ log của ứng dụng chạy trên Android Emulator, không phải số liệu giả lập do em tự đặt ra.",
        ],
    ),
    (
        "Slide 2  Bài toán và mục tiêu",
        [
            "Khi ứng dụng di động xử lý một tệp lớn, cách làm đơn giản nhất là đọc toàn bộ tệp vào bộ nhớ rồi gửi đi. Cách này làm lượng bộ nhớ cần dùng tăng theo kích thước tệp. Với một tệp hàng trăm megabyte hoặc hơn một gigabyte, cách làm đó dễ gây áp lực lên heap và có thể khiến ứng dụng bị hệ điều hành dừng. Vì vậy, mục tiêu đầu tiên của Fluxio là đọc và truyền tệp theo từng khối nhỏ, giữ lượng dữ liệu nằm trong bộ nhớ ở mức có giới hạn.",
            "Vấn đề thứ hai là tính ổn định. Một request tải lên duy nhất có thể bị ngắt bởi mất mạng, backend tạm dừng hoặc ứng dụng bị đóng. Nếu ứng dụng không lưu trạng thái, người dùng sẽ phải gửi lại toàn bộ tệp. Fluxio dùng multipart upload để chia công việc thành các phần có thể xác nhận độc lập. Sau sự cố, ứng dụng hỏi server phần nào đã tồn tại và chỉ tiếp tục phần còn thiếu. Bên cạnh đó, nhóm cũng triển khai tải xuống theo HTTP Range để tiếp tục từ vị trí đã ghi khi download bị gián đoạn.",
        ],
    ),
    (
        "Slide 3  Hai chế độ upload",
        [
            "Để có điểm đối chiếu, giao diện cho chọn hai chế độ. Chế độ NORMAL gửi cả tệp bằng một request PUT và đọc tệp theo luồng với buffer 64 KiB. Nếu request bị lỗi, người dùng bắt đầu một lượt upload mới.",
            "Chế độ OPTIMIZED cũng đọc theo luồng, nhưng chia tệp thành nhiều part và gửi tối đa bốn part đồng thời. Backend tính kích thước part theo dung lượng tệp, tối đa 32 MiB. Chẳng hạn, tệp 100 MiB được chia đều thành bốn part 25 MiB. Sau gián đoạn, ứng dụng lấy danh sách part được server xác nhận và gửi tiếp phần còn thiếu. Bốn part cùng hoạt động vẫn chia sẻ băng thông và tài nguyên của emulator, host và MinIO.",
        ],
    ),
    (
        "Slide 4  Kiến trúc truyền dữ liệu",
        [
            "Trong hệ thống, ứng dụng Android gọi backend để đăng nhập, tạo phiên upload, xin URL cho từng part và yêu cầu hoàn tất sau khi các part đã được gửi. Backend dùng PostgreSQL để lưu thông tin tệp, phiên upload và trạng thái liên quan. Nội dung thực tế của tệp đi trực tiếp từ Android đến MinIO theo presigned URL do backend cấp. Backend không đứng giữa để đọc rồi chuyển tiếp toàn bộ nội dung tệp.",
            "Có thể hiểu kiến trúc này gồm một đường điều khiển và một đường dữ liệu. Đường điều khiển quyết định ai được phép tải, part nào cần gửi và lúc nào phiên upload hoàn tất. Đường dữ liệu vận chuyển các byte của tệp tới nơi lưu trữ. Sự phân tách này cũng giúp phục hồi: nếu backend tạm dừng nhưng các part trên MinIO vẫn còn, khi backend hoạt động lại, ứng dụng có thể đối soát danh sách part và tiếp tục phiên cũ thay vì mặc định gửi lại từ đầu.",
        ],
    ),
    (
        "Slide 5  Công nghệ sử dụng",
        [
            "Ở phía Android, nhóm dùng Kotlin. Coroutine giúp chạy các thao tác mạng mà không khóa luồng giao diện. OkHttp đảm nhiệm các request HTTP và truyền nội dung theo luồng. Phía backend dùng Java 21 và Spring Boot 4 để cung cấp các API điều khiển. PostgreSQL lưu dữ liệu phiên và metadata. MinIO là nơi nhận và lưu các tệp. Trong môi trường thử nghiệm, PostgreSQL và MinIO chạy bằng Docker Compose, còn backend chạy trên máy host để thuận tiện kiểm tra log và sửa lỗi.",
            "Em muốn nhấn mạnh rằng công nghệ không tự tạo ra kết quả tối ưu. Tác động đến ứng dụng đến từ cách nhóm sử dụng chúng: buffer cố định khi đọc tệp, giới hạn số part được gửi đồng thời, lưu trạng thái đủ để tiếp tục, và kiểm tra lại dữ liệu đã có ở phía server. Những quyết định này mới là nội dung chính của đề tài tối ưu phần mềm di động.",
        ],
    ),
    (
        "Slide 6  Kỹ thuật đã triển khai",
        [
            "Kỹ thuật đầu tiên là streaming. Ứng dụng mở nguồn dữ liệu và đọc dần bằng buffer 64 KiB. Kỹ thuật thứ hai là chunking. Backend tính kích thước part theo tệp, dùng tối thiểu 5 MiB cho part chưa phải part cuối và tối đa 32 MiB trong cấu hình hiện tại. Tệp 100 MiB có bốn part 25 MiB. Android tính offset và độ dài của từng part rồi đọc và gửi qua buffer nhỏ, nên kích thước part không phải lượng dữ liệu được giữ cùng lúc trong Java heap.",
            "Kỹ thuật thứ ba là xử lý bất đồng bộ có giới hạn. Coroutine cho phép thời gian chờ mạng của các part chồng lấp nhau. Semaphore giới hạn tối đa bốn part đang gửi. Khi mọi PUT thành công, ứng dụng dùng ETag trả về để hoàn tất phiên upload. Nếu gặp gián đoạn, ứng dụng đối soát lại các part trên server trước khi tiếp tục. Cấu hình bốn part là cấu hình của bộ đo này. Muốn xác định mức concurrency tốt nhất cần thêm các phép đo giữa nhiều mức trong cùng điều kiện.",
        ],
    ),
    (
        "Slide 7  Download Range và resume",
        [
            "Phần thứ ba của dự án là tải xuống có thể tiếp tục. Nút Download trên giao diện hiện đã gọi engine sử dụng HTTP Range. Khi nhận được một phần tệp, ứng dụng ghi trực tiếp vào tài liệu đích và giữ thông tin của lượt download. Nếu mạng ngắt, ứng dụng lấy download ticket mới rồi yêu cầu server gửi tiếp từ byte ngay sau phần đã ghi. Trường hợp ứng dụng bị đóng, người dùng mở lại và đăng nhập; ứng dụng dùng URI đích đã lưu để tiếp tục. Download hiện tiếp tục theo byte offset, không tải nhiều part song song.",
            "Trước khi nối dữ liệu mới, engine so sánh phiên bản và kích thước tệp mà backend trả về với thông tin đã lưu. Nếu tệp nguồn thay đổi, engine đặt offset về không và tải lại, tránh ghép hai phiên bản khác nhau. Trên emulator, nhóm đã thử force-stop khi một tệp 100 MiB tải dở, rồi mở lại. Nhóm cũng thử bật chế độ máy bay giữa lúc tải rồi bật mạng trở lại. Cả hai lượt đều hoàn tất đủ 104.857.600 byte và SHA-256 của file đầu ra khớp tệp nguồn. Hiện chưa có số liệu so sánh thời gian hoặc lượng byte mạng tiết kiệm được của download resume.",
        ],
    ),
    (
        "Slide 8  Môi trường và chỉ số đo",
        [
            "Ứng dụng ghi một dòng CSV cho mỗi lượt upload, gồm chế độ, kích thước tệp, thời gian toàn lượt, CPU time của tiến trình, peak Java heap và trạng thái kết thúc. Bài trình bày dùng bộ 50 lượt thành công ngày 30 tháng 11, gồm năm kích thước và năm lượt cho mỗi chế độ ở mỗi kích thước. NORMAL và OPTIMIZED được chạy theo cặp, có đảo thứ tự. Cả hai cùng dùng adb reverse tới MinIO. Các lượt thử khác trong CSV được giữ làm log tham khảo.",
            "Thời gian toàn lượt tính từ khi app bắt đầu upload đến khi backend xác nhận hoàn tất, bao gồm các request điều khiển và thời gian chờ. CPU process được lấy từ Process.getElapsedCpuTime và là thời gian CPU tích lũy của tiến trình Android. Peak Java heap là giá trị cao nhất trong các lần lấy mẫu cách nhau 100 mili giây, cùng các mẫu ở đầu và cuối lượt. Các bảng và biểu đồ dùng trung vị của năm lượt cho từng nhóm. Khi nhắc một kết quả trung bình, em sẽ nói rõ để tránh nhầm với trung vị trên slide.",
        ],
    ),
    (
        "Slide 9  Cấu hình máy ảo để đo",
        [
            "Các phép đo dùng Android Emulator Medium_Phone, API 37, kiến trúc x86_64. Máy ảo được cấu hình bốn lõi CPU, RAM 4096 MiB, màn hình 1080 nhân 2400 pixel và mật độ 420 dpi. Backend chạy trên máy Windows, còn PostgreSQL và MinIO chạy trong Docker. Android gọi API backend qua địa chỉ 10.0.2.2.",
            "Riêng dữ liệu upload tới MinIO đi qua adb reverse. Backend cấp URL đã ký dùng 127.0.0.1 cổng 9000, rồi ADB chuyển kết nối từ emulator về cổng 9000 trên Windows. Cả NORMAL và OPTIMIZED đều dùng đường này trong 50 lượt đo. Kết quả mô tả hiệu năng trong môi trường thử nội bộ trên cùng máy. Mức cải thiện quan sát được cần được đo lại khi triển khai qua Wi-Fi hoặc Internet tới máy chủ từ xa.",
        ],
    ),
    (
        "Slide 10  Số đo theo năm kích thước tệp",
        [
            "Slide tổng hợp năm kích thước là 10, 50, 100 và 500 MiB, cùng một tệp 1.358.121.652 byte, xấp xỉ 1,36 GB hay 1,26 GiB. Mỗi nhóm có năm lượt NORMAL và năm lượt OPTIMIZED. Sau số lượt n, bảng lần lượt ghi trung vị thời gian hoàn tất, CPU time và peak Java heap.",
            "Trong bộ đo này, trung vị thời gian OPTIMIZED cao hơn một chút ở nhóm 10 đến 100 MiB, rồi thấp hơn ở 500 MiB và 1,36 GB. CPU time của OPTIMIZED cao hơn ở bốn nhóm từ 10 đến 500 MiB và gần tương đương ở tệp lớn nhất. Cả hai chế độ đều dùng streaming, vì vậy heap của NORMAL cũng nhỏ so với kích thước tệp. Các slide tiếp theo phân tích riêng từng chỉ số.",
        ],
    ),
    (
        "Slide 11  Thời gian với tệp nhỏ và vừa",
        [
            "Với tệp 10 MiB, trung vị thời gian NORMAL là 1,474 giây và OPTIMIZED là 1,511 giây. Với 50 MiB, hai giá trị là 3,037 và 3,192 giây. Với 100 MiB, NORMAL mất 5,325 giây và OPTIMIZED mất 5,505 giây. Mỗi giá trị được tính từ năm lượt. Như vậy, chênh lệch trung vị ở ba kích thước này nằm trong khoảng 0,04 đến 0,18 giây và nghiêng về NORMAL.",
            "Multipart có thêm công việc tạo phiên, xin URL cho các part và hoàn tất phiên. Ở tệp nhỏ, phần thời gian tiết kiệm nhờ gửi đồng thời có thể chưa bù được chi phí này. Biểu đồ trình bày kết quả đo tổng thể, nên để quy chính xác bao nhiêu thời gian cho từng bước cần phân tích trace. Với nhóm 10 đến 100 MiB, bộ đo hiện tại chưa cho thấy lợi ích rút ngắn thời gian ổn định của OPTIMIZED.",
        ],
    ),
    (
        "Slide 12  Thời gian với tệp lớn",
        [
            "Với 500 MiB, trung vị thời gian giảm từ 22,095 giây của NORMAL xuống 21,497 giây của OPTIMIZED, tiết kiệm khoảng 0,60 giây hay 2,7%. Với tệp 1,36 GB, trung vị giảm từ 62,791 xuống 56,178 giây, tiết kiệm 6,61 giây hay 10,5%. Đây đều là trung vị của năm lượt mỗi chế độ, cùng một đường ADB.",
            "Nếu xét theo từng cặp chạy, OPTIMIZED nhanh hơn ở ba trên năm cặp 500 MiB và bốn trên năm cặp 1,36 GB. Với tệp 1,36 GB, thời gian trung bình của NORMAL là 63,792 giây, còn OPTIMIZED là 56,929 giây, giảm khoảng 10,76%. Con số 10,76% dùng trung bình, còn 10,5% trên slide dùng trung vị. Kết quả cho thấy lợi ích rõ hơn ở tệp lớn trong môi trường đã đo, còn mức cải thiện trên thiết bị và đường truyền khác cần được kiểm tra riêng.",
        ],
    ),
    (
        "Slide 13  CPU process theo kích thước tệp",
        [
            "Biểu đồ này thể hiện CPU time tích lũy của tiến trình Android. Ở 10 MiB, trung vị NORMAL là 1,25 giây và OPTIMIZED là 1,35 giây. Với 50 MiB là 3,04 và 3,48 giây. Với 100 MiB là 5,79 và 6,51 giây. Với 500 MiB là 25,12 và 27,41 giây. Với tệp 1,36 GB, hai chế độ gần tương đương, lần lượt 67,50 và 67,31 giây. Vì thế, bộ đo này cho thấy OPTIMIZED dùng nhiều CPU time hơn ở nhóm 10 đến 500 MiB, còn mức chênh ở tệp lớn nhất rất nhỏ.",
            "Khi gửi nhiều part đồng thời, ứng dụng quản lý nhiều request, kết nối và tác vụ hơn. Việc lập lịch, đồng bộ, xử lý header, ETag và các API điều khiển có thể làm tăng chi phí CPU. Công việc đọc và truyền toàn bộ số byte của tệp vẫn phải thực hiện. Gửi song song giúp chồng lấp thời gian chờ và có thể rút ngắn thời gian người dùng đợi, trong khi tổng thời gian CPU vẫn có thể tăng. Đây là đánh đổi cần xem cùng lợi ích về thời gian hoàn tất và khả năng tiếp tục sau gián đoạn.",
            "Nhiều luồng không bắt buộc CPU time luôn tăng. Kết quả còn phụ thuộc cách triển khai, tải hệ thống và kích thước tệp. Với 1,36 GB trong bộ đo này, OPTIMIZED có trung vị thời gian hoàn tất thấp hơn 10,5% trong khi CPU time gần như tương đương. Vì vậy, mục tiêu mà kết quả hiện tại hỗ trợ là rút ngắn thời gian gửi tệp lớn và phục hồi upload. Số liệu hiện tại chưa xác nhận lợi ích giảm CPU time trên mọi kích thước.",
            "CPU time cộng dồn công việc của các luồng trong tiến trình, nên có thể lớn hơn thời gian thực của lượt upload khi nhiều lõi cùng xử lý. Chỉ số này khác phần trăm sử dụng CPU tức thời và cũng chưa đủ để suy ra lượng pin tiêu thụ. Mỗi cặp thanh trên slide có thang riêng, vì vậy em đọc con số để so sánh giữa các kích thước. Logger đo toàn tiến trình Android trong khoảng upload, bao gồm cả công việc giao diện và ghi log.",
        ],
    ),
    (
        "Slide 14  Java heap theo kích thước tệp",
        [
            "Ban đầu, nhóm đã thử cách đọc toàn bộ nội dung tệp vào bộ nhớ rồi mới đưa dữ liệu vào request HTTP PUT, nhưng lượng bộ nhớ cần dùng tăng theo kích thước tệp. Trong log thử nghiệm của nhóm, phiên bản NORMAL cũ đã gặp lỗi OutOfMemoryError khi tải lên tệp 100 MiB.",
            "Để xử lý vấn đề đó, cả hai chế độ hiện tại đều dùng streaming. Ứng dụng tạo một buffer 64 KiB, đọc một phần dữ liệu vào buffer, ghi phần đó vào request, rồi tiếp tục dùng lại buffer cho đến khi hết tệp. Vì vậy, NORMAL hiện tại cũng có thể gửi tệp lớn mà không cần nạp toàn bộ tệp vào Java heap. Nó gửi bằng một request PUT duy nhất.",
            "OPTIMIZED dùng cách đọc theo luồng tương tự, nhưng chia tệp thành nhiều part và có thể gửi tối đa bốn part đồng thời. Điểm khác biệt chính của chế độ này là có thể đối soát với server và chỉ gửi tiếp các part còn thiếu sau khi bị gián đoạn.",
            "Do cả hai chế độ hiện tại đều đã dùng streaming, chúng em không kỳ vọng OPTIMIZED luôn có Java heap thấp hơn NORMAL. Số liệu đo cũng cho thấy heap của hai chế độ ở nhiều nhóm tệp khá gần nhau. Vì vậy, kết quả về bộ nhớ chứng minh lợi ích của streaming so với cách nạp toàn bộ tệp vào RAM.",
            "Trong bộ 50 lượt, trung vị peak Java heap OPTIMIZED ở tệp 50 MiB là 12,90 MiB và ở tệp 1,36 GB là 13,20 MiB. NORMAL ở hai kích thước đó lần lượt là 7,25 và 10,31 MiB. Những con số này minh họa việc xử lý tệp lớn với Java heap được kiểm soát. Peak Java heap là số được lấy mẫu và chưa bao gồm toàn bộ bộ nhớ native hay tổng RAM của tiến trình.",
        ],
    ),
    (
        "Slide 15  Tiếp tục sau gián đoạn",
        [
            "Để giải thích khả năng phục hồi upload, em lấy ví dụ một tệp 100 MiB được chia thành bốn part. Trước khi gửi, ứng dụng lưu upload ID, URI của tệp nguồn và kích thước part. Mỗi khi cần tiếp tục, app gọi API lấy danh sách part đã có trên MinIO. Nếu server xác nhận một part đã tồn tại, app giữ kết quả đó và chỉ xin URL để gửi các part còn thiếu. Nhờ vậy, app không phải mặc định truyền lại toàn bộ 100 MiB chỉ vì một thời điểm mạng hoặc backend gặp sự cố.",
            "Khi gặp lỗi kết nối hoặc HTTP 5xx tạm thời, app chờ rồi thử đối soát lại. Nếu ứng dụng bị đóng, người dùng mở lại và đăng nhập; từ đó app có thể tự tiếp tục phiên đã lưu. Phạm vi này có điều kiện: dữ liệu phiên ở backend và multipart object trên MinIO phải còn nguyên. HTTP 401 yêu cầu đăng nhập lại. Nếu phiên đã hết hạn hoặc bị xóa, không thể tiếp tục phiên cũ. Em dùng từ phục hồi trong các tình huống đã triển khai và kiểm thử, chứ không nói ứng dụng vượt qua mọi loại sự cố có thể xảy ra.",
        ],
    ),
    (
        "Slide 16  Kết luận và giới hạn",
        [
            "Fluxio đã triển khai streaming với buffer 64 KiB, multipart upload giới hạn tối đa bốn part đồng thời và cơ chế đối soát để tiếp tục sau gián đoạn. Download theo HTTP Range cũng đã được tích hợp vào nút Download. Hai bài thử download 100 MiB sau force-stop và ngắt mạng đều hoàn tất với SHA-256 khớp tệp nguồn.",
            "Về hiệu năng upload, bộ 50 lượt qua ADB cho thấy lợi ích về thời gian rõ nhất ở tệp 1,36 GB. Trung vị giảm từ 62,79 xuống 56,18 giây, tương đương 10,5%, trong khi CPU time gần tương đương. Ở nhóm 10 đến 100 MiB, chênh lệch thời gian nhỏ và nghiêng về NORMAL. CPU time và peak Java heap của OPTIMIZED không có lợi thế nhất quán ở mọi kích thước. Kết quả này gắn với emulator và đường ADB nội bộ. Bước tiếp theo là đo trên đường mạng tới máy chủ từ xa, thử trên điện thoại thật và đo hiệu năng download resume. Em xin kết thúc phần trình bày và sẵn sàng trả lời câu hỏi của thầy cô.",
        ],
    ),
]


def main():
    doc = Document()
    sec = doc.sections[0]
    sec.page_width = Inches(8.5)
    sec.page_height = Inches(11)
    sec.top_margin = Inches(0.75)
    sec.bottom_margin = Inches(0.75)
    sec.left_margin = Inches(0.82)
    sec.right_margin = Inches(0.82)

    styles = doc.styles
    normal = styles["Normal"]
    normal.font.name = "Arial"
    normal.font.size = Pt(11)
    normal.font.color.rgb = RGBColor(0, 0, 0)
    normal.paragraph_format.space_after = Pt(8)
    normal.paragraph_format.line_spacing = 1.24
    heading = styles["Heading 1"]
    heading.font.name = "Arial"
    heading.font.size = Pt(14)
    heading.font.bold = True
    heading.font.color.rgb = RGBColor(0, 0, 0)
    heading.paragraph_format.space_before = Pt(15)
    heading.paragraph_format.space_after = Pt(6)
    heading.paragraph_format.keep_with_next = True
    title = styles["Title"]
    title.font.name = "Arial"
    title.font.size = Pt(22)
    title.font.bold = True
    title.font.color.rgb = RGBColor(0, 0, 0)
    title.paragraph_format.space_after = Pt(9)

    doc.add_paragraph("Lời thuyết trình dự án Fluxio", style="Title")
    intro = doc.add_paragraph("Môn Tối ưu phần mềm di động. Bản lời thoại này đi theo đúng thứ tự 16 slide và được viết để có thể đọc trực tiếp khi tập nói. Những câu nêu giới hạn số liệu là một phần của lời thuyết trình, nên giữ lại khi trình bày.")
    intro.paragraph_format.space_after = Pt(14)

    for heading_text, paragraphs in SECTIONS:
        doc.add_paragraph(heading_text, style="Heading 1")
        for content in paragraphs:
            p = doc.add_paragraph(content)
            p.paragraph_format.widow_control = True
            p.paragraph_format.keep_together = True

    footer = sec.footer.paragraphs[0]
    footer.alignment = 2
    run = footer.add_run("Fluxio  •  Lời thuyết trình")
    run.font.name = "Arial"
    run.font.size = Pt(8)

    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    doc.save(OUTPUT)
    print(f"{OUTPUT}\n{len(SECTIONS)} slide sections")


if __name__ == "__main__":
    main()
