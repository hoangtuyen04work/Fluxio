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
            "Để có điểm đối chiếu, giao diện cho chọn hai chế độ. Chế độ NORMAL gửi cả tệp bằng một request PUT. Tuy nhiên, bản NORMAL hiện tại vẫn đọc tệp theo luồng với buffer 64 KiB. Nó không nạp toàn bộ tệp vào RAM. Điều quan trọng cần phân biệt là NORMAL có một request lớn và không có cơ chế tiếp tục upload từ phần đã gửi. Nếu request bị hỏng, người dùng phải bắt đầu lượt upload mới.",
            "Chế độ OPTIMIZED cũng đọc theo luồng, nhưng chia tệp thành các part 32 MiB. Ứng dụng có thể gửi tối đa bốn part đồng thời và quản lý trạng thái của từng part. Sau khi có sự cố, ứng dụng lấy danh sách part đã được server xác nhận rồi gửi những part còn thiếu. Như vậy, giá trị của phương án này nằm ở khả năng kiểm soát công việc và phục hồi. Bốn part chạy cùng lúc không có nghĩa tốc độ sẽ gấp bốn, vì chúng vẫn chia sẻ cùng đường truyền và cùng tài nguyên của emulator, host và MinIO.",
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
            "Kỹ thuật đầu tiên là streaming. Thay vì tạo một mảng byte có kích thước bằng tệp, ứng dụng mở nguồn dữ liệu và đọc dần bằng buffer 64 KiB. Kỹ thuật thứ hai là chunking: ứng dụng tính offset và độ dài của từng part 32 MiB. Đây là ranh giới logic của công việc upload; nó không có nghĩa mỗi part được giữ nguyên 32 MiB trong RAM. Bên trong một part, dữ liệu vẫn được đọc và gửi qua buffer nhỏ.",
            "Kỹ thuật thứ ba là xử lý bất đồng bộ có giới hạn. Coroutine cho phép nhiều part có thời gian chờ mạng chồng lấp nhau. Semaphore chỉ cho tối đa bốn part hoạt động cùng lúc. Nếu không có giới hạn, ứng dụng có thể tạo quá nhiều request và tài nguyên đi kèm. Nếu giới hạn quá thấp, khả năng tận dụng kết nối có thể giảm. Cấu hình bốn part là cấu hình của bản demo hiện tại; để kết luận đó là giá trị tốt nhất cần thêm một thí nghiệm đối chứng cùng điều kiện giữa các mức concurrency.",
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
            "Để đánh giá upload, ứng dụng ghi một dòng CSV cho mỗi lượt chạy. Dòng này có chế độ upload, kích thước tệp, thời gian toàn lượt, thời gian CPU của tiến trình, peak Java heap và trạng thái kết thúc. Một file trace khác ghi chi tiết các bước như gửi part, nhận lỗi và đối soát sau sự cố. Trong phần biểu đồ, em chỉ lấy các lượt có trạng thái thành công. Các lượt thất bại được dùng để nghiên cứu phục hồi nhưng không đưa thời gian thất bại vào median của lượt hoàn tất.",
            "Em xin giải thích ba chỉ số dễ bị nhầm. Thời gian toàn lượt là thời gian thực từ khi bắt đầu đến khi hoàn tất, nên bao gồm cả chờ mạng và các request điều khiển. CPU process là tổng thời gian CPU mà tiến trình Android dùng; nó không phải phần trăm CPU. Peak Java heap là mức heap Java cao nhất trong các lần lấy mẫu, không phải tổng RAM hay RSS của tiến trình. Khi có nhiều lượt trong một nhóm, slide dùng median, tức giá trị ở giữa sau khi sắp xếp. Median giảm ảnh hưởng của một giá trị quá lớn, nhưng không thể biến những lượt chạy khác điều kiện thành phép thử đối chứng hoàn toàn công bằng.",
        ],
    ),
    (
        "Slide 9  Cấu hình máy ảo để đo",
        [
            "Các phép đo trong bài dùng Android Emulator tên Medium_Phone, chạy Android API 37 trên kiến trúc x86_64. Cấu hình máy ảo có bốn lõi CPU và RAM 4096 MiB. Màn hình 1080 nhân 2400 pixel, mật độ 420 dpi. Backend chạy trên máy host; PostgreSQL và MinIO chạy trong Docker. Trong emulator, địa chỉ 10.0.2.2 được dùng để truy cập dịch vụ trên host.",
            "Em trình bày cấu hình này để mọi người biết số liệu đến từ đâu. Emulator không phải một điện thoại vật lý: nó dùng chung tài nguyên với máy host, và mạng từ emulator tới MinIO có thể chịu ảnh hưởng bởi các lớp ảo hóa và tải hệ thống. Các lượt trong CSV được ghi ở nhiều thời điểm, không phải tất cả đều chạy trên cùng bản APK và một cấu hình mạng được khóa cố định. Vì vậy em dùng số liệu để mô tả những gì đã quan sát, chứ không khẳng định mức tăng tốc sẽ giống nhau trên điện thoại thật.",
        ],
    ),
    (
        "Slide 10  Số đo theo năm kích thước tệp",
        [
            "Slide này tổng hợp năm kích thước: 10, 50, 100 và 500 MiB, cùng một tệp có 1.358.121.652 byte, xấp xỉ 1,3 GB. Mỗi bên của bảng là một chế độ upload. Chữ n là số lượt thành công, sau đó lần lượt là median thời gian hoàn thành, median CPU process và median peak Java heap. Ở 10 MiB, NORMAL có ba lượt còn OPTIMIZED chỉ có một. Ở 100 MiB, số lượt lần lượt là năm và mười ba. Với tệp lớn nhất, mỗi chế độ chỉ có một lượt. Số mẫu không cân bằng là giới hạn quan trọng của bảng này.",
            "Nếu nhìn vào toàn bộ bảng, ta thấy thời gian không đổi theo một hướng duy nhất. Có nhóm OPTIMIZED nhanh hơn và có nhóm chậm hơn. Median CPU process của OPTIMIZED thấp hơn ở cả năm nhóm, nhưng đây vẫn là kết quả quan sát từ các lượt lịch sử khác điều kiện. Riêng số heap 63,2 MiB của NORMAL ở 50 MiB cần đọc cẩn thận. Nó là median của đúng hai lượt: một lượt bản cũ khoảng 119,3 MiB và một lượt sau khoảng 7,1 MiB. Em không lấy giá trị đó để khẳng định OPTIMIZED luôn tiết kiệm RAM hơn.",
        ],
    ),
    (
        "Slide 11  Thời gian với tệp nhỏ và vừa",
        [
            "Ở nhóm 10 MiB, thời gian median của NORMAL là 10,4 giây, còn OPTIMIZED là 10,0 giây. Hai con số khá gần nhau và OPTIMIZED chỉ có một lượt, nên em xem như chưa có chênh lệch đáng kết luận. Với 50 MiB, số liệu hiện có là 50,4 giây cho NORMAL và 43,5 giây cho OPTIMIZED. Một lần nữa, phía OPTIMIZED chỉ có một lượt nên cần đo thêm trước khi nói phương án nào nhanh hơn.",
            "Đến 100 MiB, bức tranh đổi chiều. Median NORMAL là 42,7 giây, còn OPTIMIZED là 71,9 giây. Trong nhóm OPTIMIZED còn có hai lượt ở điều kiện mạng chậm kéo dài khoảng 434 và 520 giây. Điều này cho thấy thời gian hoàn thành chịu ảnh hưởng rất lớn bởi đường truyền và điều kiện thử. Nhiều part cùng chạy không bảo đảm một tệp sẽ xong nhanh hơn. Vì thế, khi đọc biểu đồ, em chỉ so sánh các số đang có và không đưa ra kết luận rằng OPTIMIZED luôn tăng tốc độ tải lên.",
        ],
    ),
    (
        "Slide 12  Thời gian với tệp lớn",
        [
            "Ở tệp 500 MiB, median thời gian là 262,5 giây cho NORMAL và 382,3 giây cho OPTIMIZED. Nếu chỉ nhìn cặp median này, multipart chậm hơn. Nhưng NORMAL ở nhóm đó mới có hai lượt, một lượt khoảng 161 giây và lượt kia khoảng 364 giây. Biên độ khác nhau lớn như vậy cho thấy kết quả có thể bị tác động mạnh bởi thời điểm và điều kiện chạy.",
            "Với tệp khoảng 1,3 GB, một lượt NORMAL hoàn thành trong 942,3 giây, còn một lượt OPTIMIZED hoàn thành trong 519,4 giây. Kết quả đó đáng chú ý vì cho thấy ứng dụng có thể xử lý tệp rất lớn, đồng thời trong cặp này OPTIMIZED nhanh hơn. Tuy nhiên, mỗi chế độ chỉ có đúng một lượt. Em không biến một cặp đó thành tuyên bố rằng multipart luôn nhanh hơn ở tệp lớn. Để nói về tốc độ một cách đáng tin hơn, cần chạy lặp nhiều lần trong cùng điều kiện và xen kẽ thứ tự hai chế độ.",
        ],
    ),
    (
        "Slide 13  CPU process theo kích thước tệp",
        [
            "Biểu đồ này chuyển từ câu hỏi tệp xong nhanh đến câu hỏi ứng dụng đã dùng bao nhiêu thời gian CPU. Trong các nhóm đã ghi nhận, median CPU process của OPTIMIZED đều thấp hơn NORMAL. Ở 100 MiB là 15,5 so với 22,8 giây. Ở 500 MiB là 44,0 so với 109,9 giây. Với tệp khoảng 1,3 GB là 129,3 so với 221,3 giây. Đây là xu hướng có lợi cho mục tiêu giảm chi phí xử lý phía ứng dụng khi tệp tăng kích thước.",
            "Tuy vậy, CPU process không được nhầm với tỷ lệ sử dụng CPU theo thời gian thực. Một lượt upload có thể kéo dài vì chờ mạng nhưng dùng CPU ít. Mỗi hàng trên slide dùng thang bar riêng để dễ so sánh NORMAL với OPTIMIZED ở cùng kích thước; không được dùng độ dài bar để so sánh giữa hai hàng kích thước khác nhau. Vì điều kiện thử và bản ứng dụng chưa được giữ cố định ở mọi lượt, em gọi đây là xu hướng trong bộ log hiện tại, chưa phải mức giảm CPU đã được xác nhận cho mọi thiết bị.",
        ],
    ),
    (
        "Slide 14  Java heap theo kích thước tệp",
        [
            "Ở biểu đồ bộ nhớ, điều em muốn chứng minh là ứng dụng có thể xử lý tệp lớn mà heap Java không tăng theo đúng kích thước tệp. Một lượt OPTIMIZED đã tải lên tệp khoảng 1,3 GB với peak Java heap đo được 12,8 MiB. Tệp 500 MiB có median heap OPTIMIZED khoảng 9,4 MiB. Những giá trị này phù hợp với thiết kế streaming, vì ứng dụng đọc những buffer nhỏ thay vì giữ nguyên tệp trong heap.",
            "Tuy nhiên, không nên nói OPTIMIZED giảm RAM so với NORMAL. Bản NORMAL hiện tại cũng dùng streaming. Ở 100 MiB, median heap là 7,5 MiB cho NORMAL và 9,2 MiB cho OPTIMIZED. Ở 500 MiB là 8,6 và 9,4 MiB. Riêng hàng 50 MiB có một lượt NORMAL bản cũ dùng heap cao, khiến median của hai lượt thành 63,2 MiB; con số đó không đại diện tốt cho bản hiện tại. Ngoài ra, peak Java heap không bao gồm toàn bộ bộ nhớ native hay RAM hệ thống, nên kết luận của em chỉ giới hạn ở chỉ số đã đo.",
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
            "Tóm lại, Fluxio đã triển khai streaming với buffer có giới hạn, multipart upload có concurrency giới hạn và cơ chế đối soát part để tiếp tục sau gián đoạn. Download theo HTTP Range cũng đã được tích hợp vào nút Download. Hai bài thử download 100 MiB sau force-stop và sau ngắt mạng đều hoàn tất đúng dữ liệu. Về upload, log ghi nhận ứng dụng hoàn thành cả tệp khoảng 1,3 GB, và median CPU process của OPTIMIZED thấp hơn NORMAL trong năm nhóm kích thước đang có.",
            "Kết luận cần giữ đúng phạm vi dữ liệu: OPTIMIZED không luôn hoàn thành nhanh hơn và cũng không luôn có peak Java heap thấp hơn NORMAL. Các lượt đo khác nhau về số mẫu, thời điểm và có thể khác điều kiện mạng. Vì vậy, bước tiếp theo là chạy các cặp thử có kiểm soát trên cùng APK, cùng file, cùng cấu hình mạng, rồi lặp đủ số lần. Nhóm cũng cần đo hiệu năng download resume và thử trên điện thoại thật nếu muốn khái quát ra ngoài emulator. Em xin kết thúc phần trình bày và sẵn sàng trả lời câu hỏi của thầy cô.",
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
