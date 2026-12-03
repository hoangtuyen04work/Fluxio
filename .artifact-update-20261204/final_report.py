from pathlib import Path
from docx import Document
from docx.oxml.ns import qn
from decimal import Decimal,ROUND_HALF_UP
import json
root=Path('D:/KMA/Fluxio/.artifact-update-20261204')
data=json.loads((root/'measured-data.json').read_text(encoding='utf-8'))
doc=Document(root/'updated-report.docx')
def fmt(v,n=3):return str(Decimal(str(v)).quantize(Decimal('1').scaleb(-n),rounding=ROUND_HALF_UP)).replace('.',',')
def put(p,t):
    if not p.runs:p.add_run(t)
    else:
        p.runs[0].text=t
        for r in p.runs[1:]:r.text=''
def cell(c,t):
    put(c.paragraphs[0],t)
    for p in c.paragraphs[1:]:c._tc.remove(p._p)
for i,g in enumerate(data[:5],1):
    for j,m in [(2,'NORMAL'),(3,'OPTIMIZED')]:
        a=g[m]
        cell(doc.tables[4].cell(i,j),f"{fmt(a['duration'])}\n({fmt(min(a['runs']))}–{fmt(max(a['runs']))})")
        cell(doc.tables[5].cell(i,j),fmt(a['cpu']))
        cell(doc.tables[6].cell(i,j),fmt(a['heap']))
        cell(doc.tables[12].cell(i,j),fmt(a['cpuPercent'])+' / '+fmt(a['mbps']))
cell(doc.tables[2].cell(6,1),'Bộ ổ D: dùng ADB reverse 127.0.0.1:9100; cặp 3 GiB trên ổ C: dùng 127.0.0.1:9000. NAT 10.0.2.2:9000 chỉ dùng trong khảo sát riêng.')
for p in doc.paragraphs:
    if 'Không nhân bản mẫu hoặc xem các giá trị mô phỏng là phép đo. ' in p.text:
        put(p,p.text.replace('Không nhân bản mẫu hoặc xem các giá trị mô phỏng là phép đo. ',''))
    if 'Không bổ sung hay tạo mẫu thứ 3–5. ' in p.text:
        put(p,p.text.replace('Không bổ sung hay tạo mẫu thứ 3–5. ',''))
    if p.text.startswith('“Hoạt động ổn định khi mạng không ổn định” được hỗ trợ'):
        put(p,'Khả năng phục hồi được xác nhận trong các kịch bản đã mô tả; cần phiên server, dữ liệu và quyền URI còn nguyên. Sau force-stop, người dùng mở app và đăng nhập. Luồng UI được đo dùng SharedPreferences/coroutine; Room/WorkManager là nền tảng trong mã. Chưa xác nhận E2EE, download song song, pin hoặc toàn bộ giao thức nghiệm thu.')
    if p.text.startswith('AppDiagnostics.recordUpload bắt đầu đồng hồ'):
        put(p,'AppDiagnostics.recordUpload bắt đầu đồng hồ trước khi gọi luồng tải lên và kết thúc khi luồng trả về hoặc báo lỗi. Thời gian đo bao gồm các API điều khiển, đọc và truyền nội dung, xác nhận hoàn tất; không phải chỉ thời gian socket gửi. Chọn tệp và kiểm tra SHA-256 nằm ngoài cửa sổ đo. Logger ghi một dòng upload-performance.csv mỗi lượt, liên kết với trace bằng runId. [8]')
u=doc.settings.element.find(qn('w:updateFields'))
if u is not None:u.set(qn('w:val'),'false')
doc.save(root/'final-report-candidate.docx')
print('Final report candidate saved with exact rounding and preserved Word fields.')
