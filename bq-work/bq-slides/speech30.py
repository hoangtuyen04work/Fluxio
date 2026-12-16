from pathlib import Path
from docx import Document
from docx.shared import Inches,Pt,RGBColor
from docx.enum.text import WD_ALIGN_PARAGRAPH as A,WD_TAB_ALIGNMENT
from docx.enum.table import WD_CELL_VERTICAL_ALIGNMENT as V, WD_TABLE_ALIGNMENT
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.opc.constants import RELATIONSHIP_TYPE as RT
from docx.text.run import Run
import re
tmp=Path(__file__).resolve().parent
target=tmp.parents[1]/'bq-presentation'/'Fluxio-Nhom-9-Loi-thuyet-trinh.docx'
source=(tmp/'speech30.txt').read_text(encoding='utf-8-sig').strip()
slides=[z.strip().splitlines() for z in source.split('#') if z.strip()]
assert len(slides)==30
urls=["https://developer.android.com/reference/android/content/ContentResolver","https://developer.android.com/reference/android/view/FrameMetrics","https://developer.android.com/develop/connectivity/network-ops/reading-network-state","https://developer.android.com/develop/background-work/services/fgs"]
doc=Document()
sect=doc.sections[0]
sect.page_width=Inches(8.5)
sect.page_height=Inches(11)
sect.left_margin=sect.right_margin=sect.top_margin=sect.bottom_margin=Inches(1)
sect.header_distance=sect.footer_distance=Inches(.50)
font="Times New Roman"
ink='000000'
muted='3A5062'
def xml(parent,tag,**prop):
    x=OxmlElement('w:'+tag)
    for k,v in prop.items():x.set(qn('w:'+k),str(v))
    parent.append(x)
    return x
def sty(name,sz,b):
    st=doc.styles[name]
    st.font.name=font
    st.font.size=Pt(sz)
    st.font.bold=b
    st.font.italic=False
    st.font.underline=False
    st.font.color.rgb=RGBColor.from_string(ink)
    rp=st.element.get_or_add_rPr()
    for x in [*rp]:
        if x.tag in [qn('w:spacing'),qn('w:kern'),qn('w:rFonts'),qn('w:lang')]:rp.remove(x)
    xml(rp,'rFonts',ascii=font,hAnsi=font,cs=font,eastAsia=font)
    xml(rp,'lang',val='vi-VN')
    pp=st.element.get_or_add_pPr()
    for x in [*pp]:
        if x.tag==qn('w:pBdr'): pp.remove(x)
    f=st.paragraph_format
    f.space_before=Pt(0)
    f.space_after=Pt(6)
    f.line_spacing=1.1
    f.keep_with_next=b
    f.widow_control=True
for s,n,b in [('Normal',12,False),('Title',18,True),('Heading 1',15,True),('Heading 2',13,True)]:
    sty(s,n,b)
def run(p,t,sz=12,b=False,i=False,col=ink):
    r=p.add_run(t)
    r.font.name=font
    r.font.size=Pt(sz)
    r.font.color.rgb=RGBColor.from_string(col)
    r.bold=b;r.italic=i
    return r
def block(t='',sz=12,b=False,i=False,col=ink,before=0,after=6):
    p=doc.add_paragraph()
    p.paragraph_format.space_after=Pt(after)
    p.paragraph_format.space_before=Pt(before)
    if t:run(p,t,sz,b,i,col)
    return p
def head(t,n=1,fresh=False,before=0):
    p=doc.add_paragraph(t,style='Heading '+str(n))
    p.paragraph_format.page_break_before=fresh
    p.paragraph_format.space_before=Pt(before)
    return p
def sub(t):head(t,2,False,7)
def typed(p,lab,t):
    run(p,lab+'  ',11,True,True,muted)
    run(p,t,11,False,True,muted)
def cue(t):
    p=block(after=6);typed(p,'Chỉ dẫn',t)
    p.paragraph_format.keep_with_next=True
def ref(t):
    p=block(after=6);run(p,t,10.5,False,True,muted)
def link(p,label,url):
    a=OxmlElement('w:hyperlink')
    a.set(qn('r:id'),p.part.relate_to(url,RT.HYPERLINK,is_external=True))
    r=run(p,label,10.5,False,True,'0B525B')
    r.underline=True
    a.append(r._r)
    p._p.append(a)
def table(rows,widths):
    tab=doc.add_table(rows=0,cols=len(widths))
    tab.alignment=WD_TABLE_ALIGNMENT.CENTER
    tab.autofit=False
    for col,w in zip(tab.columns,widths):col.width=Inches(w)
    bd=xml(tab._tbl.tblPr,'tblBorders')
    for x in ['top','bottom','left','right','insideH','insideV']:xml(bd,x,val='single',sz=4,color='BDC9D0')
    mg=xml(tab._tbl.tblPr,'tblCellMar')
    for x,v in [('top',55),('bottom',55),('left',95),('right',95)]:xml(mg,x,w=v,type='dxa')
    for idx,row in enumerate(rows):
        rw=tab.add_row()
        pr=rw._tr.get_or_add_trPr()
        xml(pr,'cantSplit')
        if not idx:xml(pr,'tblHeader')
        for j,(cell,s,w) in enumerate(zip(rw.cells,row,widths)):
            cell.width=Inches(w)
            cell.vertical_alignment=V.CENTER
            if not idx:xml(cell._tc.get_or_add_tcPr(),'shd',fill='DFEBEE')
            p=cell.paragraphs[0]
            p.paragraph_format.space_after=Pt(0)
            p.paragraph_format.line_spacing=1.05
            run(p,s,11.5,not idx or j==0)
            if j==0 and idx and '–' in s:p.alignment=A.RIGHT
    return tab
def sectionlabel(p,l,r):
    p.style=doc.styles['Normal']
    p.paragraph_format.space_after=Pt(0)
    p.paragraph_format.tab_stops.add_tab_stop(Inches(6.5),WD_TAB_ALIGNMENT.RIGHT)
    run(p,l,10.5,False,False,muted)
    run(p,'\t'+r,10.5,False,False,muted)
sectionlabel(sect.header.paragraphs[0],'Fluxio     Nhóm 9     Lớp L03','Tối ưu phần mềm di động')
p=sect.footer.paragraphs[0]
sectionlabel(p,'Lời thuyết trình và hướng dẫn thực nghiệm','Trang ')
xml(p._p,'fldSimple',instr='PAGE')
doc.core_properties.author="Nhóm 9 L03"
doc.core_properties.title="Lời thuyết trình về tối ưu tải tệp trên Android với Fluxio"
doc.core_properties.subject="Đối chứng Normal và Optimized trên Android"
doc.add_paragraph('Lời thuyết trình về tối ưu tải tệp trên Android với Fluxio',style='Title')
block('Bài trình bày sử dụng hai bản Android để kiểm tra sáu kỹ thuật. Trên máy ảo, đọc trực tiếp rút ngắn thời gian chuẩn bị và gửi song song rút ngắn thời gian tải. Lợi ích về độ mượt giao diện và mức dùng bộ nhớ còn cần kiểm chứng.')
sub('Cách dùng khi thuyết trình')
block('Từ trang 2, mỗi trang theo sát hai slide. Đọc phần chữ đứng. Chữ nghiêng dành cho người trình bày để thao tác hoặc tra dữ liệu. Tất cả số đo minh họa đều lấy từ các lượt đã lưu ngày 16/12/2026.')
table([['Slide','Nội dung','Điểm cần làm rõ'],['1–6','Bối cảnh và khảo sát','Vì sao đã ghi 8,25 MiB vào luồng gửi mà chỉ dùng lại 7 MiB?'],['7–11','Đối chứng hai bản','Cách tính mức giảm 71,4% và giới hạn của bốn cặp đo.'],['12–19','Đọc tệp, lập lịch, Compose và Room','Phân biệt công việc đã giảm với ảnh hưởng đến thời gian và khung hình.'],['20–23','Kết nối và vòng đời','Phân biệt thời gian mất mạng, thời gian hủy và khả năng khôi phục.'],['24–28','Thực hành trên máy ảo','Thử lỗi 503, tạm dừng, tải tiếp rồi đối chiếu đúng mã lượt trong CSV.'],['29–30','Đánh giá và kết luận','Nêu điều đã kiểm chứng và cách chọn số tác vụ cho điện thoại thật.']],[.69,2.15,3.66])
sub('Chuẩn bị trước giờ trình bày')
block('Cài sẵn hai APK benchmark Normal và Optimized trên cùng máy ảo Android API 34. Kiểm tra quyền thông báo và mở sẵn màn hình Thực nghiệm Android. Trong PowerShell tại thư mục gốc Fluxio, chạy lệnh sau rồi giữ cửa sổ mở.')
block(r'python -B .\bq-work\bq_device_fixture.py',12,True)
block('Máy ảo kết nối tới 10.0.2.2 ở cổng 18081. Phòng thử dùng tệp mẫu và máy chủ HTTP riêng. Nếu thiếu thời gian, chạy Normal và FULL trực tiếp, rồi dùng CSV đã lưu cho cấu hình hai tác vụ. Nêu rõ lượt nào vừa chạy và lượt nào đã ghi trước.')
ref('Khi cần xử lý sự cố, xem trang 17. Câu hỏi phản biện ở trang 18. Quy trình gốc nằm trong bq-work/ANDROID_LAB.md.')
for j,lines in enumerate(slides,1):
    title=re.sub(r'^(M\d|Demo \d)\. ',r'\1   ',lines[0]).rstrip('?')
    head('Slide '+str(j).zfill(2)+'    '+title,1,j%2==1,0 if j%2 else 9)
    for line in lines[1:]:
        if line.startswith('@'):cue(line[1:])
        elif line.startswith('$'):ref(line[1:])
        elif line=='!links':
            p=block()
            run(p,'Android Developers     ',10.5,False,True,muted)
            for k,(lab,url) in enumerate(zip(['ContentResolver','FrameMetrics','NetworkCallback','Dịch vụ tiền cảnh'],urls)):
                if k:run(p,'     ',10.5)
                link(p,lab,url)
        elif line.strip():
            p=block(after=7)
            p.paragraph_format.line_spacing=1.17
            key=['8,25 MiB','7 MiB','36 xác nhận','71,4%','55,9%','31,7%','87,1%','1,4 điểm phần trăm','144 lần','9 mili giây','10,30 mili giây','638 mili giây','3,976 giây','15,822 giây','4,296 giây','17,628 giây','29 MiB','34 lần phát','hai trong bốn khối','cả tám lượt đều khớp','bốn cặp đối chiếu','hai bản Android','chỉ đọc tuần tự','sáu cơ chế','một bộ mô tả tệp riêng','thời gian chuẩn bị nguồn','36 ô xanh','2 MiB để có đủ 4 MiB','500 mili giây','bốn khối','năm lần gọi','một tác vụ gửi','giới hạn tác vụ','một lần thử lại']
            pattern='('+ '|'.join(map(re.escape,key)) + ')'
            for k,part in enumerate(re.split(pattern,line,flags=re.I)):
                if part:run(p,part,13,k%2==1)
head('Hướng dẫn kiểm tra khi demo trực tiếp',fresh=True)
block('Trước mỗi lượt, đọc tên bản, cấu hình và trạng thái công tắc 503. Khi kết thúc, ghi lại mã lượt. Nếu thiếu một trong ba điều kiện này, hãy kiểm tra CSV trước khi so sánh.')
sub('Ba lần kiểm tra trên máy ảo')
table([['Kịch bản','Thao tác và điều kiện đạt','Dữ liệu kiểm tra'],['Lỗi 503','Bật lỗi cho từng bản, chạy tuần tự. Máy chủ từ chối lần xin địa chỉ đầu. Chờ đủ 36 phần và xem số lần thử lại.','inject503, retries, scheduledWaitMs, confirmedParts'],['Tải tiếp','Tắt lỗi, chọn FULL, bấm Home rồi quay lại. Tạm dừng sau vài ô xanh. Tiếp tục cùng phiên đến khi đủ 36 phần.','resumed, reusedBytes, attemptedBytes, confirmedBytes'],['Đọc CSV','Tạo một lượt mới, tắt lỗi, chạy liền mạch và xuất CSV. So thẻ kết quả với dòng cùng mã.','runId, status, durationMs, retries']],[1.04,3.65,1.81])
sub('Nếu kết quả khác lần trình bày trên slide')
block('Nếu thời gian thay đổi, đọc đúng kết quả vừa chạy. Xác nhận tệp 36 MiB, số phần, cấu hình và số lần thử lại. Giữ lại cả lượt chậm. Không thay một số trong bảng cũ bằng một lượt mới rồi tính lại tỷ lệ giảm.')
block('Nếu chỉ thấy một ô vàng trên FULL, kiểm tra peakWorkers sau khi hoàn tất. Ảnh chụp cho biết số tác vụ tại một thời điểm. Bộ đếm cho biết số tác vụ đồng thời cao nhất trong cả lượt.')
block('Nếu không thể tiếp tục, kiểm tra xem có bấm Hủy hay máy chủ thử đã khởi động lại không. Máy chủ giữ phiên trong RAM. Nếu mất phiên, chạy lại từ đầu hoặc mở hai dòng trong resume-lab.csv để giải thích lượt đã lưu.')
block('Nếu máy ảo không kết nối được, kiểm tra máy chủ Python còn chạy, địa chỉ và cổng. Tránh mở đồng thời bộ chạy tự động và máy chủ thủ công. Khi không thể chạy trực tiếp, dùng ảnh và CSV lưu sẵn, nói rõ đây là kết quả trước đó.')
sub('Kết thúc buổi thử')
block('Xuất CSV trước khi thoát từng bản. Màn hình giữ tối đa 50 kết quả của phiên hiện tại. Đợi các lượt kết thúc rồi dừng máy chủ bằng Ctrl+C. Các ví dụ dùng trong demo nằm trong thư mục bq-results/bq-lab-5e6fa660.')
head('Câu hỏi phản biện và cách trả lời',fresh=True)
def qa(t,ans):
    sub(t)
    block(ans)
qa('Bản Normal có bị làm chậm để kết quả đẹp hơn không','Normal là đối chứng do nhóm xây dựng với chính sách đơn giản. Cả hai cùng tải nhiều phần và kiểm tra kết quả. Khoảng chờ năm giây chỉ áp dụng khi thử lại. Bài tách M1 đến M4 giữ nguyên APK, thay từng cấu hình và không có lần thử lại.')
qa('Tại sao có cả mức giảm 71,4% và 55,9%','Mức 71,4% so hai APK với tệp 24 MiB trên MinIO. Mức 55,9% so một và bốn tác vụ với tệp 36 MiB trên máy chủ thử trong cùng APK Optimized. Hai phép đo có mẫu số khác nhau. Lấy hiệu hai tỷ lệ sẽ không cho biết đóng góp của năm kỹ thuật còn lại.')
qa('Đỉnh heap tăng 23,8% được tính thế nào','Nhóm lấy đỉnh heap của từng lượt rồi tính trung vị theo bản. Hai trung vị là 6.049.976 và 7.488.328 byte. Lấy phần tăng chia cho 6.049.976 được khoảng 23,8%. Muốn xác định nguyên nhân, phải ghi thêm dữ liệu cấp phát khi đổi số tác vụ.')
qa('Tại sao dừng trên giao diện mất 273 ms trong khi slide ghi 10,30 ms','Mốc 10,30 ms là trung vị của bốn lần hủy một yêu cầu đang chờ đọc. Mốc 273 ms là một lần tạm dừng cả lượt truyền trên giao diện mới, tính đến khi thoát khối truyền có ghi log, trước khi xóa phiên. Phạm vi, tải công việc và phiên bản đều khác.')
qa('Vì sao lần thử có thể chờ 704 ms hoặc 720 ms','Lần thử lại đầu tiên có mức cơ sở 500 ms. Hai lượt cộng lần lượt 204 và 220 ms ngẫu nhiên. Cả hai đều nằm trong khoảng cho phép. CSV lưu thời gian đã lên lịch. Thời gian đánh thức thực tế còn phụ thuộc bộ lập lịch.')
qa('Có thể nói người dùng luôn tải nhanh hơn 71,4% không','Bốn cặp đo trên máy ảo cho kết quả cùng chiều nhưng mức giảm từng cặp biến động lớn. Để kiểm chứng trên điện thoại, nhóm sẽ cố định tệp và mạng, đảo thứ tự một, hai và bốn tác vụ, lặp nhiều lượt và theo dõi cả P95, tỷ lệ khung trễ cùng đỉnh heap.')
qa('Nếu tệp bị sửa ngay trong lúc tải thì sao','Bài sửa một byte kiểm tra lúc tiếp tục sau gián đoạn. Nhóm chưa bảo đảm nguồn giữ nguyên trong suốt lượt truyền. Hướng kiểm tra tiếp là sửa tệp giữa hai lần đọc và yêu cầu ứng dụng phát hiện thay đổi trước khi hoàn tất.')
doc.save(target)
print('Saved',target,len(slides),len(doc.tables))
