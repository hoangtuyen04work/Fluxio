from pathlib import Path
from html import escape
import json,hashlib,zipfile,csv,sys
from docx import Document
base=Path(__file__).resolve().parents[2]
out=base/'bq-final'
data=out/'bq-results'
s=json.loads((data/'summary.json').read_text(encoding='utf-8'))
template="""<!doctype html><html lang="vi"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Fluxio · Đối chứng Android</title>
<style>
*{box-sizing:border-box}body{margin:0;background:#f3f6fb;color:#11253d;font:16px/1.55 'Segoe UI',Arial,sans-serif}header{background:#102843;color:white;padding:36px 0 28px}main,.wrap{width:min(1110px,92%);margin:auto}
h1{line-height:1.2;font-size:clamp(25px,3.8vw,42px);margin:10px 0 16px}h2{line-height:1.25;font-size:23px}p{max-width:86ch}header b{color:#67e3c9;letter-spacing:.12em}a{color:#066958}header a{color:white;font-weight:600;margin-right:20px}nav, .controls{display:flex;gap:8px;flex-wrap:wrap;margin:20px 0 8px}
button,select,label.pick{cursor:pointer;font:inherit;font-weight:600;background:white;border:1px solid #c5d4df;padding:9px 16px;border-radius:8px;color:#173552}
button[aria-selected=true],label.pick{background:#006f60;color:#fff;border-color:#006f60}
section{background:white;padding:clamp(15px,3vw,32px);margin-bottom:24px;border-radius:14px;border:1px solid #e2e8f0}
section h2:first-child{margin-top:0}.scroll{overflow:auto}table{border-collapse:collapse;width:100%;font-variant-numeric:tabular-nums}td,th{padding:10px 12px;border-bottom:1px solid #d7e2e8;text-align:right;white-space:nowrap}th:first-child,td:first-child{text-align:left}th{background:#13304a;color:white}tr:nth-child(even){background:#f2f6fa}
figure{margin:0;text-align:center}figure img{border:1px solid #cedbe4;max-width:100%;height:auto;border-radius:16px;display:block;margin:auto}figcaption{font-weight:600;padding:10px 0}.phones{display:grid;grid-template-columns:repeat(2,1fr);gap:24px;margin:auto;max-width:690px}
.note{background:#e8f6f2;color:#075549;padding:13px 16px;border-radius:6px}small{color:#40566b}#read{margin:12px 0}#read a{margin-right:20px}.mobile{display:flex;flex-wrap:wrap;align-items:center;gap:12px}
</style>
<header><div class="wrap"><b>FLUXIO　/　NHÓM 9　·　L03</b><h1>Đối chứng tải tệp trên Android</h1><p>So sánh Normal và Optimized trên máy ảo Android 14. Các bảng bên dưới dùng dữ liệu từ hai APK trong gói này. Có thể mở CSV vừa xuất để kiểm tra tại lớp.</p>
<a href="Fluxio-Nhom-9.pptx">PowerPoint</a><a href="Fluxio-Loi-thuyet-trinh.docx">Lời thuyết trình</a><a href="HUONG-DAN.md">Hướng dẫn</a><a href="KET-QUA.md">Báo cáo kiểm thử</a></div></header>
<main><nav><button aria-selected="true">Tải mới</button><button>Gặp lỗi 503</button><button>Tạm dừng</button><button>Đọc CSV mới</button></nav>
<section><h2>So sánh theo dung lượng</h2><div class="scroll"><table id="sizes"></table></div><p class="note" id="summary"></p><p id="note"></p>
<p>Tốc độ là dung lượng xác nhận mới chia cho thời gian toàn lượt. Khi có nhiều lượt ở cùng cấu hình, bảng dùng thời gian trung vị. Máy chủ thử xác minh SHA-256 từng phần. Giới hạn 5 GiB trên hệ thống ứng dụng chưa được đo trong bài này.</p>
<div class="mobile"><strong>Tra từng cặp</strong><select aria-label="Chọn cặp" id="pair"></select></div>
<div id="read"></div><div class="scroll"><table id="detail"></table></div><div class="phones" id="mid"></div><p><small>Nếu có, PSS là một lần đọc bộ nhớ tiến trình gần thời điểm chụp từng ảnh. Ảnh có thể ở mốc tiến độ khác nhau. Heap là đỉnh bộ nhớ Java/Kotlin lấy mẫu. CPU là thời gian xử lý của tiến trình. Không cộng thời gian CPU với thời gian thực.</small></p></section>
<section hidden><h2>Một lỗi 503 ở lần xin địa chỉ đầu tiên</h2><div class="scroll"><table id="retry"></table></div><p class="note" id="retry-note"></p><p>Cột xanh ghi tốc độ từng lần lấy mẫu. Đường vàng lấy trung bình trong ba giây. Kiểm tra thang đo riêng trên mỗi máy. Ô xanh trên sơ đồ tệp cho biết phần đã xác nhận.</p><div class="phones"><figure><figcaption>Normal</figcaption><a href="bq-results/normal-live.png"><img src="bq-results/normal-live.png" alt="Giao diện Normal"></a></figure><figure><figcaption>Optimized · 2 tác vụ</figcaption><a href="bq-results/two-live.png"><img src="bq-results/two-live.png" alt="Giao diện Optimized"></a></figure></div></section>
<section hidden><h2>Đã gửi và đã xác nhận</h2><p class="note" id="resume"></p><p><a href="bq-results/resume-lab.csv">Xem hai lượt trong CSV</a>. Dữ liệu đã ghi vào luồng gửi có thể vẫn đang chờ xác nhận. Dùng lại các phần đã đối chiếu để tránh bỏ sót.</p>
<div class="phones"><figure><figcaption>Tạm dừng</figcaption><img src="bq-results/resume-paused.png" alt="Tạm dừng"></figure><figure><figcaption>Tiếp tục và hoàn tất</figcaption><img src="bq-results/resume-result.png" alt="Kết quả tiếp tục"></figure></div></section>
<section hidden><h2>Kiểm tra CSV của chính lượt demo</h2><p>Chọn một hoặc nhiều tệp do Fluxio xuất. Dữ liệu chỉ được đọc cục bộ. Chỉ so các dòng hoàn tất với cùng dung lượng và cùng kịch bản.</p>
<input id="upload" type="file" multiple accept=".csv" aria-label="Mở CSV"><p id="status" role="status"></p><div class="scroll"><table id="mine"></table></div></section>
<small>Fluxio · Thực nghiệm Android trên máy ảo API 34 · Mở cục bộ, không cần Internet.</small>
</main><script>
const data=__DATA__, $=s=>document.getElementById(s), fmt=(v,d=0)=>Number(v).toLocaleString('vi-VN',{minimumFractionDigits:d,maximumFractionDigits:d}),mib=1048576;
document.querySelectorAll('nav button').forEach((b,i)=>b.onclick=()=>{
 document.querySelectorAll('nav button').forEach((btn,j)=>btn.setAttribute('aria-selected',String(j===i)))
 document.querySelectorAll('section').forEach((tab,j)=>tab.hidden=i!==j)
})
function table(id,rows){const t=$(id);t.replaceChildren();rows.forEach((row,i)=>{let tr=t.insertRow();row.forEach(value=>{let c=document.createElement(i?'td':'th');c.textContent=value;tr.append(c)})})}
table('sizes',[['Tệp mẫu','Normal','Optimized','Normal · MiB/s','Optimized · MiB/s'],...data.largeRows]);$('summary').textContent=data.large_text;$('note').textContent=data.large_note
function compare(id,list){
 const fields=[['Thời gian (giây)',r=>fmt(r.durationMs/1000,3)],['Dữ liệu mới (MiB/s)',r=>fmt((r.confirmedBytes-r.reusedBytes)/mib*1000/r.durationMs,2)],['Đã xác nhận',r=>r.confirmedParts+' / '+r.parts],['Đỉnh tác vụ',r=>r.peakWorkers],['Ghi thêm vào cache (MiB)',r=>fmt(r.stagedBytes/mib)],['CPU (ms)',r=>fmt(r.cpuMs)],['Heap đỉnh (MiB)',r=>fmt(r.peakHeapBytes/mib,2)],['Phát tiến độ',r=>fmt(r.publications)],['Ghi tạm',r=>fmt(r.progressWrites)],['Thử lại',r=>r.retries],['Hẹn chờ (ms)',r=>fmt(r.scheduledWaitMs)],['Mã lượt',r=>r.runId.slice(0,8)]]
 table(id,[['Chỉ số',...list.map(r=>r.flavor==='Normal'?'Normal':r.preset==='FULL'?'Optimized · 4':'Optimized · 2')],...fields.map(([k,fn])=>[k,...list.map(fn)])])
}
const pairs=[];Object.entries(data.allRuns).forEach(([size,list])=>list.forEach((a,i)=>{$('pair').add(new Option(size+' MiB · Cặp '+(i+1),pairs.length));pairs.push(a)}))
$('pair').onchange=()=>{const a=pairs[$('pair').value];compare('detail',a);$('read').replaceChildren();a.forEach(r=>{let link=document.createElement('a');link.href='bq-results/'+r.file+'-lab.csv';link.textContent='CSV '+r.flavor;$('read').append(link)});$('mid').replaceChildren();a.forEach(r=>{if(!r.pssKiB)return;const figure=document.createElement('figure'),cap=document.createElement('figcaption'),img=document.createElement('img'),url=document.createElement('a');cap.textContent=r.flavor+' · PSS '+fmt(r.pssKiB/1024,2)+' MiB';img.src='bq-results/'+r.file+'-live.png';img.alt='Ảnh giữa lượt của '+r.flavor;url.href=img.src;url.append(img);figure.append(cap,url);$('mid').append(figure)})}
$('pair').value=String(pairs.length-1);$('pair').onchange();compare('retry',data.demo);$('retry-note').textContent=data.comment;
const r=data.resume;$('resume').textContent=r.sent+' MiB đã ghi vào luồng, '+r.reused+' MiB dùng lại và '+r.remaining+' MiB gửi thêm. Tổng cuối cùng là 36 MiB.'
$('upload').onchange=async e=>{
 const entries=[],seen=new Set()
 try{for(const f of e.target.files){
 if(f.size>4000000)throw Error()
 const [head,...lines]=(await f.text()).trim().split(/\\r?\\n/);const fields=head.replace(/^\\uFEFF/,'').split(',')
 for(const line of lines){if(!line.trim())continue;const values=line.split(',');const a=Object.fromEntries(fields.map((k,i)=>[k,values[i]]))
 if(!a.runId||!a.preset||!a.status||!(+a.sizeBytes>0)||!Number.isFinite(+a.durationMs)||!Number.isFinite(+a.confirmedBytes - +a.reusedBytes))throw Error()
 if(seen.has(a.runId))continue;seen.add(a.runId);
 entries.push([a.runId.slice(0,8),a.flavor,a.preset,fmt(a.sizeBytes/mib,1),a.status,a.resumed==='true'?'Tiếp tục':a.inject503==='true'?'503':'Tải mới',fmt(a.durationMs,0),a.durationMs>0&&a.status==='COMPLETED'?fmt((a.confirmedBytes-a.reusedBytes)*1000/mib/a.durationMs,2):'—',a.confirmedParts+'/'+a.parts,a.retries])
 }}
 table('mine',[['Mã lượt','Bản','Cấu hình','MiB','Trạng thái','Kịch bản','ms','MiB/s','Phần','Thử lại'],...entries]);$('status').textContent='Đã đọc '+entries.length+' lượt, bỏ qua mã trùng.'
 }catch{table('mine',[]);$('status').textContent='Không đọc được tệp. Hãy chọn CSV xuất từ Thực nghiệm Android.'}
}
</script></html>"""
(out/'Ket-qua.html').write_text(template.replace('__DATA__',json.dumps(s,ensure_ascii=False)),encoding='utf8')
if '--preview' in sys.argv:sys.exit()
with zipfile.ZipFile(out/'Fluxio-Nhom-9.pptx') as z:
    assert not z.testzip()
    assert all(z.read(f'ppt/notesSlides/notesSlide{i}.xml').count(b'buChar')>=2 for i in range(1,31))
    # Fingerprint the five verified source charts without retaining a previous presentation.
    charts=sorted(k for k in z.namelist() if '/charts/chart' in k and k.endswith('.xml'))
    assert len(charts)==5
    assert hashlib.sha256(b''.join(z.read(k) for k in charts)).hexdigest()=='3af8b005289daa208f134bbb015695a47d96f81b7e576e82bcbf2b95acf42fb0'
doc=Document(out/'Fluxio-Loi-thuyet-trinh.docx')
assert [int(p.text[6:8]) for p in doc.paragraphs if p.text.startswith('Slide ') and p.style.name=='Heading 1']==list(range(1,31))
def sha(f):return hashlib.sha256(f.read_bytes()).hexdigest()
for fl in ['normal','optimized']:
    assert sha(out/f'Fluxio-{fl.title()}.apk')==sha(base/f'Fluxio-Android/app/build/outputs/apk/{fl}/benchmark/app-{fl}-benchmark.apk')
files=sorted(f for f in out.rglob('*') if f.is_file() and not f.name.startswith(('~','$','.')) and f.name!='SHA256SUMS.txt')
manifest=out/'SHA256SUMS.txt'
manifest.write_text(''.join(sha(f)+'  '+f.relative_to(out).as_posix()+'\n' for f in files),encoding='utf8')
pack=base/'bq-Fluxio-Nhom-9-Final.zip'
with zipfile.ZipFile(pack,'w',compression=zipfile.ZIP_DEFLATED,compresslevel=4) as z:
    for f in files+[manifest]:z.write(f,'Fluxio/'+f.relative_to(out).as_posix())
with zipfile.ZipFile(pack) as z:
    assert not z.testzip()
    assert all(hashlib.sha256(z.read('Fluxio/'+f.relative_to(out).as_posix())).hexdigest()==sha(f) for f in files)
print(len(files)+1,'files OK',pack,pack.stat().st_size,sha(pack))
