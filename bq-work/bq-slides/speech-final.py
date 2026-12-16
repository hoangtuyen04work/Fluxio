from pathlib import Path
import json
tmp=Path(__file__).resolve().parent
target=tmp.parents[1]/'bq-final'
data=json.loads((target/'bq-results/summary.json').read_text(encoding='utf-8'))
a,t,b=data['demo']
r=data['resume']
v=data['verify']
def secs(row):
    return f"{row['durationMs']/1000:.3f}".replace('.',',')
def fmt(n):
    return str(n).replace('.',',')
slides=(tmp/'speech30.txt').read_text(encoding='utf-8-sig').strip().split('#')
slides[1]=slides[1].replace('Tối ưu hiệu năng truyền tải tệp tin trong ứng dụng Android','Nghiên cứu và tối ưu hiệu năng truyền tải tệp tin dung lượng lớn trên nền tảng Android')
slides[2]=slides[2].replace('8,25',r['sent']).replace('7 MiB',r['reused']+' MiB').replace('1,25 MiB',r['delta']+' MiB')
slides[3]=slides[3].replace('Ảnh bên phải là nơi chọn cấu hình trên Optimized. Các chi phí đang phân tích thuộc bản Normal.','Chỉ vào cấu hình Normal ở bên phải.')
slides[8]=slides[8].replace('Các phép đo được thực hiện trên máy ảo Android 14, API 34, có hai lõi CPU ảo.', 'Chúng em sử dụng máy ảo Android 14, API 34 với hai lõi CPU ảo. Bài 36 MiB giúp quan sát cơ chế trong thời gian ngắn. Ở slide 26, em sẽ so thêm tệp lớn hơn trên hai bản bàn giao.')
slides[24]=f'''Demo 1. Đọc biểu đồ kết hợp
@Chọn Thực nghiệm Android trên Normal. Chọn 36 MiB, bật Thử lỗi HTTP 503 rồi Chạy thử. Chạy lại trên Optimized với TWO_WORKERS và FULL. Mỗi lần chỉ chạy một lượt.
Máy chủ thử từ chối đúng lần xin địa chỉ đầu tiên. Khi Fluxio đang đợi, tốc độ gửi có thể bằng 0. Sau đó, ô vàng biểu thị phần đang gửi. Ô xanh là phần đã có xác nhận.
Các cột xanh cho biết tốc độ gửi trong từng khoảng khoảng nửa giây. Đường vàng lấy trung bình theo thời gian trong ba giây gần nhất. Khi tốc độ giảm, cột thấp xuống trước, còn đường vàng phản ứng chậm hơn vì vẫn tính cả những mẫu trước đó.
@Chỉ thang MiB/s tự điều chỉnh theo từng máy. Kiểm tra khung trễ, heap và CPU. Khi đủ 36 phần, mở chi tiết M1–M6 rồi Xuất CSV.
'''.replace('từng khoảng khoảng nửa giây','mỗi khoảng lấy mẫu, thường là nửa giây')
slides[25]=f'''Demo 1. Đối chiếu hai bản sau lỗi 503
@Đọc số vừa chạy trước. Giới thiệu ba cột là dữ liệu của lần kiểm tra đã lưu. Mỗi cấu hình có một lượt.
Cả ba lượt đều nhận đủ 36 xác nhận và cùng thử lại một lần. Normal chép thêm 36 MiB vào bộ nhớ đệm, ghi tạm 144 lần và phát tiến độ {a['publications']} lần. Với FULL, hai bộ đếm đầu về 0, còn số lần phát tiến độ là {b['publications']}.
Normal mất {secs(a)} giây. Optimized với hai tác vụ mất {secs(t)} giây, còn bốn tác vụ mất {secs(b)} giây. Lịch thử lại lần lượt là 5.000, {t['scheduledWaitMs']} và {b['scheduledWaitMs']} mili giây. Hai giá trị cuối khác nhau do phần chờ ngẫu nhiên cộng vào mức cơ sở 500 mili giây.
Thời gian hoàn tất bao gồm cả lúc chờ và nhiều cơ chế đã thay đổi cùng lúc. Để đánh giá tệp lớn, tiếp theo em sẽ tắt lỗi.
$Xem normal-lab.csv, two-lab.csv và optimized-lab.csv trong bq-results của gói bàn giao.
'''
x,y=data['allRuns'][str(v['size'])][-1]
slides[26]=f'''Thực nghiệm tải lên theo dung lượng
@Chọn dung lượng bằng nút Tệp mẫu. Dùng số ghi trước cho tệp lớn nếu thời gian trên lớp có hạn. {data['large_note']}
Bài này dùng hai APK vừa trình diễn. Chúng em giữ nguyên máy chủ thử, tắt 503 và chạy từng bản. Mỗi cỡ tệp có kích thước phần riêng. Khi đọc bảng, ta so hai bản trên cùng một dòng.
{data['large_text']} Ở cặp cuối của tệp {v['size']} MiB, Normal chép thêm {v['size']} MiB còn Optimized đọc trực tiếp. Hai bản đều nhận đủ {v['count']} xác nhận.
Nếu chênh lệch thay đổi giữa các dòng, ta chưa thể quy hết cho dung lượng tệp. Số phần, thời gian chờ phản hồi, bộ nhớ đệm và tải của máy ảo đều có thể ảnh hưởng. Giới hạn 5 GiB trên máy chủ ứng dụng cần một phép thử riêng.
$Bảng dùng thời gian hoàn tất và lượng xác nhận mới. Xem bq-results/summary.json cùng các tệp CSV có tên bắt đầu bằng run.
'''
slides[27]=f'''Demo 2. Tạm dừng, bấm Home và tiếp tục
@Trở lại 36 MiB, chọn FULL và tắt 503. Bấm Home khi đang truyền, xem thông báo rồi quay lại. Chọn Tạm dừng sau vài ô xanh, giữ máy chủ thử đang chạy.
Thông báo tính tiến độ theo các phần đã xác nhận. Trong ứng dụng, thanh tiến độ còn tính dữ liệu đang gửi. Điều này giải thích vì sao hai tỷ lệ có thể khác nhau.
Trong lượt mở đầu, Fluxio đã ghi {r['sent']} MiB vào luồng gửi. Trong đó, {r['reused']} MiB đã được xác nhận. Ta chưa thể coi phần chênh lệch là dữ liệu bị mất.
@Bấm Tiếp tục, tránh nút Hủy. Xuất hai dòng và kiểm tra reusedBytes cùng attemptedBytes.
Fluxio dùng lại {r['reused']} MiB và gửi tiếp {r['remaining']} MiB, vừa đủ 36 MiB. Nếu thời điểm tạm dừng thay đổi, hai số này cũng thay đổi. Điều cần kiểm tra là số phần đã xác nhận và tổng dung lượng khi hoàn tất.
$Dữ liệu của lượt tạm dừng và lượt tiếp tục cùng nằm trong resume-lab.csv.
'''
slides[28]=f'''Demo 3. Tự tính tốc độ từ CSV
@Chọn FULL, tắt 503, chạy mới hoặc mở tệp {v["file"]}-lab.csv đã lưu. Dùng mã lượt và trạng thái COMPLETED để tìm đúng dòng.
Em xin kiểm tra số đo trên một lượt tải đầy đủ. Trong ví dụ, mã bắt đầu bằng {v['id']}. Lượt này không thử lại, không dùng lại dữ liệu và nhận đủ {v['count']} phần.
Lấy {v['size']} MiB chia cho {v['seconds']} giây ta được {v['speed']} MiB mỗi giây. Đây là lượng dữ liệu mới được xác nhận trên mỗi giây, tính từ lúc chuẩn bị nguồn cho tới khi kết thúc.
Con số này có thể thấp hơn đỉnh cột xanh. Cột xanh chỉ đo dữ liệu ghi vào luồng gửi trong một lát. Tổng thời gian còn gồm mở tệp, xin địa chỉ và chờ máy chủ xác nhận. Khi tải tiếp, ta cần trừ dữ liệu dùng lại trước khi tính tốc độ.
'''
slides[30]=slides[30].replace('Fluxio giữ 7 MiB dù bộ đếm gửi đã vượt 8 MiB.',f"Fluxio giữ {r['reused']} MiB trong {r['sent']} MiB đã ghi vào luồng gửi.")
slides[30]=slides[30].replace('Bước tiếp theo là',data['conclusion']+' Bước tiếp theo là')
slides[24]+='Hai ảnh được chụp ở những thời điểm khác nhau. Ảnh hai tác vụ ghi 63 trên 63 khung quá hạn. Máy ảo xử lý giao diện còn chậm. Muốn so độ mượt, phải đo cùng khoảng thời gian và lặp lại trên điện thoại thật.\n'
slides[26]=slides[26].replace('Nếu chênh lệch thay đổi giữa các dòng, ta chưa thể quy hết cho dung lượng tệp. Số phần, thời gian chờ phản hồi, bộ nhớ đệm và tải của máy ảo đều có thể ảnh hưởng. Giới hạn 5 GiB trên máy chủ ứng dụng cần một phép thử riêng.', 'Riêng tệp 500 MiB, thời gian giảm 48,8% và số lần ghi tạm giảm từ 2.000 về 0. Trong khi đó, heap đỉnh tăng từ 8,49 lên 9,39 MiB. Bộ nhớ đệm trên đĩa và heap là hai tài nguyên khác nhau. Muốn biết nguyên nhân, nhóm cần theo dõi cấp phát bộ nhớ khi từng tác vụ đang chạy.')
out='#'.join(slides)
(tmp/'speech-final.txt').write_text(out,encoding='utf8')
script=(tmp/'speech30.py').read_text(encoding='utf-8-sig').replace("tmp.parents[1]/'bq-presentation'/'Fluxio-Nhom-9-Loi-thuyet-trinh.docx'","tmp.parents[1]/'bq-final'/'Fluxio-Loi-thuyet-trinh.docx'").replace('speech30.txt','speech-final.txt')
script=script.replace('Lời thuyết trình về tối ưu tải tệp trên Android với Fluxio','Lời thuyết trình về tối ưu tải tệp lớn trên Android với Fluxio').replace('8,25',r['sent']).replace('7 MiB?',r['reused']+' MiB?').replace('273 ms',str(r['stop'])+' ms').replace('704 ms hoặc 720 ms',f"{b['scheduledWaitMs']} ms hoặc {t['scheduledWaitMs']} ms").replace('204 và 220 ms',f"{b['scheduledWaitMs']-500} và {t['scheduledWaitMs']-500} ms").replace('bq-work/ANDROID_LAB.md','HUONG-DAN.md').replace('bq-results/bq-lab-5e6fa660','bq-results').replace(r'.\bq-work\bq_device_fixture.py',r'.\bq_device_fixture.py').replace('tại thư mục gốc Fluxio','tại thư mục bàn giao').replace('Phòng thử dùng tệp mẫu và máy chủ HTTP riêng.', 'Mở Tệp mẫu để chọn 10, 36, 100, 500 MiB hoặc 1 GiB. Chọn 36 MiB để demo nhanh.').replace('ngày 16/12/2026','của nhóm')
script=script.replace("doc.save(target)", """qa('Vì sao không kết luận ứng dụng đã tiết kiệm RAM','Khi tải 500 MiB, Android báo PSS khoảng 60,53 MiB trên Normal và 63,89 MiB trên Optimized. Hai số được lấy ở hai thời điểm, mỗi bản chỉ có một mẫu. PSS tính cả phần bộ nhớ dùng chung được phân bổ cho tiến trình. Heap trên biểu đồ chỉ là một phần bộ nhớ. Kết quả chắc chắn là Fluxio đã tránh một bản sao trên đĩa với nguồn mẫu hỗ trợ định vị.')
doc.save(target)""")
exec(compile(script,'speech30.py','exec'))
