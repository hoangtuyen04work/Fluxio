from pathlib import Path
import json,hashlib
base=Path(__file__).resolve().parents[2]
out=base/'bq-final'
data=out/'bq-results'
s=json.loads((data/'summary.json').read_text(encoding='utf-8'))
def fmt(value,digits=2):return f"{value:.{digits}f}".replace('.',',')
runs=s['allRuns']
N,T,F=s['demo']
r=s['resume']
rows=[]
stats=[]
for k,pairs in sorted(runs.items(),key=lambda x:int(x[0])):
    for j,(a,b) in enumerate(pairs,1):
        for u in (a,b):
            pss=fmt(u['pssKiB']/1024) if 'pssKiB' in u else 'Chưa lấy'
            rows.append(f"| {k} | {u['flavor']} | {fmt(u['durationMs']/1000,3)} | {fmt(int(k)*1000/u['durationMs'])} | {u['cpuMs']} | {fmt(u['peakHeapBytes']/1048576)} | {pss} | {u['publications']} | {u['progressWrites']} | {u['confirmedParts']}/{u['parts']} |")
        delta=100*(1-b['durationMs']/a['durationMs'])
        comparison='giảm' if delta>0 else 'tăng'
        stats.append(f"- Tệp {k} MiB có thời gian tải {comparison} {fmt(abs(delta),1)}%. Dữ liệu của cặp {j} nằm trong [{a['file']}](bq-results/{a['file']}-lab.csv) và [{b['file']}](bq-results/{b['file']}-lab.csv).")
biggest=max(map(int,runs))
a,b=runs[str(biggest)][-1]
x,y=a['peakHeapBytes'],b['peakHeapBytes']
mem='tăng' if y>x else 'giảm'
report=f"""# Kết quả kiểm tra hai bản Fluxio trên Android

## Phạm vi và điều kiện

Hai APK benchmark trên cùng một máy ảo Android 14 API 34 x86_64, 2 lõi ảo, RAM 2.048 MiB, màn hình 720 × 1.440, kết xuất bằng phần mềm. Máy chủ thử Python chạy trên máy tính, nhận từng phần qua HTTP và xác minh SHA-256 theo đúng số phần, dung lượng và nội dung mẫu. Máy chủ không lưu tệp người dùng. Kết quả không mô tả tốc độ mạng di động, dịch vụ lưu trữ thật hoặc thiết bị vật lý.

Normal là bản đối chứng được xây dựng cho nghiên cứu. Cả hai dùng multipart và bộ đệm 64 KiB. Normal xử lý một phần mỗi lần và chép nguồn vào bộ nhớ đệm. Optimized FULL có thể đọc trực tiếp nếu nguồn cho phép định vị, dùng tối đa bốn tác vụ và điều tiết tiến độ. Tệp nguồn do ứng dụng tạo bên ngoài đồng hồ. Thời gian tải tính cả chuẩn bị nguồn, truyền, chờ mạng và hoàn tất.

## Tải mới không gây lỗi

Mỗi bản chạy đúng một lần cho từng dung lượng. Thứ tự chạy là Normal trước với 100 và 1.024 MiB, Optimized trước với 10 và 500 MiB. Mỗi dòng đều hoàn tất, không thử lại, không dùng lại dữ liệu cũ. Không ghép các lượt có lỗi hoặc các đợt thử trước vào bảng.

| MiB | Bản | Giây | MiB/s | CPU ms | Heap đỉnh MiB | PSS tại một thời điểm MiB | Lần phát | Ghi tạm | Xác nhận |
|---:|---|---:|---:|---:|---:|---:|---:|---:|---:|
{chr(10).join(rows)}

{chr(10).join(stats)}

Tốc độ hữu ích bằng dung lượng được xác nhận mới chia cho thời gian cả lượt. Mức giảm thời gian bằng 100 × (1 − thời gian Optimized / thời gian Normal). Ở tệp {biggest} MiB, đỉnh heap lấy mẫu {mem} từ {fmt(x/1048576)} lên {fmt(y/1048576)} MiB. Optimized bỏ được bản sao trên đĩa với nguồn mẫu. Không thể dùng lượng byte tránh ghi trên đĩa để suy ra lượng RAM tiết kiệm.

Heap phản ánh vùng nhớ Java/Kotlin và được lấy mẫu 100 ms. PSS là số đo từ dumpsys meminfo của tiến trình, có phân bổ phần bộ nhớ chia sẻ. Tệp có đuôi -pss.txt lưu đúng một lần đọc trong lúc truyền, không phải đỉnh hoặc trung bình. Mẫu PSS lấy gần thời điểm chụp ảnh, ở các mức tiến độ có thể khác nhau. Hai phép đo không đại diện cho cùng loại bộ nhớ. Thời gian CPU cũng có thể chồng lên thời gian chờ nên không cộng hai đại lượng.

Các kích thước dùng cách chia phần riêng. Hai bản cùng kích thước dùng cùng số phần. Không lấy chênh lệch giữa hai cỡ tệp để quy nguyên nhân cho một kỹ thuật. Số liệu mới chỉ đủ mô tả từng lần thử. Cần lặp và đảo thứ tự tại mỗi cỡ tệp trên điện thoại thật để đánh giá độ ổn định.

## Thử lỗi và phục hồi

- Máy chủ từ chối đúng một lần xin địa chỉ đầu tiên. Normal, TWO_WORKERS và FULL lần lượt mất {fmt(N['durationMs']/1000,3)}, {fmt(T['durationMs']/1000,3)} và {fmt(F['durationMs']/1000,3)} giây. Cả ba đều thử lại đúng một lần và xác nhận đủ 36 phần. Lịch thử lại khác nhau khiến kết quả này phụ thuộc vào cả chính sách xử lý lỗi.
- Optimized tạm dừng khi đã ghi {r['sent']} MiB vào luồng, dùng lại {r['reused']} MiB và gửi tiếp {r['remaining']} MiB. Kiểm thử đưa Activity xuống nền, xác minh có thêm phần được xác nhận, mở lại và tạo lại Activity. Không kiểm tra tự khởi chạy sau force-stop.
- Ảnh trực tiếp ở 500 MiB cho thấy 849/861 khung quá hạn tại thời điểm quan sát trên Optimized. Đây là số khung được báo trong thời gian bảng hiển thị. Máy ảo còn chậm khi vẽ và số khung trễ cao. Chưa đủ bằng chứng để khẳng định giao diện mượt hơn hoặc kết luận nguyên nhân duy nhất.
- Tên lịch sử đôi khi dùng MB hoặc GB cho các giá trị chia theo 1.024. Hãy dùng số byte CSV và đơn vị MiB, GiB trên bảng thực nghiệm. Một MiB bằng 1.048.576 byte.

## Kiểm tra bản dựng

Hai APK có mã gói riêng và chữ ký v2 hợp lệ. Mỗi bản đạt 46/46 kiểm thử đơn vị. Hai bài kiểm tra máy chủ thử xác minh quy tắc chia mẫu, phát hiện phần sai và từ chối hoàn tất thiếu dữ liệu. Dữ liệu từ các phép đo MinIO và tách M1 đến M6 trong các slide 8–23 thuộc các bản trước, chỉ dùng với đúng phạm vi của từng phép đo. Chưa chạy lại toàn bộ hệ thống Spring Boot và MinIO trên APK bàn giao.

"""
(out/'KET-QUA.md').write_text(report.replace('giảm từ '+fmt(x/1048576)+' lên','giảm từ '+fmt(x/1048576)+' xuống'),encoding='utf8')
