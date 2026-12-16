import fs from 'node:fs/promises'
import path from 'node:path'
import {pathToFileURL} from 'node:url'
const rt=process.env.RUNTIME_NODE_MODULES, skill=process.env.SKILL_DIR, work=process.cwd()
const {Presentation,PresentationFile}=await import(pathToFileURL(path.resolve(rt,'@oai/artifact-tool/dist/artifact_tool.mjs')))
const tmp=path.resolve('bq-work/bq-slides'),root=path.resolve('bq-results'),lab=path.join(root,'bq-lab-5e6fa660')
const pres=await PresentationFile.importPptx(await fs.readFile(path.resolve('bq-work/bq-slides/bq-template.pptx')))
const base=[...pres.slides.items]
if(base.length!==25) throw Error("Input deck changed")
const check=await pres.inspect({select:'$.slides[*]',include:['id','index','layout','elements.name','elements.id']})
console.log('Source',pres.masters.items.length,pres.layouts.items.length,base.length,check.recordCount)
const font='Segoe UI', D='#111827',B='#303F54', M='#566377',T='#00796F',R='#C82429',A='#49E3C9',W='#FFFFFF', gray='#F6F8FA'
const none={fill:'none',width:0,style:'solid'}
const logo=await fs.readFile(path.join(tmp,'Image3.png'))
const csv=async file=>{const [head,...lines]=(await fs.readFile(file,'utf8')).trim().split(/\r?\n/);return lines.map(row=>Object.fromEntries(head.split(',').map((k,i)=>[k,row.split(',')[i]])))}
const tr=(sl,name,str,x,y,w,h,px=24,col=B,bold=false,align='left',fill='none',pad=0)=>{
 let a=sl.shapes.add({geometry:'textbox',name,position:{left:x,top:y,width:w,height:h},fill,line:none})
 a.text=str
 a.text.style={typeface:font,fontSize:px,bold,color:col,alignment:align,verticalAlignment:'middle',wrap:'square',autoFit:'none',insets:{left:pad,right:pad,top:0,bottom:0}}
 return a
}
function photo(s,key,x,y,h,alt){s.images.add({blob:img[key],contentType:'image/png',fit:'contain',alt,position:{left:x,top:y,width:h*9/16,height:h}})}
const imageSrc='Logo Học viện Kỹ thuật Mật mã trích từ trang 1 của slide MyQuizApp do nhóm 7 cung cấp.'
function page(tag,title,notes,sources,accent=T,dark=false){
 let s=pres.slides.add(),i=pres.slides.items.length
 s.background.fill=dark?D:(i%2?W:gray)
 tr(s,'Mục',tag,56,28,1040,28,16,dark?'#FF837C':accent,true)
 if(title)tr(s,'Tiêu đề',title,55,59,1101,58,37.333333,D,true)
 s.images.add({blob:logo,contentType:'image/png',alt:'Học viện Kỹ thuật Mật mã',fit:'contain',position:{left:1163,top:27,width:62,height:62}})
 tr(s,'Chân trang','Học viện Kỹ thuật Mật mã',56,669,515,28,15,dark?'#BBC4D4':M)
 tr(s,'Trang',String(i),1165,669,58,27,16,dark?W:R,true,'right')
 s.speakerNotes.text=notes+'\n\nNguồn: '+sources+(i===1?'\n'+imageSrc:'')
 return s
}
function section(s,label,body,x,y,w,h=88,color=T,size=24){
 tr(s,label,label,x,y,w,36,25,color,true)
 tr(s,'Diễn giải '+label,body,x,y+41,w,h,size,B)
}
function line(s,txt,y=578,h=65,color=T,fill='#E6F6F2',fontSize=23){
 tr(s,'Nhận xét',txt,56,y,1168,h,fontSize,color,true,'left',fill,18)
}
function tbl(sl,rows,x,y,widths,rh,sz=21,hi=true){
 const nc=widths.length,nr=rows.length
 const table=sl.tables.add({rows:nr,columns:nc,left:x,top:y,width:widths.reduce((a,b)=>a+b,0),height:rh*nr,columnWidths:widths,values:rows})
 table.styleOptions={headerRow:false,bandedRows:false,firstColumn:false}
 table.borders.assign({fill:'#E1E6EC',width:0.7,style:'solid'})
 for(let r=0;r<nr;r++){
 table.rows[r].height=rh
 for(let c=0;c<nc;c++){
 const cell=table.getCell(r,c),hot=hi&&c==nc-1
 cell.fill=r===0?(hot?'#0C7169':D):hot?(r%2?'#EBF9F5':'#DBF3EE'):(r%2?'#F5F7FA':W)
 cell.margins={top:2,bottom:2,left:12,right:9};cell.anchor='center'
 cell.text.style={typeface:font,fontSize:r===0?sz-1:sz,bold:r===0||c===0||hot,color:r===0?W:hot?T:c===0?D:B,alignment:'left',verticalAlignment:'middle',wrap:'square',autoFit:'none'}
 }}
}
function chart(s,labels,names,data,max,step){
 const style={typeface:font,fontSize:18,fill:B}
 s.charts.add('bar',{position:{left:50,top:184,width:741,height:350},categories:labels,
 series:names.map((name,i)=>({name,categories:labels,values:data[i],fill:i?'#008F81':'#DC3435'})),
 barOptions:{direction:'bar',grouping:'clustered',gapWidth:60,overlap:-10},
 hasLegend:true,legend:{position:'top',textStyle:style,overlay:false},chartFill:'none',plotAreaFill:'none',
 xAxis:{textStyle:style,majorGridlines:null,line:none},yAxis:{min:0,max,majorUnit:step,numberFormatCode:'0',textStyle:{...style,fontSize:15},line:none,majorGridlines:{fill:'#D8DFE6',width:1,style:'solid'}},
 dataLabels:{showValue:true,position:'outEnd',numberFormatCode:'0',numberFormatSourceLinked:false,textStyle:{...style,fontSize:16,bold:true}}})
}
const prev='bq-work/ANDROID_LIVE_2026-12-16.md, bq-results/bq-LIVE-95ce7524.csv'
const pilot='bq-work/ANDROID_PILOT_2026-12-16.md, bq-results/bq-Study-992a9a60.csv'
const now='bq-work/ANDROID_LAB_2026-12-16.md, bq-results/bq-lab-5e6fa660/'
const code='Fluxio-Android/app/src/main/java/com/example/fluxio/'

const probe='bq-work/ANDROID_DEVICE_2026-12-16.md, bq-results/'
const upload=code+'transfer/upload/'
const m3=(await csv(path.join(root,'bq-M3-589cbfa4.csv'))).filter(d=>d.stage==='pair')
const m6=await csv(path.join(root,'bq-M6-589cbfa4.csv'))
const add=(n,...args)=>{const sl=page(...args);sl.moveTo(n-1);return sl}
const edit=(number,name,value)=>{
 const field=base[number-1].shapes.items.find(o=>o.name===name)
 field.text.replace(field.text.toString(),value)
}
const row=(s,n,title,body,y)=> {
 tr(s,'Bước '+n,n,56,y,88,90,46,T,true)
 tr(s,'Nội dung '+n,title,162,y,353,90,26,D,true)
 tr(s,'Giải thích '+n,body,531,y,691,90,23,B)
}
const notes=(i,txt,source)=>base[i-1].speakerNotes.text=txt+'\n\nNguồn: '+source
const paired=(s,data,metric,keys,labels,max,step)=>chart(s,['Cặp 1','Cặp 2','Cặp 3','Cặp 4'],labels,keys.map(k=>data.filter(d=>d.preset===k).map(d=>Number(d[metric])/1000)),max,step)
let s
const live=(await csv(path.join(root,'bq-LIVE-95ce7524.csv'))).filter(r=>r.block!=='0')
const files=['AndroidUploadSource.kt','AndroidUploadPolicy.kt','FluxioClient.kt','AndroidUploadHttp.kt','UploadExecution.kt']
const lines=await Promise.all(files.map(async f=>(await fs.readFile(path.join(work, f.startsWith('Android')?upload:code, f),'utf8')).split(/\r?\n/)))
const snippet=(file,indexes)=>indexes.map(i=>lines[file][i-1].trim()).join('\n')
const clean=i=>{
 const sl=base[i-1]
 for(const a of [...sl.shapes.items]) if(!['Mục','Tiêu đề','Chân trang','Trang'].includes(a.name)) a.delete()
 return sl
}
const cell=(i,r,c,v)=>{const t=base[i-1].tables.items[0].getCell(r,c).text;t.replace(t.toString(),v)}
const head=(i,tag,title)=>{edit(i,'Mục',tag);edit(i,'Tiêu đề',title)}
const addNotes=(i,txt)=>{const n=base[i-1].speakerNotes; n.text=n.text.toString().replace(/\n* */,'').replace('Nguồn:',txt+'\n\nNguồn:')}

const utils=await import(pathToFileURL(path.join(skill,'container_tools/artifact_tool_utils.mjs')))
const notesHeader=t=>({runs:[{run:t,style:{bold:true}}]})
const notesItem=t=>({bulletCharacter:'•',marginLeft:228600,indent:-114300,spaceAfter:0,runs:[{run:t}]})
const makeSpeakerNotesParagraphs=utils.makeSpeakerNotesParagraphs??(({cues,sources})=>[notesHeader('Notes'),...cues.map(notesItem),{runs:[]},{runs:[]},notesHeader('Sources'),...sources.map(notesItem)])
const refs=["https://developer.android.com/reference/android/content/ContentResolver","https://developer.android.com/reference/android/view/FrameMetrics","https://developer.android.com/develop/connectivity/network-ops/reading-network-state","https://developer.android.com/develop/background-work/services/fgs"]
const para=(sl,title,desc,x,y,w)=>{tr(sl,'Panel heading',title,x,y,w,46,26,D,true);tr(sl,'Giải thích',desc,x,y+55,w,112,24,B)}
const metric=(sl,name,v,x,y,w=540)=>{tr(sl,'Panel heading',name,x,y,w,44,24,D,true);tr(sl,'Giá trị',v,x,y+47,w,77,48,T,true)}
const change=(i,map)=>{for(const [key,value] of Object.entries(map))edit(i,key,value)}
s=add(2,'BỐI CẢNH NGHIÊN CỨU','Khi tạm dừng, Fluxio có thể giữ lại bao nhiêu dữ liệu?',
'Kính mời thầy và các bạn nhìn vào một lần truyền thật trên máy ảo. Con số trên thanh tiến độ và lượng dữ liệu dùng lại khác nhau vì Android ghi vào luồng trước khi máy chủ xác nhận. Chúng em sẽ quay lại chính ví dụ này ở phần demo.',
now+'resume-lab.csv, dòng PAUSED và COMPLETED. Số MiB bằng số byte chia cho 1.048.576.',R)
tr(s,'Tình huống','Người dùng đang tải một tệp 36 MiB lên máy chủ thì phải tạm dừng.',56,141,1168,63,29,B)
metric(s,'Android đã ghi vào luồng gửi','8,25 MiB',56,243)
metric(s,'Máy chủ đã xác nhận','7 MiB',651,243)
tr(s,'Câu hỏi','Nếu tiếp tục từ mốc 8,25 MiB, ứng dụng có thể bỏ sót dữ liệu. Nếu gửi lại từ đầu, người dùng phải chờ truyền lại cả 7 MiB đã có trên máy chủ.',56,395,1144,108,25,B)
line(s,'Nhóm nghiên cứu cách rút ngắn thời gian tải lên trên Android mà vẫn khôi phục đúng dữ liệu khi gián đoạn.',551,87,T,'#E6F6F2',22)
const control=base[1].images.items.find(x=>x.frame.height>250)
control.replace({blob:await fs.readFile(path.join(lab,'normal-controls.png')),contentType:'image/png',fit:'contain',alt:'Bản Normal với một tác vụ và chế độ ghi tiến độ sau mỗi 256 KiB'})
head(2,'KHẢO SÁT BẢN NORMAL','Một tệp 36 MiB khiến Android phải làm thêm việc gì?')
change(2,{'Chi phí đọc tệp':'Ghi thêm 36 MiB vào cache','Diễn giải Chi phí đọc tệp':'Normal tạo bản sao để đọc từng vùng của tệp. Nếu nguồn đã hỗ trợ đọc theo vị trí, bước sao chép này có thể bỏ qua.','Độ phản hồi của giao diện':'Phát tiến độ sau mỗi lần ghi','Diễn giải Độ phản hồi của giao diện':'Với bộ đệm 64 KiB, tệp 36 MiB tương ứng 576 lần ghi đầy bộ đệm. Ứng dụng còn báo khi máy chủ xác nhận từng phần.','Khả năng tiếp tục':'Ghi tiến độ tạm 144 lần','Diễn giải Khả năng tiếp tục':'Cứ 256 KiB, ứng dụng ghi một mốc vào Room. Những mốc này chỉ phản ánh lượng đã gửi, chưa đủ để quyết định phần nào có thể dùng lại.'})
notes(2,'Đây là khảo sát kỹ thuật trên bản đối chứng do nhóm xây dựng. 36 × 1.024 / 64 = 576 là số bộ đệm đầy tương đương. Số lần phát trạng thái còn tính các sự kiện khác. Ảnh bên phải cho thấy cấu hình cố định của Normal.',now+'normal-lab.csv và normal-controls.png. '+code+'FluxioClient.uploadPart. '+upload+'AndroidUploadPolicy.kt.')
s=add(4,'KHẢO SÁT TÀI LIỆU ANDROID','Những đặc điểm của Android chi phối cách tải tệp',
'Nhóm đối chiếu tài liệu Android Developers với luồng truyền của Fluxio. Các API cho biết có thể quan sát hoặc điều khiển điều gì. Để biết thay đổi có hữu ích trên Fluxio hay không, nhóm phải đo trên cùng đầu vào.',
refs.join('\n'),R)
tbl(s,[['Tài liệu Android Developers','Đặc điểm cần lưu ý','Cách Fluxio xử lý'],
['ContentResolver','Một URI có thể trả về luồng chỉ đọc tuần tự.','Kiểm tra khả năng đổi vị trí đọc trước khi bỏ bản sao.'],
['FrameMetrics','Mỗi khung hình có thời gian xử lý và thời hạn riêng.','Đo thời gian khung hình và đếm số khung vượt hạn.'],
['NetworkCallback','Android báo khi mạng mặc định thay đổi.','Đợi mạng trở lại trước khi thử gửi tiếp.'],
['Foreground service','Người dùng có thể theo dõi tác vụ đang chạy qua thông báo.','Duy trì lượt tải do người dùng bắt đầu khi họ rời màn hình.']],56,141,[317,410,441],78,21,false)
line(s,'Nhóm giữ nguyên giao thức truyền để kiểm tra tác động của các thay đổi ở phía Android.',557,76,T,'#E6F6F2',22)
head(3,'QUY TRÌNH TRUYỀN TỆP','Fluxio chia tệp 36 MiB thành 36 phần như thế nào?')
change(3,{'Giải thích 01':'Android mở tệp qua URI. Trong phép thử này, mỗi phần dài 1 MiB và có vị trí bắt đầu riêng.','Giải thích 03':'Sau khi máy chủ xác nhận một phần, Fluxio lưu biên nhận vào Room rồi cập nhật giao diện Compose.','Nhận xét':'Khi tải tiếp, Fluxio kiểm tra lại từng phần đã lưu trước khi quyết định gửi lại hay dùng tiếp.'})
s=add(6,'ĐỊNH HƯỚNG GIẢI PHÁP','Ba câu hỏi dẫn đến sáu thay đổi trên Android',
'Với mỗi câu hỏi, chúng em xác định trước một chỉ số có thể kiểm chứng. Nếu số lượt ghi giảm nhưng CPU không giảm nhất quán, kết luận chỉ dừng ở số lượt ghi. Nếu tốc độ tăng nhưng khung hình trễ hơn, nhóm công bố cả hai.',
prev+'. '+probe+'bq-M5-160de5c0.csv, bq-M6-589cbfa4.csv.',R)
row(s,'01','Giảm thời gian chờ','M1 đọc trực tiếp. M2 giới hạn số tác vụ song song. Đo riêng thời gian chuẩn bị và thời gian tải cả tệp.',144)
row(s,'02','Giảm công việc lặp lại','M3 gộp cập nhật giao diện. M4 bỏ ghi tạm. Kiểm tra cả thời gian khung hình và số lần ghi vào Room.',286)
row(s,'03','Xử lý gián đoạn','M5 chọn thời điểm thử lại. M6 hủy yêu cầu mạng và duy trì lượt tải khi rời màn hình. Kiểm tra phần dữ liệu dùng lại.',426)
line(s,'Điều kiện chung là máy chủ nhận đủ các phần và nội dung tệp vẫn đúng sau khi tải tiếp.',562,78,T,'#E6F6F2',22)
head(4,'THIẾT KẾ HAI BẢN ANDROID','Normal và Optimized khác nhau ở đâu?')
cell(4,1,3,'Lượng ghi và thời gian')
cell(4,2,2,'Tối đa 4 tác vụ I/O')
cell(4,4,2,'Chỉ lưu khi có xác nhận')
cell(4,5,2,'Tăng dần thời gian chờ')
edit(4,'Nhận xét','Nhóm xây dựng Normal để đối chứng. Hai bản dùng cùng giao thức và bộ đệm 64 KiB, không thêm thời gian chờ giả.')
head(5,'PHƯƠNG PHÁP THỰC NGHIỆM','Nhóm đo từ khi chuẩn bị nguồn đến khi tải xong')
edit(5,'Thiết bị','Máy ảo Android 14, API 34, hai lõi xử lý')
edit(5,'Biến kiểm soát','Nhóm tạo sẵn tệp, chạy từng cấu hình trên cùng máy ảo và chỉ tải về kiểm tra sau khi dừng đồng hồ.')
edit(5,'Nhận xét','Hai đợt đầu dùng các APK cũ. Phần demo dùng giao diện mới. Nhóm phân tích riêng từng đợt vì điều kiện đo khác nhau.')
cell(5,2,1,'4 nhóm lượt chạy, mỗi nhóm gồm 5 cấu hình của cùng APK')
cell(5,3,1,'2 APK, 4 kịch bản tự động và một lượt kiểm tra xuất CSV')
head(6,'PHƯƠNG PHÁP ĐỐI CHỨNG','Làm sao tách tác dụng của từng kỹ thuật?')
edit(6,'Câu dẫn','Mỗi khối gồm 5 lượt trên cùng APK Optimized. Nhóm bật đủ các kỹ thuật ở lượt FULL rồi so với các lượt tắt riêng từng kỹ thuật.')
edit(6,'Nhận xét','Sau 2 lượt làm nóng, nhóm phân tích 4 khối, tổng cộng 20 lượt. Nhóm đảo thứ tự giữa các khối để hạn chế ảnh hưởng của thứ tự chạy.')
head(7,'ĐỐI CHỨNG HAI APK TRÊN MINIO','Thời gian tải giảm 71,4%, mức dùng heap tăng 23,8%')
edit(7,'Đơn vị','Thời gian tải lên tệp 24 MiB trong 4 cặp đo (giây)')
edit(7,'Nhận xét','Cả 8 lượt đều có mã SHA-256 khớp sau khi tải về. Mức giảm 71,4% so sánh hai APK, chưa tách tác dụng của từng kỹ thuật.')
s=add(11,'PHÂN TÍCH SỐ LIỆU MINIO','Vì sao nhóm báo cáo 71,4% khi thời gian dao động?',
'Với bốn quan sát, trung vị là trung bình cộng của hai giá trị giữa sau khi sắp xếp. Lấy 1 trừ tỷ số hai trung vị cho kết quả 71,38%. Nếu tính riêng từng cặp, mức giảm nằm trong khoảng 31,75% đến 87,05%. Tốc độ dao động nên cần nêu cả khoảng quan sát và chiều thay đổi. Heap lấy mẫu mỗi 100 ms. Chưa đo phân bổ bộ nhớ từng luồng hoặc thời điểm dọn rác.',
pilot+', 8 dòng paired, cột durationMs, cpuMs và peakHeapBytes.',R)
tr(s,'Định nghĩa','Nhóm sắp xếp bốn thời gian của từng bản và lấy trung bình hai số ở giữa.',56,130,1168,63,25,B)
tbl(s,[['Bản Android','Bốn lượt theo thứ tự tăng dần (giây)','Trung vị'],
['Normal','4,241       8,961       11,153       13,723','10,057 giây'],
['Optimized','1,675       1,777         3,979         7,612','2,878 giây']],56,214,[263,611,294],59,22)
tr(s,'Tính mức giảm','(10,057 − 2,878) / 10,057 × 100 = 71,4%',56,414,1168,70,35,T,true)
tr(s,'Nhận xét','Optimized nhanh hơn trong cả 4 cặp, nhưng mức giảm từng cặp dao động từ 31,7% đến 87,1%. Bốn cặp chưa đủ để dự đoán mức giảm trên điện thoại khác.',56,504,1151,119,24,B)

head(8,'M1   BỘ NHỚ VÀ I/O','Đọc theo vị trí để tránh sao chép cả tệp')
edit(8,'Dòng trích','Ba dòng trích kiểm tra khả năng đổi vị trí đọc, chọn điểm bắt đầu và cấp bộ đệm 64 KiB.')
edit(8,'Nhận xét','So cùng tệp 36 MiB ở NO_M1 và FULL. Đo thời gian chuẩn bị nguồn và lượng dữ liệu chép thêm vào cache.')
head(9,'M1   THỰC NGHIỆM','Đọc trực tiếp rút ngắn thời gian chuẩn bị ở cả 4 khối')
edit(9,'Nhận xét','Ở khối 1, đọc trực tiếp vẫn mất 200 ms. Nhóm giữ lượt này vì dữ liệu hợp lệ. Mức 9 ms là trung vị, không phải thời gian của mọi lượt.')
head(10,'M2   LẬP LỊCH TÁC VỤ','Phân phối từng phần tệp cho tối đa bốn tác vụ')
edit(10,'Cơ chế','Một coroutine xin địa chỉ tải lên theo hai lô, lần lượt 32 và 4 địa chỉ. Tác vụ nào xong trước nhận phần tiếp theo. Khi hàng đợi đầy, bên cấp việc tạm chờ.')
head(11,'M2   THỰC NGHIỆM','Bốn tác vụ giảm 55,9% thời gian tải so với một tác vụ')
edit(11,'Cơ chế','Mức giảm nhỏ nhất ở khối 2. Một tác vụ mất 24,990 giây, còn bốn tác vụ mất 16,664 giây.')
edit(11,'Nhận xét','Thời gian khung hình P95 tăng từ 63,587 lên 75,644 ms. Trong một lượt đo, 95% số khung có thời gian xử lý không vượt quá P95.')
head(12,'M3   PHÁT LẠI SỰ KIỆN TRÊN COMPOSE','Gộp cập nhật trong 100 ms và báo ngay khi có xác nhận')
edit(12,'Đơn vị','P95 khi phát lại tiến độ trong 3 giây (ms)')
edit(12,'Diễn giải','Số lần phát tiến độ giảm vì UploadMeter vẫn đếm từng lần ghi nhưng gộp các lần báo cho giao diện. Xác nhận vẫn hiển thị ngay.')
edit(12,'Nhận xét','Khi phát lại cùng 384 lần ghi và 4 xác nhận, P95 giảm ở cả 4 cặp. Bài này chưa có tải mạng đồng thời.')
head(13,'M3   ĐO KHI TẢI 36 MiB','Ít khung trễ hơn, vì sao tỷ lệ trễ lại tăng?')
edit(13,'Thiết lập','Nhóm dùng FrameMetrics để so thời gian xử lý từng khung với thời hạn Android cấp cho khung đó.')
edit(13,'Nhận xét','Số khung trễ giảm 44,5%, nhưng tổng số khung giảm 45,4%. Mẫu số giảm nhanh hơn nên tỷ lệ trễ tăng 1,4 điểm phần trăm.')
notes(13,'P95 giảm ở ba trong bốn khối. Riêng khối 1, P95 tăng từ 87,602 lên 150,040 ms. Không loại khối này. 731/855 = 85,50% và 406/467 = 86,94%. Chênh lệch khoảng 1,44 điểm phần trăm. Hai nhóm có số khung và thời lượng tải khác nhau. Chưa đủ căn cứ kết luận giao diện mượt hơn.',prev+'. '+refs[1])
head(14,'M4   LƯU TRẠNG THÁI TRONG ROOM','Bỏ ghi tạm và giữ lại các phần đã xác nhận')
edit(14,'Điều kiện','Mỗi phần 1 MiB có 4 mốc ghi tạm cách nhau 256 KiB. Với 36 phần, Normal ghi tạm 36 × 4 = 144 lần.')
head(15,'M4   ĐỐI CHIẾU DỮ LIỆU','Fluxio phát hiện tệp thay đổi dù kích thước giữ nguyên')
edit(15,'Đơn vị','lần ghi tạm với tệp 36 MiB')
edit(15,'Nhận xét','Mỗi phần dài 6 MiB. Fluxio gửi lại phần 1 và gửi tiếp phần 3, 4 nên chỉ truyền thêm 18 MiB. Tệp tải về khớp SHA-256 với nguồn đã sửa.')
head(16,'M5   KẾT NỐI VÀ THỬ LẠI','Mất mạng và lỗi HTTP 503 cần hai cách xử lý')
edit(16,'Dòng trích','Nếu chưa có mạng mặc định, Fluxio chờ thông báo từ NetworkCallback rồi hủy đăng ký khi kết thúc chờ.')
head(17,'M5   HAI CẶP THỬ BẰNG CHẾ ĐỘ MÁY BAY','Thời gian từ lúc có mạng đến khi gửi xong giảm còn 638 ms')
edit(17,'Nhận xét','638 ms là trung vị của 159 và 1.117 ms sau khi có mạng. Tổng thời gian còn bao gồm lúc thiết bị ngoại tuyến, nên mức giảm nhỏ hơn.')
head(18,'M6   HỦY YÊU CẦU MẠNG','Chuyển lệnh hủy tới OkHttp để ngắt thao tác đang chờ')
edit(18,'Diễn giải','Thời gian hủy trung vị, tính bằng ms. Nếu chỉ hủy coroutine, tác vụ đọc có thể chờ tới khi hết hạn 1.500 ms.')
edit(18,'Nhận xét','Máy chủ nhận 64 KiB nhưng chưa trả lời. Đồng hồ đo đến khi coroutine dừng, chưa gồm thời gian cập nhật màn hình hoặc xóa phiên.')
head(19,'M6   VÒNG ĐỜI ỨNG DỤNG','Rời màn hình và dừng tiến trình là hai tình huống khác nhau')
const resultDir = path.resolve('bq-final/bq-results')
const metrics=JSON.parse(await fs.readFile(path.join(resultDir,'summary.json'),'utf8'))
const titleShape=base[0].shapes.items.find(o=>o.name==='Tên đề tài')
titleShape.delete()
tr(base[0],'Title','Nghiên cứu và tối ưu hiệu năng truyền tải\ntệp tin dung lượng lớn trên nền tảng Android',54,177,1174,152,49.333,W,true)
tr(base[0],'Phạm vi','Tốc độ tải lên, mức sử dụng tài nguyên và khả năng phục hồi khi gián đoạn',56,338,1170,50,26,'#BBC4D4')
notes(1,'Nhóm 9 tập trung vào luồng tải lên. Đích nghiên cứu là các tệp dung lượng lớn. Mọi con số đều gắn với kích thước và thiết bị đã đo.', 'Bảng đăng ký L03, E36–F36. Tên trên bìa diễn giải phạm vi đề tài đã đăng ký. '+imageSrc)
const fresh=async (n,files)=>{
 const pics=base[n-1].images.items.filter(o=>o.frame.height>200).sort((a,b)=>a.frame.left-b.frame.left)
 if(pics.length!==files.length)throw Error('Missing image '+n)
 for(const [k,f] of files.entries()) pics[k].replace({blob:await fs.readFile(path.join(resultDir,f+'.png')),contentType:'image/png',fit:'contain',alt:'Fluxio · '+f})
}
await fresh(2,['normal-controls'])
notes(2,'Bản Normal dùng một tác vụ, chép tệp vào cache và lưu tạm sau mỗi 256 KiB. Cả hai bản dùng cùng luồng chia phần.', 'bq-results/normal-controls.png, normal-lab.csv. '+code+'FluxioClient.uploadPart.')
await fresh(20,['normal-live','two-live'])
head(20,'DEMO 1   TỐC ĐỘ GỬI TRÊN ANDROID','So sánh hai bản khi gặp cùng một lỗi HTTP 503')
change(20,{'Diễn giải Normal và Optimized':'Chọn 36 MiB và bật lỗi 503. Chạy từng bản, quan sát lúc gửi lại và chờ đủ 36 ô xanh.',
'Trạng thái của 36 phần':'2. Đọc biểu đồ 15 giây',
'Diễn giải Trạng thái của 36 phần':'Cột xanh là tốc độ gửi theo mẫu. Đường vàng là trung bình 3 giây. Cả hai cùng dùng MiB/s.',
'Tốc độ, CPU và heap':'3. Đối chiếu tài nguyên',
'Diễn giải Tốc độ, CPU và heap':'Xem heap, CPU và số khung trễ. Xuất CSV để so thời gian tải cả tệp và số lần thử lại.'})
notes(20,'Hai ảnh là Normal và Optimized hai tác vụ, chụp ở hai thời điểm khác nhau. Không so phần trăm từ ảnh. Cột xanh tính theo byte đã ghi vào luồng. Đường vàng lấy trung bình ba giây. Tỷ lệ khung trễ cao trên máy ảo cần kiểm chứng trên điện thoại thật.','bq-results/normal-live.png, two-live.png. ExperimentScreen.kt, RuntimePanel.')
const nfmt=(n,d=0)=>Number(n).toLocaleString('vi-VN',{minimumFractionDigits:d,maximumFractionDigits:d})
const secs=r=>nfmt(r.durationMs/1000,3)
const at=(row,col,value)=>cell(21,row,col,String(value))
for(const [i,d] of metrics.demo.entries()){
 const c=i+1
 ;[nfmt(d.stagedBytes/1048576),d.peakWorkers,d.publications,d.progressWrites,nfmt(d.scheduledWaitMs),secs(d),d.confirmedParts+' / '+d.parts].forEach((v,r)=>at(r+1,c,v))
}
head(21,'DEMO 1   ĐỐI CHIẾU SỐ LIỆU','Cả ba cấu hình đều thử lại một lần và hoàn tất 36 phần')
edit(21,'Nhận xét',metrics.comment)
notes(21,'Một lượt cho mỗi cấu hình. Thời gian hẹn thử lại là khoảng chờ theo chính sách. Còn thời gian thực tế phụ thuộc cả lịch chạy, mạng và công việc của ứng dụng.', 'bq-results/normal-lab.csv, two-lab.csv, optimized-lab.csv')
s=add(26,'THỰC NGHIỆM   TẢI LÊN KHÔNG GÂY LỖI','Khi tăng dung lượng tệp, thời gian tải thay đổi ra sao?',metrics.large_note,'bq-results/summary.json và các dòng COMPLETED của các lượt không lỗi. Tốc độ bằng MiB đã xác nhận chia cho số giây thực tế.',R)
tbl(s,[['Tệp mẫu','Normal','Optimized','Normal (MiB/s)','Optimized (MiB/s)'],...metrics.largeRows],56,142,[170,205,205,276,312],54,21,false)
tr(s,'Panel heading','Đọc kết quả theo từng cặp',56,421,1120,38,25,D,true)
tr(s,'Giới hạn',metrics.large_text,56,464,1160,78,22,B)
line(s,'Với 500 MiB, thời gian giảm 48,8% nhưng heap đỉnh tăng từ 8,49 lên 9,39 MiB. Việc bỏ bản sao trên đĩa chưa chứng minh ứng dụng dùng ít RAM hơn.',559,84,T,'#E6F6F2',22)
const r=metrics.resume
const opener=pres.slides.items[1]
for(const t of opener.shapes.items){
 const v=t.text.toString()
 if(v.includes('8,25') || v.includes('7 MiB'))t.text.replace(v,v.replaceAll('8,25',r.sent).replaceAll('7 MiB',r.reused+' MiB'))
}
opener.speakerNotes.text='Khi tạm dừng, số đã ghi vào luồng gửi có thể cao hơn lượng đã xác nhận. Đối chiếu chính lượt này ở slide 27.\n\nNguồn: bq-results/resume-lab.csv.'
await fresh(22,['resume-paused'])
head(22,'DEMO 2   TẠM DỪNG VÀ TIẾP TỤC','Phần dữ liệu nào có thể dùng lại khi tải tiếp?')
edit(22,'Diễn giải Khi người dùng tạm dừng rồi tiếp tục','Ứng dụng đã ghi '+r.sent+' MiB vào luồng gửi. Máy chủ xác nhận '+r.reused+' MiB. Chỉ phần đã xác minh mới được dùng lại.')
edit(22,'Diễn giải Thử riêng lệnh hủy trên APK cũ','Fluxio giữ '+r.reused+' MiB và gửi thêm '+r.remaining+' MiB để hoàn tất 36 MiB. Nếu bấm Hủy, ứng dụng sẽ bỏ phiên.')
notes(22,'Bật FULL và tắt 503, tạm dừng sau vài ô xanh. Mốc dừng thay đổi theo thời điểm bấm. Đối chiếu phần đã xác nhận trước và sau khi tiếp tục.','bq-results/resume-lab.csv và resume-paused.png.')
const verify=metrics.verify
await fresh(23,[verify.shot])
head(23,'DEMO 3   ĐỐI CHIẾU CSV','Kiểm tra tốc độ trung bình của cả lượt tải')
change(23,{'Diễn giải 1. Chạy cùng một kịch bản':'Chọn FULL và tắt lỗi 503. Chạy '+verify.size+' MiB. Lượt trong dữ liệu mẫu có mã bắt đầu bằng '+verify.id+'.',
'Diễn giải 2. Kiểm tra phần dữ liệu dùng lại':'Tìm mã lượt trong CSV. Kiểm tra trạng thái COMPLETED, đủ '+verify.count+' phần, không thử lại và không dùng lại dữ liệu.',
'3. Mở chi tiết và xuất CSV':'3. Tính tốc độ sau khi hoàn tất',
'Diễn giải 3. Mở chi tiết và xuất CSV':verify.size+' MiB chia cho '+verify.seconds+' giây bằng '+verify.speed+' MiB/s. Cột xanh chỉ phản ánh từng khoảng lấy mẫu.'})
notes(23,'Thẻ kết quả lấy lượng đã xác nhận mới chia cho toàn bộ thời gian của lượt. Hình minh họa lúc đang truyền. Tìm dòng hoàn tất trong CSV và đối chiếu kết quả.','bq-results/'+verify.file+'-lab.csv và '+verify.shot+'.png.')
cell(5,3,0,'Hai APK bàn giao')
cell(5,3,1,'Thử lỗi 503, tải tiếp và so nhiều dung lượng khi không gây lỗi')
cell(5,3,2,'Đối chiếu từng mã lượt với CSV, số phần, thời gian và lượng dữ liệu đã xác nhận.')
notes(5,'Tách kết quả trên MinIO, các phép thử từng cơ chế và hai APK bàn giao. Không ghép các mốc thời gian ở ba đợt đo.','ANDROID_PILOT_2026-12-16.md, ANDROID_LIVE_2026-12-16.md, bq-results/summary.json.')
edit(25,'Phát hiện',metrics.conclusion)
notes(25,metrics.conclusion+' Các kết quả còn phụ thuộc vào thiết bị, máy chủ và mạng. Nhóm cần thêm điện thoại thật và lượt đo trước khi chọn mức song song mặc định.', 'bq-results/summary.json và bq-LIVE-95ce7524.csv.')
head(24,'ĐÁNH GIÁ KẾT QUẢ','Kỹ thuật nào cho kết quả nhất quán trên máy ảo?')
cell(24,5,1,'Đợi gửi xong')
cell(24,5,4,'Chỉ có 2 cặp thử mất mạng')
cell(24,6,4,'Hủy được cả 4 yêu cầu')
edit(24,'Nhận xét','M1 và M2 cải thiện ở cả 4 khối. M3 giảm số lần phát nhưng chưa chứng minh giao diện mượt hơn. M4 giảm số lần ghi, còn tác động tới CPU chưa ổn định.')
change(25,{'Mục':'KẾT LUẬN VÀ HƯỚNG NGHIÊN CỨU','Kết luận':'Đọc trực tiếp và tải song song giúp giảm thời gian chờ','Phát hiện':'Với tệp 36 MiB, Fluxio tránh ghi thêm 36 MiB vào cache. Tăng từ một lên bốn tác vụ giúp giảm 55,9% thời gian tải trung vị.','Hướng tiếp theo':'Nhóm cần đo lặp trên điện thoại thật để chọn số tác vụ phù hợp. Khi so sánh, cần theo dõi cả thời gian tải, mức dùng heap và tỷ lệ khung hình trễ.'})
edit(25,'Phát hiện','Trong lần tải 1 GiB, hai bản đều xác nhận đủ 64 phần. Optimized mất 323,103 giây, giảm 44,3% so với Normal và tránh sao chép thêm 1 GiB vào cache.')
const round=v=>Math.round(v*1.5)/1.5
const typesize=t=>{if(typeof t.fontSize==='number'&&t.fontSize>0)t.fontSize=round(t.fontSize)}
for(const [idx,sl] of pres.slides.items.entries()){
 const num=idx+1
 for(const shape of sl.shapes.items){
 if(shape.name==='Trang')shape.text.replace(shape.text.toString(),String(num))
 if(shape.name==='Tiêu đề')shape.name='Title'
 if(shape.name==='Kết luận')shape.text.fontSize=40
 typesize(shape.text)
 }
 for(const t of sl.tables.items){
 for(let i=0;i<t.rows.length;i++)for(let j=0;j<t.columns.length;j++){
 const c=t.getCell(i,j);typesize(c.text)
 if(i>0&&j>0&&/^[\d.,\s/%]+( ms| s)?$/.test(c.text.toString()))c.text.alignment='right'
 }}
 let [cue,source]=sl.speakerNotes.text.toString().split(/\s*Nguồn:\s*/)
 if(!source)throw Error('Notes '+num)
 sl.speakerNotes.text=makeSpeakerNotesParagraphs({cues:[cue.trim()],sources:source.trim().split(/\r?\n/).filter(Boolean)})
 if(num>1&&num<30)sl.background.fill=num%2?W:gray
}
await (await PresentationFile.exportPptx(pres)).save(path.join(tmp,'bq-final-draft.pptx'))
