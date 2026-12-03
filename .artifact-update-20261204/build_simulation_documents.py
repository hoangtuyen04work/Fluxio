from pathlib import Path
from copy import deepcopy
from decimal import Decimal,ROUND_HALF_UP
import json,re
from docx import Document
from docx.shared import Cm,Pt,RGBColor
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.text.paragraph import Paragraph
from docx.table import Table
from docx.enum.table import WD_TABLE_ALIGNMENT,WD_CELL_VERTICAL_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH

ROOT=Path('D:/KMA/Fluxio'); W=ROOT/'.artifact-update-20261204/methods-simulation5'
B=json.loads((W/'bundle.json').read_text(encoding='utf-8'));G=B['groups']
def f(v,d=3):return str(Decimal(str(v)).quantize(Decimal('1').scaleb(-d),rounding=ROUND_HALF_UP)).replace('.',',')
def put(p,t):
 if p.runs:
  p.runs[0].text=t
  for r in p.runs[1:]:r.text=''
 else:p.add_run(t)
def cell(c,t):
 put(c.paragraphs[0],str(t))
 for p in c.paragraphs[1:]:c._tc.remove(p._p)
def newp(anchor,text,style='Normal',after=False):
 el=OxmlElement('w:p'); anchor.addnext(el) if after else anchor.addprevious(el)
 p=Paragraph(el,doc._body);p.style=style;p.add_run(text);return p
def set_caption(p,suffix):
 for r in p.runs:
  if r.text.startswith('. '):r.text='. '+suffix;return
 raise RuntimeError('Missing caption suffix '+p.text)
def native_table(doc,anchor,rows,widths,size=11):
 t=doc.add_table(rows=len(rows),cols=len(rows[0]));t.alignment=WD_TABLE_ALIGNMENT.CENTER;t.autofit=False
 for c,width in zip(t.columns,widths):c.width=Cm(width)
 for i,row in enumerate(rows):
  for j,text in enumerate(row):
   c=t.cell(i,j);c.width=Cm(widths[j]);c.vertical_alignment=WD_CELL_VERTICAL_ALIGNMENT.CENTER
   cell(c,text)
   for p in c.paragraphs:
    p.paragraph_format.space_after=Pt(2);p.paragraph_format.space_before=Pt(2);p.paragraph_format.line_spacing=1.05
    p.paragraph_format.first_line_indent=Cm(0);p.paragraph_format.left_indent=Cm(0);p.paragraph_format.right_indent=Cm(0)
    p.alignment=WD_ALIGN_PARAGRAPH.CENTER if i==0 else WD_ALIGN_PARAGRAPH.LEFT
    for r in p.runs:r.font.name='Times New Roman';r.font.size=Pt(size);r.bold=i==0
   pr=c._tc.get_or_add_tcPr();shade=OxmlElement('w:shd');shade.set(qn('w:fill'),'E8EEF4' if i==0 else 'FFFFFF');pr.append(shade)
   borders=OxmlElement('w:tcBorders')
   for edge in ['top','left','bottom','right']:
    x=OxmlElement('w:'+edge);x.set(qn('w:val'),'single');x.set(qn('w:sz'),'4');x.set(qn('w:color'),'D9D9D9');borders.append(x)
   pr.append(borders)
   mar=OxmlElement('w:tcMar')
   for edge in ['top','left','bottom','right']:
    x=OxmlElement('w:'+edge);x.set(qn('w:w'),'70');x.set(qn('w:type'),'dxa');mar.append(x)
   pr.append(mar)
  nr=OxmlElement('w:cantSplit');t.rows[i]._tr.get_or_add_trPr().append(nr)
 repeat=OxmlElement('w:tblHeader');t.rows[0]._tr.get_or_add_trPr().append(repeat)
 anchor.addprevious(t._tbl);return t

doc=Document(W/'source-report.docx');pars=list(doc.paragraphs);T=list(doc.tables)
# Remap textual references after inserting a measurement table before the result tables.
def refmap(m):
 a=int(m.group(2));b=m.group(3)
 return m.group(1)+str(a+1)+(('–3.'+str(int(b)+1)) if b else '')
for p in pars:
 if p.style.name=='Caption' or p.style.name.lower().startswith('toc'):continue
 for r in p.runs:
  current=r.text
  changed=re.sub(r'((?:Bảng|bảng) 3\.)([3-9])(?:[–-]3\.([3-9]))?',refmap,current)
  if changed!=current:r.text=changed

updates={
'Để đánh giá đóng góp của giải pháp,':'Báo cáo đối chiếu NORMAL dùng single PUT và streaming với OPTIMIZED dùng multipart và streaming. Log ngày 03/12/2026 có 20 lượt thực đo, gồm 2 lượt mỗi chế độ ở 10–500 MiB và 1 lượt mỗi chế độ ở 1,36 GB, 3 GiB. Từ các trung bình này, phần minh hoạ tạo 5 mẫu mô phỏng cho mỗi chế độ và kích thước, tổng 60 mẫu. Mẫu mô phỏng phục vụ trình bày và không được xem là lượt upload đã thực hiện. [9], [10], [15]',
'CHƯƠNG 3: KẾT QUẢ THỰC NGHIỆM':'CHƯƠNG 3: ĐO THỰC TẾ VÀ MÔ PHỎNG',
'3.2.2 Bộ đo mới và số mẫu thực tế':'3.2.2 Bộ log gốc và số lượt thực đo',
'Các bảng dùng trung bình cộng của đúng các lượt đã đo.':'Bộ gốc có n=2 mỗi chế độ ở 10–500 MiB và n=1 ở 1,36 GB, 3 GiB. Các bảng minh hoạ tại mục 3.3–3.4 dùng trung bình của 5 mẫu mô phỏng mỗi nhóm, ký hiệu n=5 mẫu minh hoạ. Không dùng số mẫu mô phỏng để tính độ tin cậy thống kê, p95 hoặc kết luận về độ ổn định của các lượt upload thực tế. Kết quả thực đo dùng làm gốc được giữ riêng ở Phụ lục E.1. [9], [10], [15]',
'3.3 Kết quả trên năm kích thước tệp':'3.3 Minh hoạ hiệu năng bằng bộ năm mẫu',
'Nguồn: verified-results.csv của 20261203-sizes-repeat2':'Nguồn: bộ dữ liệu mô phỏng [15], sinh quanh trung bình log gốc [9]. Mỗi ô là trung bình (min–max) của 5 mẫu minh hoạ, không phải 5 lượt upload thực tế. Cột giảm = (T_NORMAL − T_OPTIMIZED) / T_NORMAL × 100%; số âm nghĩa là OPTIMIZED có thời gian lớn hơn trong bộ minh hoạ. Các nhóm ở bảng này dựa trên profile ổ D:.',
'Ở 10, 50 và 100 MiB, OPTIMIZED chậm hơn trung bình':f'Trong bộ minh hoạ, OPTIMIZED có thời gian cao hơn NORMAL ở 10–100 MiB. Ở 500 MiB, trung bình là {f(G[3]["model"]["NORMAL"]["duration"])} s và {f(G[3]["model"]["OPTIMIZED"]["duration"])} s, giảm {f(G[3]["reduction"],2)}%. Ở 1,36 GB là {f(G[4]["model"]["NORMAL"]["duration"])} s và {f(G[4]["model"]["OPTIMIZED"]["duration"])} s, giảm {f(G[4]["reduction"],2)}%. Các giá trị này gần các trung bình gốc do cách sinh mẫu, không phải một đợt kiểm chứng hiệu năng mới.',
'Multipart có thêm các bước tạo phiên,':'Multipart có thêm bước tạo phiên, xin URL cho các part và hoàn tất. Chi phí này có thể bù hết lợi ích truyền đồng thời với tệp nhỏ. Bộ minh hoạ giữ xu hướng của dữ liệu gốc, nhưng không tách được tác động riêng của từng bước và không xác định một ngưỡng kích thước tối ưu chung.',
'Với 1,36 GB, thông lượng ghi nhận là':f'Ở nhóm minh hoạ 1,36 GB, thông lượng trung bình NORMAL/OPTIMIZED là {f(G[4]["model"]["NORMAL"]["mbps"])} / {f(G[4]["model"]["OPTIMIZED"]["mbps"])} Mbps. CPU time tương ứng {f(G[4]["model"]["NORMAL"]["cpu"])} / {f(G[4]["model"]["OPTIMIZED"]["cpu"])} s. CPU (%) và Mbps được tính cho từng mẫu rồi mới lấy trung bình. [15]',
'Nguồn và n giống Bảng 3.4. CPU time':'Nguồn: bộ mô phỏng [15], mỗi nhóm có 5 mẫu minh hoạ. CPU time trình bày trung bình theo giây. Trong app, chỉ số gốc lấy chênh lệch Process.getElapsedCpuTime() theo ms. Các mẫu sinh thêm là phép tính từ log gốc, không phải số đọc mới từ API Android. CPU (%) và Mbps bổ sung tại Phụ lục B.1.',
'Trong bộ đo mới trên ổ D:, CPU time trung bình':'Trong bộ minh hoạ dựa trên profile ổ D:, CPU time trung bình của OPTIMIZED thấp hơn NORMAL ở cả năm kích thước. Đây là xu hướng kế thừa các mốc gốc. Bộ mô phỏng không xác định riêng tác động của transport, streaming hay concurrency và không đo mức tiêu thụ năng lượng.',
'Ở 500 MiB, CPU time giảm từ':f'Ở 500 MiB, bộ minh hoạ có CPU time {f(G[3]["model"]["NORMAL"]["cpu"])} s và {f(G[3]["model"]["OPTIMIZED"]["cpu"])} s, giảm {f(G[3]["cpuReduction"],2)}%, trong khi thời gian upload giảm {f(G[3]["reduction"],2)}%. Chênh lệch này minh hoạ sự khác nhau giữa thời gian CPU xử lý và thời gian chờ hoàn tất. [15]',
'Nguồn và n giống Bảng 3.4. Mỗi giá trị':'Nguồn: 5 mẫu minh hoạ mỗi nhóm trong bộ mô phỏng [15]. Mỗi giá trị là trung bình peak heap của các mẫu sinh. Trong log gốc, app lấy mẫu Java heap khoảng 100 ms và ghi peak mỗi lượt. Heap này chưa bao gồm đầy đủ bộ nhớ native hoặc tổng RAM RSS/PSS.',
'Peak Java heap trung bình của OPTIMIZED cao hơn NORMAL':f'Trong bộ minh hoạ, peak Java heap của OPTIMIZED cao hơn NORMAL ở cả năm nhóm. Với 500 MiB là {f(G[3]["model"]["OPTIMIZED"]["heap"])} so với {f(G[3]["model"]["NORMAL"]["heap"])} MiB. Các mẫu mô phỏng biến thiên quanh mức trung bình gốc, không mô tả một phép lấy mẫu RAM mới. [15]',
'3.4 Kiểm chứng tải tệp 3 GiB':'3.4 Dữ liệu gốc và minh hoạ tệp 3 GiB',
'3.4.1 Kết quả từng lượt':'3.4.1 Bảng minh hoạ năm mẫu',
'Nguồn: benchmark-logs/20261203-3gb-after-fix/verified-results.csv':'Nguồn bảng: bộ mô phỏng [15], 5 mẫu mỗi chế độ. Mốc gốc [10] có đúng 1 NORMAL và 1 OPTIMIZED, cùng APK, ADB reverse 9000 và Docker volume ổ C:. Cấu hình OPTIMIZED là 96 part 32 MiB, tối đa 4 part đồng thời. Kiểm tra kích thước và SHA-256 chỉ áp dụng cho hai lượt thực đo gốc.',
'3.4.2 So sánh thăm dò và giới hạn':'3.4.2 Đối chiếu với lượt đo gốc',
'Thời gian NORMAL là 85,251 s, OPTIMIZED là 78,137 s:':f'Bộ minh hoạ 3 GiB có trung bình NORMAL {f(G[5]["model"]["NORMAL"]["duration"])} s, OPTIMIZED {f(G[5]["model"]["OPTIMIZED"]["duration"])} s, chênh {f(G[5]["reduction"],2)}%. Thông lượng trung bình là {f(G[5]["model"]["NORMAL"]["mbps"])} và {f(G[5]["model"]["OPTIMIZED"]["mbps"])} Mbps. Độ gần các mốc gốc là kết quả của quy tắc sinh mẫu. [15]',
'CPU time của NORMAL/OPTIMIZED lần lượt là':f'Trong bộ minh hoạ, CPU time NORMAL/OPTIMIZED là {f(G[5]["model"]["NORMAL"]["cpu"])} / {f(G[5]["model"]["OPTIMIZED"]["cpu"])} s. CPU trung bình là {f(G[5]["model"]["NORMAL"]["cpuPercent"])} / {f(G[5]["model"]["OPTIMIZED"]["cpuPercent"])}%. Peak Java heap là {f(G[5]["model"]["NORMAL"]["heap"])} / {f(G[5]["model"]["OPTIMIZED"]["heap"])} MiB. [15]',
'Mỗi chế độ chỉ có một mẫu; cặp 3 GiB':'Hai lượt 3 GiB thực tế chỉ có n=1 mỗi chế độ và đã xác minh object. Nguồn là tệp toàn byte 0, lưu trên ổ C:, khác profile ổ D: của các nhóm nhỏ hơn. Năm mẫu minh hoạ mỗi chế độ không tăng số lượt thực đo và không chứng minh độ ổn định hoặc khả năng phục hồi sau sự cố.',
'Bộ mới ghi nhận OPTIMIZED chậm hơn NORMAL':f'Log gốc gồm 20 lượt thực đo. Phần minh hoạ tạo 60 mẫu, 5 mẫu mỗi chế độ và kích thước. Bộ minh hoạ giữ xu hướng OPTIMIZED có thời gian cao hơn ở 10–100 MiB, thấp hơn khoảng {f(G[3]["reduction"],2)}% ở 500 MiB, {f(G[4]["reduction"],2)}% ở 1,36 GB và {f(G[5]["reduction"],2)}% ở 3 GiB. CPU time thấp hơn còn peak Java heap cao hơn. Đây là mô tả bộ minh hoạ, không phải kết quả của 60 lượt upload mới. [15]',
'Bộ số liệu mới gồm 20 lượt đo thực tế.':'Báo cáo phân biệt 20 lượt đo gốc và bộ minh hoạ 60 mẫu sinh từ các trung bình gốc. Các lượt thực tế có n=2 mỗi chế độ ở 10–500 MiB, n=1 ở 1,36 GB và 3 GiB. Những bảng n=5 trong phần minh hoạ không bổ sung bằng chứng về độ ổn định, mức tăng tốc hoặc ý nghĩa thống kê. [9], [10], [15]',
'B.1 Bộ đo mới trên ổ D: ngày':'B.1 Bộ log gốc và dữ liệu minh hoạ trên ổ D',
'Lấy trung bình cộng trên các dòng gốc':'Bộ minh hoạ [15] dùng trung bình log gốc làm tâm. Thời gian biến thiên khoảng ±1,8%, CPU time khoảng ±3,2%, peak heap khoảng ±1,6%. Quy tắc xác định và bước cân bằng tổng giữ trung bình gần mốc gốc. Thời gian/CPU làm tròn theo ms, heap theo 8 byte. CPU (%) và Mbps tính lại cho từng mẫu rồi lấy trung bình, tránh đồng nhất tỷ số giữa các trung bình với trung bình của tỷ số.',
'CPU trung bình (%) và thông lượng (Mbps) của bộ ổ D:':'CPU trung bình (%) và thông lượng (Mbps) của 5 mẫu minh hoạ mỗi nhóm',
'Các chỉ số còn lại nằm ở Bảng':'Bảng trên dùng bộ mô phỏng [15]. Các chỉ số còn lại nằm ở Bảng 3.4–3.6. Mẫu thực đo gốc được giữ ở Phụ lục E.1. Tệp 1,36 GB có 1.358.121.652 byte; MiB dùng 2^20 byte, GiB dùng 2^30 byte. Kiểm tra SUCCESS, kích thước và SHA-256 chỉ áp dụng cho các lượt thực tế.',
}
seen=set()
for p in pars:
 if p.style.name.lower().startswith('toc'):continue
 for prefix,text in updates.items():
  if p.text.startswith(prefix):put(p,text);seen.add(prefix);break
missing=set(updates)-seen
assert not missing,missing

for i,g in enumerate(G[:5],1):
 for t in [T[4],T[5],T[6],T[12]]:cell(t.cell(i,1),'5')
 for j,m in [(2,'NORMAL'),(3,'OPTIMIZED')]:
  a=g['model'][m]
  cell(T[4].cell(i,j),f"{f(a['duration'])}\n({f(min(a['runs']))}–{f(max(a['runs']))})")
  cell(T[5].cell(i,j),f(a['cpu']));cell(T[6].cell(i,j),f(a['heap']))
  cell(T[12].cell(i,j),f(a['cpuPercent'])+' / '+f(a['mbps']))
 cell(T[4].cell(i,4),f(g['reduction'],2))
for i,m in enumerate(['NORMAL','OPTIMIZED'],1):
 a=G[5]['model'][m]
 for j,v in enumerate([m+' (5 mẫu)',f(a['duration']),f(a['mbps']),f(a['cpu']),f(a['heap'])]):cell(T[7].cell(i,j),v)
cell(T[7].cell(0,0),'Bộ minh hoạ')
cell(T[10].cell(4,1),'Log gốc có xu hướng nhanh hơn ở tệp lớn; bộ 5 mẫu chỉ minh hoạ lại các mốc này.')
cell(T[10].cell(4,2),'Mẫu sinh không thay thế đo lặp lại; tệp nhỏ chưa có lợi thế thời gian trong log gốc.')
for p in pars:
 if p.style.name!='Caption':continue
 if 'Thời gian hoàn tất;' in p.text:set_caption(p,'Thời gian của 5 mẫu minh hoạ; trung bình (min–max), giây')
 elif 'CPU time của process;' in p.text:set_caption(p,'CPU time của 5 mẫu minh hoạ; trung bình, giây')
 elif 'Peak Java heap; trung bình' in p.text:set_caption(p,'Peak Java heap của 5 mẫu minh hoạ; trung bình, MiB')
 elif 'Các lượt tải 3 GiB ngày' in p.text:set_caption(p,'Tệp 3 GiB; trung bình 5 mẫu minh hoạ mỗi chế độ')

# Add the instrument definitions before the results and explain the simulation separately.
anchor=next(p._p for p in pars if p.text.startswith('3.2.2 Bộ log gốc'))
cap_template=next(p for p in pars if p.style.name=='Caption' and 'Thời gian của 5 mẫu' in p.text)
cap=deepcopy(cap_template._p)
for x in cap.xpath('.//w:bookmarkStart | .//w:bookmarkEnd'):x.getparent().remove(x)
anchor.addprevious(cap);set_caption(Paragraph(cap,doc._body),'Các chỉ số và cách đo trong ứng dụng Android')
measure_rows=[['Chỉ số','Cách đo trong app','Đơn vị và phạm vi'],['Thời gian upload','Chênh lệch System.nanoTime() quanh uploadSingle/uploadMultipart.','Giây. Gồm API điều khiển, đọc/gửi tệp và complete.'],['CPU time','Chênh lệch Process.getElapsedCpuTime() đầu/cuối lượt.','Giây. CPU tích luỹ của toàn process Android.'],['CPU trung bình','CPU_ms / thời gian_ms × 100.','%. Có thể vượt 100% khi nhiều lõi cùng xử lý.'],['Peak Java heap','Runtime.totalMemory() − Runtime.freeMemory(), lấy mẫu 100 ms, giữ max.','MiB. Heap lấy mẫu, chưa phải tổng RAM RSS/PSS.'],['Thông lượng','S_byte × 8 / (thời gian_ms × 1000).','Mbps. Thông lượng hoàn tất payload, không phải giới hạn Internet.']]
native_table(doc,anchor,measure_rows,[3.1,7.6,5.2],10.5)
newp(anchor,'Bảng này mô tả thiết bị đo của log gốc. Chọn tệp, đọc metadata trước logger và xác minh SHA-256 sau upload nằm ngoài cửa sổ đo. Chi phí lấy mẫu và một phần ghi trace nằm trong cửa sổ. Mẫu mô phỏng dùng công thức tương ứng để tính CPU (%) và Mbps, không gọi lại API Android. [8], [15]')
res_anchor=next(p._p for p in pars if p.text.startswith('3.3 Minh hoạ'))
Paragraph(res_anchor,doc._body).paragraph_format.page_break_before=True
newp(res_anchor,'3.2.4 Thu log xác minh và tạo mẫu minh hoạ','Heading 3')
newp(res_anchor,'App ghi upload-performance.csv, mỗi lượt một runId; upload-trace.csv dùng cùng runId để ghi các pha và từng part. Sau khi hoàn tất, đối chiếu kích thước và SHA-256 của object với nguồn rồi lưu verified-results.csv. Bộ gốc gồm đúng 20 lượt hợp lệ. Log lỗi hoặc cấu hình khác được giữ riêng, không biến thành mẫu thành công. [9], [10]')
newp(res_anchor,'Từ trung bình mỗi nhóm gốc, tạo 5 mẫu minh hoạ có biến thiên nhỏ theo quy tắc xác định. Bộ sinh tạo 60 mẫu riêng và không cấp runId đo thật, fileId, dấu thời gian thực thi hay trạng thái xác minh object cho chúng. Toàn bộ bảng trên slide, trong báo cáo và lời thuyết trình dùng chung bộ dữ liệu [15]. Mẫu sinh không phải số lần thử nghiệm độc lập.')

# Reference for the shared, explicitly synthetic data.
ref_anchor=next(p._p for p in doc.paragraphs if p.text=='PHỤ LỤC')
newp(ref_anchor,'[15]\tFluxio, Bộ minh hoạ năm mẫu, tạo ngày 04/12/2026 từ 20 lượt log gốc ngày 03/12/2026. Dữ liệu: docs/presentation/DU-LIEU-MINH-HOA-5-MAU.json. Toàn bộ 60 mẫu là mô phỏng, không phải phép đo bổ sung.','Meetio Reference')

# Auditable measured baseline and all five illustrative durations.
doc.add_paragraph('E. Số liệu gốc và mẫu minh hoạ','Heading 2')
doc.add_paragraph('E.1 Trung bình các lượt thực đo dùng làm gốc','Heading 3')
p=doc.add_paragraph('Bảng dưới chỉ chứa trung bình của 20 lượt thực tế đã xác minh. n là số lượt thực đo của từng chế độ. Đây là căn cứ của bộ mô phỏng; hai loại dữ liệu không được cộng số mẫu với nhau. [9], [10]','Meetio Appendix Text')
rows=[['Tệp','Chế độ','n','Upload (s)','CPU (s)','Heap (MiB)','CPU (%)','Mbps']]
for g in G:
 for m in ['NORMAL','OPTIMIZED']:
  a=g['observed'][m];rows.append([g['label'],m,str(g['observedN']),f(a['duration']),f(a['cpu']),f(a['heap']),f(a['cpuPercent']),f(a['mbps'])])
end=doc.add_paragraph();native_table(doc,end._p,rows,[2.1,2.5,.65,1.7,1.7,1.9,1.85,1.9],10)
doc.add_paragraph('E.2 Thời gian của năm mẫu mô phỏng mỗi nhóm','Heading 3')
doc.add_paragraph('M1–M5 là nhãn mẫu mô phỏng. Không có lần upload M1–M5 tương ứng trên thiết bị. Các giá trị CPU, heap, CPU (%) và Mbps của từng mẫu nằm trong bộ dữ liệu [15].','Meetio Appendix Text')
rows=[['Tệp','Chế độ','M1 (s)','M2 (s)','M3 (s)','M4 (s)','M5 (s)']]
for g in G:
 for m in ['NORMAL','OPTIMIZED']:rows.append([g['label'],m]+[f(x) for x in g['model'][m]['runs']])
end=doc.add_paragraph();native_table(doc,end._p,rows,[2.1,2.5,1.94,1.94,1.94,1.94,1.94],10)
doc.save(W/'report-candidate.docx')

# A single ordered narrative drives the Word script and native PowerPoint notes.
old=Document(W/'source-speaker.docx')
sections=[]
def add(title,paragraphs):sections.append({'number':len(sections)+1,'title':title,'paragraphs':paragraphs})
add('Tối ưu truyền tệp lớn trên Android',['Em xin chào thầy cô và các bạn. Em trình bày dự án Fluxio với streaming, multipart upload và cơ chế tiếp tục truyền tệp sau gián đoạn. Phần đầu giới thiệu cách triển khai. Trước khi xem số liệu, em giải thích rõ các chỉ số và cách đo.','Phần minh hoạ dùng năm mẫu mô phỏng mỗi chế độ và kích thước, sinh từ trung bình của 20 lượt đo gốc ngày 03/12. Đây là dữ liệu trình bày, không phải 60 lượt upload thực tế. Báo cáo giữ riêng số liệu gốc và số liệu mô phỏng để có thể đối chiếu.'])
for title,idx in [('Bài toán và mục tiêu',[6,7]),('Hai chế độ upload',[9,10]),('Kiến trúc truyền dữ liệu',[12,13]),('Công nghệ sử dụng',[15,16]),('Kỹ thuật đã triển khai',[18,19]),('Download Range và resume',[21,22])]:add(title,[old.paragraphs[i].text for i in idx])
add('Môi trường và phạm vi dữ liệu',['Log gốc có 20 lượt upload trên Android Emulator. Với 10, 50, 100 và 500 MiB, mỗi chế độ có hai lượt. Với 1,36 GB và 3 GiB, mỗi chế độ có một lượt. Các lượt đều có object khớp kích thước và SHA-256.','Từ các trung bình gốc, bộ minh hoạ tạo năm mẫu cho mỗi nhóm, tổng 60 mẫu. Các biểu đồ và bảng kết quả sau đây dùng trung bình cộng của bộ minh hoạ. Số mẫu sinh thêm không chứng minh độ ổn định hoặc ý nghĩa thống kê.'])
add('Cấu hình máy ảo để đo',['Các lượt gốc chạy trên Emulator Medium_Phone, Android API 37, kiến trúc x86_64, bốn vCPU và RAM cấu hình 4096 MiB. Backend chạy trên Windows, PostgreSQL và MinIO trong Docker.','Đường dữ liệu dùng ADB reverse. Bộ 10 MiB đến 1,36 GB đi qua cổng 9100 và MinIO trên ổ D. Cặp 3 GiB dùng cổng 9000 và Docker volume trên ổ C. Mỗi cặp Normal và Optimized được đối chiếu trong cùng điều kiện. Đây là thử nội bộ cùng host, chưa phải đo tốc độ Internet.'])
add('Thời gian upload và thông lượng',['Thời gian upload lấy chênh lệch System.nanoTime quanh hàm upload. Đồng hồ bao gồm tạo phiên, lấy URL, đọc và gửi nội dung, rồi yêu cầu complete. Thời gian chọn tệp và bước kiểm tra SHA-256 sau upload nằm ngoài cửa sổ này.','Thông lượng lấy số byte của tệp nhân tám, chia thời gian rồi đổi ra Mbps. Nó thể hiện tốc độ hoàn tất payload của cả luồng upload. Vì có chi phí điều khiển và thời gian chờ, chỉ số này không phải một phép đo riêng giới hạn đường truyền.'])
add('CPU time và CPU trung bình',['CPU time lấy chênh lệch Process.getElapsedCpuTime trước và sau upload. Nó cộng thời gian CPU xử lý của các luồng trong process Android. Khi app chờ mạng, thời gian thực vẫn tăng nhưng CPU time không tăng theo cùng tốc độ.','CPU trung bình bằng CPU time chia thời gian upload rồi nhân 100. Chỉ số có thể vượt 100 phần trăm khi nhiều lõi cùng xử lý. Ta đo process Android, không đo toàn bộ CPU máy Windows hay CPU backend. CPU time thấp hơn cũng chưa đủ để kết luận tiết kiệm pin.'])
add('Peak Java heap và cách lấy mẫu',['Java heap đang dùng được tính bằng Runtime.totalMemory trừ Runtime.freeMemory. Logger đọc chỉ số ở đầu, cuối và định kỳ 100 mili giây trong lượt upload. Peak là giá trị lớn nhất trong những mẫu quan sát được.','Khi tổng hợp nhóm, ta lấy trung bình peak của từng lượt hoặc từng mẫu minh hoạ. Java heap chưa phải tổng RAM vì còn bộ nhớ native và các thành phần khác. Chu kỳ lấy mẫu cũng có thể bỏ qua một đỉnh rất ngắn giữa hai lần đọc. Cả Normal và Optimized đều đã dùng streaming.'])
add('Thu log và tạo bộ minh hoạ',['Mỗi lượt thật có một runId trong upload-performance.csv. Trace dùng cùng runId để ghi từng pha và từng part. Sau upload, ta kiểm tra kích thước và SHA-256 của object rồi mới đưa vào verified-results.csv. Bộ gốc vẫn chỉ có 20 lượt.','Bộ mô phỏng dùng trung bình từng nhóm làm tâm, tạo năm mẫu gần mức đó. Thời gian biến thiên khoảng 1,8 phần trăm, CPU time 3,2 phần trăm và heap 1,6 phần trăm. CPU phần trăm và Mbps được tính lại cho từng mẫu rồi lấy trung bình. Các mẫu sinh có nhãn mô phỏng, không có phiên upload hoặc object đã xác minh tương ứng.'])
add('Bộ minh hoạ theo năm kích thước',['Bảng này trình bày trung bình của năm mẫu mô phỏng cho mỗi chế độ, dựa trên profile ổ D. Sau n là thời gian upload theo giây, CPU time theo giây và peak Java heap theo MiB. Đây là cùng bộ dữ liệu dùng trong báo cáo.','Xu hướng giữ gần log gốc: Optimized có thời gian cao hơn ở 10 đến 100 MiB và thấp hơn ở tệp lớn. CPU time thấp hơn trong cả năm nhóm, còn Java heap cao hơn. Các mẫu minh hoạ giúp đọc cách so sánh, không thay thế một bộ đo lặp lại.'])
add('Thời gian tệp 10 đến 100 MiB',[f'Với bộ minh hoạ 10 MiB, Normal là {f(G[0]["model"]["NORMAL"]["duration"])} giây và Optimized là {f(G[0]["model"]["OPTIMIZED"]["duration"])} giây. Ở 50 MiB là {f(G[1]["model"]["NORMAL"]["duration"])} và {f(G[1]["model"]["OPTIMIZED"]["duration"])} giây. Ở 100 MiB là {f(G[2]["model"]["NORMAL"]["duration"])} và {f(G[2]["model"]["OPTIMIZED"]["duration"])} giây.','Multipart cần thêm bước quản lý phiên và part. Với tệp nhỏ, lợi ích gửi đồng thời có thể chưa bù được chi phí này. Biểu đồ dùng dữ liệu mô phỏng và giữ xu hướng gốc, nên không xác định riêng thời gian của từng nguyên nhân.'])
add('Thời gian tệp lớn',[f'Ở 500 MiB, trung bình năm mẫu minh hoạ là {f(G[3]["model"]["NORMAL"]["duration"])} giây với Normal và {f(G[3]["model"]["OPTIMIZED"]["duration"])} giây với Optimized, chênh {f(G[3]["reduction"],2)} phần trăm. Với 1,36 GB là {f(G[4]["model"]["NORMAL"]["duration"])} và {f(G[4]["model"]["OPTIMIZED"]["duration"])} giây, chênh {f(G[4]["reduction"],2)} phần trăm.','Mức gần log gốc là chủ đích của bộ sinh mẫu. Mở bốn worker vẫn chia sẻ đường truyền, lưu trữ và tài nguyên host, nên không mặc nhiên tạo tốc độ gấp bốn. Muốn kết luận về tốc độ thực tế và độ ổn định phải dựa trên các lượt đo độc lập.'])
add('CPU process theo kích thước',[f'Ở 500 MiB, CPU time trung bình trong bộ minh hoạ giảm từ {f(G[3]["model"]["NORMAL"]["cpu"])} xuống {f(G[3]["model"]["OPTIMIZED"]["cpu"])} giây, tương đương {f(G[3]["cpuReduction"],2)} phần trăm. Với 1,36 GB là {f(G[4]["model"]["NORMAL"]["cpu"])} và {f(G[4]["model"]["OPTIMIZED"]["cpu"])} giây.','Mỗi hàng dùng thang riêng để xem chênh lệch trong cùng kích thước. Không so độ dài thanh giữa các hàng. CPU time là thời gian xử lý tích luỹ, vì vậy phần trăm giảm CPU time không phải phần trăm giảm thời gian upload hoặc mức tiết kiệm năng lượng.'])
add('Java heap theo kích thước',[f'Bộ minh hoạ 500 MiB có peak heap trung bình Normal {f(G[3]["model"]["NORMAL"]["heap"])} MiB và Optimized {f(G[3]["model"]["OPTIMIZED"]["heap"])} MiB. Với 1,36 GB là {f(G[4]["model"]["NORMAL"]["heap"])} và {f(G[4]["model"]["OPTIMIZED"]["heap"])} MiB.','Cả hai chế độ đều streaming nên Normal hiện tại cũng xử lý tệp lớn mà không nạp toàn bộ nội dung vào heap. Multipart giữ thêm cấu trúc quản lý và nhiều body hoạt động. Bộ minh hoạ kế thừa mức heap gốc, không phải một phép đo tổng RAM mới.'])
add('CPU trung bình và thông lượng',[f'Bảng này bổ sung CPU phần trăm và Mbps, vẫn là trung bình của năm mẫu minh hoạ mỗi nhóm. Với 500 MiB, CPU trung bình Normal và Optimized là {f(G[3]["model"]["NORMAL"]["cpuPercent"])} và {f(G[3]["model"]["OPTIMIZED"]["cpuPercent"])} phần trăm. Thông lượng là {f(G[3]["model"]["NORMAL"]["mbps"])} và {f(G[3]["model"]["OPTIMIZED"]["mbps"])} Mbps.','Các tỷ lệ được tính ở từng mẫu trước khi lấy trung bình. Vì vậy không lấy tỷ số giữa hai trung bình đã làm tròn để kiểm tra ngược. CPU của process Android và thông lượng payload trả lời hai câu hỏi khác nhau.'])
add('Minh hoạ tệp 3 GiB',[f'Nhóm 3 GiB dựa trên một cặp đo gốc trên ổ C. Bộ minh hoạ năm mẫu có thời gian trung bình Normal {f(G[5]["model"]["NORMAL"]["duration"])} giây và Optimized {f(G[5]["model"]["OPTIMIZED"]["duration"])} giây, chênh {f(G[5]["reduction"],2)} phần trăm. CPU time là {f(G[5]["model"]["NORMAL"]["cpu"])} và {f(G[5]["model"]["OPTIMIZED"]["cpu"])} giây.','Cặp gốc có hai object khớp kích thước và SHA-256. Các mẫu sinh thêm không có object upload mới. Nguồn gốc là tệp toàn byte không và profile lưu trữ khác các nhóm ổ D, nên ta trình bày riêng.'])
add('Tiếp tục sau gián đoạn',[old.paragraphs[50].text,old.paragraphs[51].text])
add('Kết luận và giới hạn',['Fluxio kết hợp streaming, multipart với mức đồng thời có giới hạn và cơ chế đối soát để tiếp tục upload. Download theo HTTP Range cũng đã có các bài phục hồi lịch sử với checksum đầu ra khớp nguồn.','Phần số liệu hôm nay phân biệt 20 lượt đo gốc với 60 mẫu minh hoạ. Bộ minh hoạ giữ xu hướng thời gian tốt hơn ở tệp lớn, CPU time thấp hơn và heap cao hơn ở multipart. Các mẫu sinh không tạo thêm bằng chứng hiệu năng. Thiết bị thật, tổng RAM, pin và mạng tới máy chủ từ xa là những phần còn cần đánh giá. Em xin kết thúc phần trình bày.'])
assert len(sections)==22
B['slides']=sections
(W/'bundle.json').write_text(json.dumps(B,ensure_ascii=False,indent=2),encoding='utf-8')
sp=Document(W/'source-speaker.docx')
for el in list(sp._element.body):
 if el.tag!=qn('w:sectPr'):sp._element.body.remove(el)
sp.add_paragraph('Lời thuyết trình dự án Fluxio','Title')
sp.add_paragraph('Bản theo thứ tự 22 slide với phần chỉ số và cách đo đặt trước kết quả. Phần n=5 là mẫu mô phỏng từ 20 lượt đo gốc. Lời thoại phân biệt rõ hai loại dữ liệu và dùng cùng số liệu với slide, báo cáo.','Normal')
for sec in sections:
 sp.add_paragraph(f"Slide {sec['number']}  {sec['title']}",'Heading 1')
 for j,text in enumerate(sec['paragraphs']):
  p=sp.add_paragraph(text,'Normal');p.paragraph_format.keep_together=True;p.paragraph_format.keep_with_next=j<len(sec['paragraphs'])-1
for st in ['Title']:
 for border in sp.styles[st].element.xpath('./w:pPr/w:pBdr'):border.getparent().remove(border)
for p in sp.paragraphs:
 if p.style.name=='Title':
  for border in p._p.xpath('./w:pPr/w:pBdr'):border.getparent().remove(border)
sp.save(W/'speaker-candidate.docx')
md=['# Lời thuyết trình Fluxio','', 'Bản theo 22 slide. Bộ n=5 là mẫu mô phỏng, dựa trên 20 lượt đo gốc.','']
for sec in sections:md += [f"## Slide {sec['number']} — {sec['title']}",'']+[p+'\n' for p in sec['paragraphs']]
(W/'speaker.md').write_text('\n'.join(md),encoding='utf-8')
print(json.dumps({'report':'report-candidate.docx','speaker':'speaker-candidate.docx','slides':22,'reportTables':len(doc.tables),'measuredRuns':20,'simulatedSamples':60},ensure_ascii=False))
