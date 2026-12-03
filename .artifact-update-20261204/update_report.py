import csv, json, statistics, hashlib, sys
from pathlib import Path
from copy import deepcopy
from decimal import Decimal, ROUND_HALF_UP
from docx import Document
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.table import Table

ROOT=Path('D:/KMA/Fluxio')
WORK=ROOT/'.artifact-update-20261204'
SOURCE=WORK/'original-FLUXIO_Nhom_9_Bao_cao_Toi_uu_Tai_len_Android.docx'
files=['20261203-sizes-repeat2','20261203-136gb-after-fix','20261203-3gb-after-fix']
all_rows=[]
for folder in files:
    with (ROOT/'benchmark-logs'/folder/'verified-results.csv').open(encoding='utf-8-sig',newline='') as f:
        rows=list(csv.DictReader(f))
    for r in rows:
        assert r['status']=='SUCCESS' and r['sha256Matches'].lower()=='true' and r['objectSizeMatches'].lower()=='true'
        r['source']=folder
    all_rows.extend(rows)
assert len(all_rows)==20
sizes=[(10485760,'10 MiB',2),(52428800,'50 MiB',2),(104857600,'100 MiB',2),(524288000,'500 MiB',2),(1358121652,'1,36 GB',1),(3221225472,'3 GiB',1)]
data=[]
for size,label,n in sizes:
    g={'label':label,'bytes':size,'n':n,'storage':'C: Docker volume' if size==3221225472 else 'D: bind mount'}
    for mode in ['NORMAL','OPTIMIZED']:
        rows=[r for r in all_rows if int(r['fileSizeBytes'])==size and r['mode']==mode]
        assert len(rows)==n
        g[mode]={'n':n,'duration':statistics.mean(int(r['durationMillis']) for r in rows)/1000,
            'cpu':statistics.mean(int(r['processCpuMillis']) for r in rows)/1000,
            'cpuPercent':float(sum(Decimal(r['approxCpuPercent']) for r in rows)/n),
            'heap':statistics.mean(float(r['peakHeapBytes'])/1048576 for r in rows),
            'mbps':float(sum(Decimal(r['throughputMbps']) for r in rows)/n),
            'runs':[float(r['durationMillis'])/1000 for r in rows], 'runIds':[r['runId'] for r in rows]}
    g['reduction']=(g['NORMAL']['duration']-g['OPTIMIZED']['duration'])/g['NORMAL']['duration']*100
    g['cpuReduction']=(g['NORMAL']['cpu']-g['OPTIMIZED']['cpu'])/g['NORMAL']['cpu']*100
    data.append(g)
(WORK/'measured-data.json').write_text(json.dumps(data,ensure_ascii=False,indent=2),encoding='utf-8')
if '--data-only' in sys.argv:
    print('Recomputed aggregates from raw milliseconds and decimal CSV fields.')
    sys.exit(0)

def fmt(v,n=3):
    return str(Decimal(str(v)).quantize(Decimal('1').scaleb(-n),rounding=ROUND_HALF_UP)).replace('.',',')

doc=Document(SOURCE)
ps=list(doc.paragraphs)
ts=list(doc.tables)
def put(p,text):
    # Scoped edit: retain paragraph properties, run properties and hyperlinks/fields.
    assert not p._p.xpath('.//w:fldChar | .//w:instrText'), 'Use caption helper for fields'
    runs=p.runs
    if runs:
        runs[0].text=text
        for run in runs[1:]: run.text=''
    else: p.add_run(text)
def caption(i,suffix):
    # Keep the existing SEQ field between the two runs.
    target=next(r for r in ps[i].runs if r.text.startswith('. '))
    target.text='. '+suffix
def cell(c,text):
    put(c.paragraphs[0],text)
    for p in c.paragraphs[1:]:
        c._tc.remove(p._p)

updates={
116:'Để đánh giá đóng góp của giải pháp, báo cáo so sánh NORMAL dùng một PUT và streaming với OPTIMIZED dùng multipart, streaming và phục hồi phiên. Bộ số liệu mới ngày 03/12/2026 gồm 20 lượt đo: 2 lượt mỗi chế độ ở 10, 50, 100, 500 MiB; 1 lượt mỗi chế độ ở 1,36 GB và 3 GiB. Các bài phục hồi lịch sử được trình bày riêng. Đây là tổng hợp log đã có, không phải các lượt đo mới thực hiện khi biên soạn báo cáo. [9]–[13]',
247:'Bộ 10–500 MiB và cặp 1,36 GB dùng cùng profile ADB reverse tới MinIO cổng 9100, dữ liệu đặt trên bind mount ổ D:, backend cổng 8082. Cặp 3 GiB dùng ADB reverse cổng 9000, backend 8080 và Docker volume trên ổ C:. Chỉ đối chiếu NORMAL/OPTIMIZED trong cùng profile; không gộp 3 GiB với ổ D: thành một đường cong hiệu năng chung. Khảo sát NAT/ADB 500 MiB trước đó là thí nghiệm riêng. [9]–[11]',
258:'3.2.2 Bộ đo mới và số mẫu thực tế',
259:'Bộ 10, 50, 100 và 500 MiB lấy toàn bộ 16 dòng trong benchmark-logs/20261203-sizes-repeat2/verified-results.csv: mỗi kích thước có 2 NORMAL và 2 OPTIMIZED. Thứ tự ở mỗi kích thước là NORMAL 1, OPTIMIZED 1, OPTIMIZED 2, NORMAL 2; không có lượt làm nóng riêng. Cặp 1,36 GB lấy thêm 2 dòng cùng ổ D: trong 20261203-136gb-after-fix/verified-results.csv. [9]',
260:'Các bảng dùng trung bình cộng của đúng các lượt đã đo. Với 10–500 MiB, n=2 cho mỗi chế độ; với 1,36 GB, n=1. Bảng thời gian kèm min–max của các lượt thực tế. Không nhân bản mẫu hoặc xem các giá trị mô phỏng là phép đo. Số mẫu nhỏ chưa đủ đánh giá p95, độ ổn định hoặc ý nghĩa thống kê.',
261:'Cả 18 lượt thuộc profile ổ D: đều SUCCESS, object đúng kích thước và SHA-256 khớp nguồn. Tính cả cặp 3 GiB riêng biệt, 20/20 lượt trong các đợt được báo cáo có kết quả xác minh hợp lệ. Đây là kết quả của các đợt này, chưa phải tỷ lệ thành công tổng thể của hệ thống. [9], [10]',
263:'Bộ 3 GiB sau sửa đường truyền gồm 1 NORMAL và 1 OPTIMIZED, cùng APK, đường ADB reverse và lưu trữ ổ C:. NORMAL mất 85,251 s, OPTIMIZED mất 78,137 s. Không có lượt làm nóng riêng. Hai lượt này thay thế số liệu 3 GiB trước sửa đường truyền trong phần kết quả chính; không cộng các lượt cũ vào số mẫu mới. [10]',
268:'Nguồn: verified-results.csv của 20261203-sizes-repeat2 và 20261203-136gb-after-fix. Mỗi ô là trung bình (min–max); n là số lượt mỗi chế độ. Tất cả thuộc profile ổ D:. Cột giảm = (T_NORMAL − T_OPTIMIZED) / T_NORMAL × 100%; số âm nghĩa là OPTIMIZED chậm hơn. [9]',
269:'Ở 10, 50 và 100 MiB, OPTIMIZED chậm hơn trung bình lần lượt 0,231 s, 0,140 s và 0,332 s. Ở 500 MiB, thời gian giảm từ 15,742 xuống 14,837 s, tương đương 5,75%. Cặp 1,36 GB giảm từ 43,275 xuống 37,771 s, tương đương 12,72%; mỗi chế độ chỉ có một lượt nên đây là so sánh mô tả.',
270:'Multipart có thêm các bước tạo phiên, xin URL part và hoàn tất; với tệp nhỏ, chi phí này có thể bù hết lợi ích truyền đồng thời. Đây là cách giải thích phù hợp với quan sát, chưa phải phép tách riêng từng nguyên nhân. Không suy ra một ngưỡng kích thước tối ưu cố định từ hai lượt mỗi chế độ.',
271:'Với 1,36 GB, thông lượng ghi nhận là 251,068 Mbps ở NORMAL và 287,654 Mbps ở OPTIMIZED. CPU time tương ứng là 26,352 s và 3,303 s. Không sử dụng n=1 để công bố độ tin cậy thống kê hoặc bảo đảm mức tăng tốc cho những lượt tiếp theo. [9]',
274:'Nguồn và n giống Bảng 3.3. CPU time là trung bình chênh lệch Process.getElapsedCpuTime(), đổi mili giây sang giây; đây là thời gian CPU của toàn bộ process, không phải thời gian chờ upload. CPU (%) và Mbps bổ sung tại Phụ lục B.1. [9]',
275:'Trong bộ đo mới trên ổ D:, CPU time trung bình của OPTIMIZED thấp hơn NORMAL ở cả năm kích thước. Kết quả ghi nhận mức giảm chi phí CPU trong cấu hình này; chưa tách riêng ảnh hưởng của transport, streaming và số worker. Không suy ra mức tiêu thụ năng lượng từ CPU time.',
276:'Ở 500 MiB, CPU time giảm từ 7,291 s xuống 1,405 s (80,74%), trong khi thời gian upload chỉ giảm 5,75%. CPU được giải phóng không đồng nghĩa đường truyền nhanh tương ứng: các request vẫn chia sẻ đường dữ liệu, máy chủ và lưu trữ. Ở 1,36 GB, CPU time giảm 87,47% với một mẫu mỗi chế độ.',
279:'Nguồn và n giống Bảng 3.3. Mỗi giá trị là trung bình các peak Java heap của từng lượt, lấy mẫu khoảng 100 ms; không phải tổng RAM, RSS/PSS hoặc peak của toàn bộ nhóm. [9]',
280:'Peak Java heap trung bình của OPTIMIZED cao hơn NORMAL trong cả năm nhóm. Ví dụ, 500 MiB là 13,035 so với 7,800 MiB; 1,36 GB là 12,627 so với 8,873 MiB. So sánh cùng chế độ giữa các kích thước chỉ mang tính mô tả vì số mẫu ít và trạng thái heap có thể khác nhau.',
285:'Nguồn: benchmark-logs/20261203-3gb-after-fix/verified-results.csv và summary.json, ngày 03/12/2026. Một lượt mỗi chế độ; OPTIMIZED có 96 part 32 MiB, tối đa bốn part đồng thời. Cùng APK và lưu trữ ổ C:, ADB reverse cổng 9000. [10]',
288:'Thời gian NORMAL là 85,251 s, OPTIMIZED là 78,137 s: giảm 7,114 s, tương đương 8,34%. Thông lượng là 302,282 và 329,803 Mbps. Đây là thời gian toàn lượt đo trong ứng dụng, gồm cả điều khiển phiên và complete; xác minh checksum được thực hiện ngoài cửa sổ đo.',
289:'CPU time của NORMAL/OPTIMIZED lần lượt là 53,572/16,846 s, CPU trung bình 62,840/21,560%. Peak Java heap lần lượt 10,589/12,908 MiB. Vì vậy, kết quả này thể hiện CPU time thấp hơn nhưng Java heap cao hơn ở OPTIMIZED; không đồng nhất CPU time với thời gian thực hoặc tổng RAM.',
290:'Mỗi chế độ chỉ có một mẫu; cặp 3 GiB chưa chứng minh độ ổn định giữa nhiều lượt, chưa có thử gián đoạn trong chính đợt này. Nguồn là tệp tổng hợp toàn byte 0. Lưu trữ ổ C: khác bộ 10 MiB–1,36 GB trên ổ D:, nên không dùng các điểm này để quy riêng tác động của kích thước tệp.',
317:'Giới hạn chung gồm emulator cùng host, số mẫu nhỏ, chưa đo điện thoại thật, pin, nhiệt độ hoặc mạng Internet tới máy chủ từ xa. Bộ 3 GiB dùng toàn byte 0 và lưu trữ khác bộ ổ D:. Khảo sát NAT/ADB 500 MiB là đợt lịch sử riêng. Peak heap lấy mẫu chưa phải tổng RAM; các lượt thành công được báo cáo chưa xác định tỷ lệ lỗi tổng thể.',
319:'Bộ mới ghi nhận OPTIMIZED chậm hơn NORMAL ở 10–100 MiB (n=2 mỗi chế độ), giảm thời gian 5,75% ở 500 MiB (n=2) và 12,72% ở 1,36 GB (n=1). CPU time giảm ở cả năm nhóm ổ D:, còn peak Java heap cao hơn. Cặp 3 GiB riêng trên ổ C: giảm thời gian 8,34% với n=1 mỗi chế độ; mọi object trong 20 lượt đều đúng kích thước và SHA-256.',
323:'Bộ số liệu mới gồm 20 lượt đo thực tế. Trên ổ D:, OPTIMIZED giảm thời gian 5,75% ở 500 MiB và 12,72% ở 1,36 GB, nhưng chậm hơn ở 10–100 MiB. CPU time thấp hơn ở cả năm kích thước; peak Java heap cao hơn NORMAL, vốn cũng streaming. Các nhóm 10–500 MiB có n=2 mỗi chế độ, 1,36 GB có n=1; kết quả chưa xác định một tỷ lệ tăng tốc chung. [9]',
324:'Hai lượt 3 GiB sau sửa đường truyền đều đúng kích thước và SHA-256. Trên profile ổ C: riêng, NORMAL mất 85,251 s, OPTIMIZED 78,137 s, giảm 8,34% với một lượt mỗi chế độ. Các bài phục hồi lịch sử cho thấy khả năng dùng lại part và download tiếp tục đúng dữ liệu sau những sự cố được mô tả. [10], [12], [13]',
335:'[9]\tFluxio, bộ đo mới 03/12/2026: verified-results.csv trong benchmark-logs/20261203-sizes-repeat2/ (16 lượt) và 20261203-136gb-after-fix/ (2 lượt cùng ổ D:). Quy tắc tổng hợp: Phụ lục B.1.',
336:'[10]\tFluxio, cặp 3 GiB sau sửa đường truyền, 03/12/2026: benchmark-logs/20261203-3gb-after-fix/summary.json và verified-results.csv (2 lượt).',
348:'B.1 Bộ đo mới trên ổ D: ngày 03/12/2026',
349:'Nguồn gốc: benchmark-logs/20261203-sizes-repeat2/verified-results.csv gồm 16 dòng, mỗi chế độ 2 lượt ở 10, 50, 100, 500 MiB. Tệp benchmark-logs/20261203-136gb-after-fix/verified-results.csv có 2 dòng, mỗi chế độ 1 lượt cho 1.358.121.652 byte. Không bổ sung hay tạo mẫu thứ 3–5. Lượt NORMAL 39,257 s trước đó dùng ổ C: không thuộc cặp 1,36 GB này.',
350:'Lấy trung bình cộng trên các dòng gốc của đúng nhóm kích thước, chế độ và profile. Thời gian/CPU đổi ms sang s; peakHeapBytes chia 1.048.576 để ra MiB, rồi lấy trung bình peak từng lượt. CPU (%) và Mbps là trung bình các giá trị từng lượt, không tính lại bằng tỷ số giữa các trung bình đã làm tròn. Min–max chỉ dùng các mẫu trong nhóm. Dấu phẩy thập phân và quy tắc làm tròn nhất quán được dùng khi trình bày.',
351:'Tỷ lệ giảm thời gian = (T_NORMAL − T_OPTIMIZED) / T_NORMAL × 100%, với T là trung bình. Thông lượng mỗi lượt = S × 8 / (T_ms × 1000) Mbps. CPU (%) mỗi lượt = CPU_ms / T_ms × 100%. Bộ 10–500 MiB chạy thứ tự N1–O1–O2–N2, không warmup riêng; mọi kết quả đều giữ nguyên. Trong đợt này tính năng chép File ID đã tắt sau mẫu 2 để tránh clipboard làm gián đoạn thao tác; thao tác ngoài cửa sổ đo.',
353:'Nguồn: benchmark-logs/20261203-3gb-after-fix/summary.json và verified-results.csv. Kích thước nguồn 3.221.225.472 byte, một NORMAL và một OPTIMIZED; 96 part 32 MiB, tối đa 4 part. Cả hai dùng ADB reverse và Docker volume ổ C:.',
356:'Tỷ lệ giảm thời gian = (85,251 − 78,137) / 85,251 × 100% = 8,34%. Hai mẫu chỉ là một cặp mô tả; không dùng các lượt cũ 668–732 s vào bộ mới. Một số object thử đã được dọn sau khi lưu log, checksum và metadata; hồ sơ phép đo không cam kết object vẫn tồn tại trên hệ lưu trữ.',
}
for i,t in updates.items(): put(ps[i],t)
caption(267,'Thời gian hoàn tất; trung bình (min–max), giây')
caption(273,'CPU time của process; trung bình, giây')
caption(278,'Peak Java heap; trung bình, MiB')

# Existing native Word tables, with their cell and paragraph formatting retained.
cell(ts[2].cell(5,1),'Bộ ổ D: http://10.0.2.2:8082/; cặp 3 GiB: http://10.0.2.2:8080/.')
cell(ts[2].cell(6,1),'Bộ ổ D: ADB reverse 127.0.0.1:9100; cặp 3 GiB ổ C:: 127.0.0.1:9000. NAT 10.0.2.2:9000 chỉ dùng trong khảo sát riêng.')
evidence=[['03/12: bộ lặp 2','10, 50, 100, 500 MiB','2 lượt mỗi chế độ/mỗi size; 16 lượt; ADB reverse, ổ D:.'],['03/12: cặp 1,36 GB','1.358.121.652 byte','1 lượt mỗi chế độ; 2 lượt; ADB reverse, ổ D:.'],['03/12: cặp 3 GiB','3.221.225.472 byte','1 lượt mỗi chế độ; 2 lượt; ADB reverse, ổ C:.'],['Khảo sát và phục hồi','500 MiB (đường mạng); 100 MiB (phục hồi)','NAT n=1, ADB n=2 mỗi chế độ trong đợt riêng; phục hồi ngày 29/11.']]
for i,row in enumerate(evidence,1):
    for j,v in enumerate(row): cell(ts[3].cell(i,j),v)
for i,g in enumerate(data[:5],1):
    for t in [ts[4],ts[5],ts[6]]: cell(t.cell(i,1),str(g['n']))
    for j,mode in [(2,'NORMAL'),(3,'OPTIMIZED')]:
        m=g[mode]
        cell(ts[4].cell(i,j),f"{fmt(m['duration'])}\n({fmt(min(m['runs']))}–{fmt(max(m['runs']))})")
        cell(ts[5].cell(i,j),fmt(m['cpu']))
        cell(ts[6].cell(i,j),fmt(m['heap']))
    cell(ts[4].cell(i,4),fmt(g['reduction'],2))
g=data[5]
for i,mode in enumerate(['NORMAL','OPTIMIZED'],1):
    m=g[mode]
    vals=[mode+' 1',fmt(m['duration']),fmt(m['mbps']),fmt(m['cpu']),fmt(m['heap'])]
    for j,v in enumerate(vals): cell(ts[7].cell(i,j),v)
ts[7]._tbl.remove(ts[7].rows[3]._tr)
cell(ts[10].cell(2,1),'Hai lượt 3 GiB mới đúng độ dài và checksum.')
cell(ts[10].cell(4,1),'Thời gian giảm 5,75% ở 500 MiB (n=2) và 12,72% ở 1,36 GB (n=1).')

# Append CPU% / throughput in the existing appendix style, without introducing a new main-text caption.
heading=deepcopy(ps[344]._p)
ps[351]._p.addnext(heading)
from docx.text.paragraph import Paragraph
hp=Paragraph(heading,doc._body)
put(hp,'CPU trung bình (%) và thông lượng (Mbps) của bộ ổ D:')
tbl_el=deepcopy(ts[5]._tbl)
heading.addnext(tbl_el)
at=Table(tbl_el,doc._body)
headers=['Tệp','n / chế độ','NORMAL\nCPU (%) / Mbps','OPTIMIZED\nCPU (%) / Mbps']
for j,v in enumerate(headers):cell(at.cell(0,j),v)
for i,g in enumerate(data[:5],1):
    vals=[g['label'],str(g['n'])]+[fmt(g[m]['cpuPercent'])+' / '+fmt(g[m]['mbps']) for m in ['NORMAL','OPTIMIZED']]
    for j,v in enumerate(vals):cell(at.cell(i,j),v)
note=deepcopy(ps[350]._p);tbl_el.addnext(note)
put(Paragraph(note,doc._body),'Các chỉ số còn lại nằm ở Bảng 3.3–3.5. Tệp 1,36 GB có đúng 1.358.121.652 byte; MiB dùng 2^20 byte, GiB dùng 2^30 byte. CPU (%) đo toàn process; heap không phải tổng RAM. Mỗi lượt của bộ mới đều có failedEvents=0 và object được xác minh kích thước, SHA-256.')

# Mark fields for refresh; Word will update the TOC/page references on the staged copy.
settings=doc.settings.element
u=settings.find(qn('w:updateFields'))
if u is None: u=OxmlElement('w:updateFields');settings.append(u)
u.set(qn('w:val'),'true')
out=WORK/'updated-report.docx'
doc.save(out)
print(json.dumps({'output':str(out),'runs':len(all_rows),'groups':len(data),'updatedParagraphs':len(updates),'newTables':1},ensure_ascii=False))
