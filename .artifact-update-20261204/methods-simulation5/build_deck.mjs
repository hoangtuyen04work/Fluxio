import fs from 'node:fs/promises';
import {FileBlob,PresentationFile} from '@oai/artifact-tool';
const R='D:/KMA/Fluxio/.artifact-update-20261204/methods-simulation5';
const B=JSON.parse(await fs.readFile(R+'/bundle.json','utf8'));const G=B.groups;
const p=await PresentationFile.importPptx(await FileBlob.load(R+'/source-deck.pptx'));
await (await PresentationFile.exportPptx(p)).save(R+'/source-inspected.pptx');
const records=(await fs.readFile(R+'/source-inspected.pptx.inspect.ndjson','utf8')).trim().split(/\r?\n/).map(JSON.parse);
const originals=[...p.slides.items];
const F=(x,d=3)=>(Math.round((x+Number.EPSILON*Math.max(1,Math.abs(x)))*10**d)/10**d).toFixed(d).replace('.',',');
const C={navy:'#10253F',blue:'#2463C5',green:'#157A65',muted:'#5A6B7C',pale:'#EDF4FB',line:'#CFDBE8'};
function find(i,name){const r=records.find(x=>x.slideIndex===i&&x.name===name);if(!r)throw Error(`Missing ${i}/${name}`);return r;}
function set(i,name,value){const r=find(i,name);const s=p.resolve(r.id);if(r.text)s.text.replace(r.text,value);else s.text=value;return s;}
function text(s,name,value,x,y,w,h,pt=16,color=C.navy,bold=false){return s.shapes.add({name,geometry:'textbox',position:{left:x,top:y,width:w,height:h},fill:'none',line:{fill:'none',width:0},text:{text:value,style:{typeface:'Arial',fontSize:pt+'pt',color,bold,verticalAlignment:'middle',insets:0}}});}
function footer(i,value){const r=records.find(x=>x.slideIndex===i&&x.name==='Source note');if(r)set(i,'Source note',value);else text(originals[i],'Source note',value,60,655,1090,42,11,C.muted);}
const simFooter='Nguồn: bộ mẫu mô phỏng từ log Fluxio 03/12/2026. Năm mẫu mỗi nhóm không phải năm lượt đo mới.';
function bar(i,name,value,max){const r=find(i,name);p.resolve(r.id).position={...r.position,width:561.6*value/max};}
function pairs(i,groups,metric,max,suffix){for(const [j,g]of groups.entries()){
 const start=8+9*j;const limit=typeof max==='number'?max:Math.max(g.model.NORMAL[metric],g.model.OPTIMIZED[metric])*1.05;
 for(const [off,m]of [[0,'NORMAL'],[4,'OPTIMIZED']]){set(i,`Text ${start+1+off}`,`${m} (n=5)`);set(i,`Text ${start+4+off}`,F(g.model[m][metric])+' '+suffix);bar(i,`Shape ${start+3+off}`,g.model[m][metric],limit);}
}}
set(7,'Text 5','Môi trường và phạm vi dữ liệu');
set(7,'Text 14','Log gốc: 20 lượt thực đo, n=2 ở 10–500 MiB và n=1 ở 1,36 GB, 3 GiB. Bộ minh hoạ: 5 mẫu mô phỏng mỗi nhóm, tổng 60 mẫu.');
footer(7,'Cách đo ở slide 10–13. Số mẫu mô phỏng không tăng số lượt thực đo hoặc độ tin cậy thống kê.');
for(const i of [9,10,11,12,13,16,17]){set(i,i>=16?'Kicker':'Text 4','BỘ MINH HOẠ MÔ PHỎNG NĂM MẪU');footer(i,simFooter);}
set(9,'Text 5','Bộ minh hoạ theo 5 kích thước tệp');
for(const [j,g]of G.slice(0,5).entries())for(const [name,m]of [[`Text ${12+4*j}`,'NORMAL'],[`Text ${13+4*j}`,'OPTIMIZED']]){
 const a=g.model[m];set(9,name,`n=5   ${F(a.duration)} s   ${F(a.cpu)} s   ${F(a.heap)} MiB`);
}
set(10,'Text 7','Thời gian trung bình của 5 mẫu mô phỏng, thang 0–6 giây');pairs(10,G.slice(0,3),'duration',6,'s');
set(10,'Text 35','Bộ minh hoạ giữ xu hướng gốc: OPTIMIZED có thời gian cao hơn ở 10–100 MiB.');
set(11,'Text 7','Thời gian trung bình của 5 mẫu mô phỏng, thang 0–50 giây');pairs(11,G.slice(3,5),'duration',50,'s');
set(11,'Text 26',`Bộ minh hoạ: chênh ${F(G[3].reduction,2)}% ở 500 MiB và ${F(G[4].reduction,2)}% ở 1,36 GB.`);
set(12,'Text 7','CPU time từ 5 mẫu mô phỏng (giây). Mỗi hàng có thang riêng.');pairs(12,G.slice(0,5),'cpu',null,'s');
set(13,'Text 7','Peak Java heap từ 5 mẫu mô phỏng (MiB). Mỗi hàng có thang riêng.');pairs(13,G.slice(0,5),'heap',null,'MiB');
set(15,'Text 14','Xu hướng trong bộ minh hoạ năm mẫu');
set(15,'Text 15',`500 MiB: ${F(G[3].reduction,2)}% và 1,36 GB: ${F(G[4].reduction,2)}% ít thời gian hơn. CPU time thấp hơn, heap cao hơn.`);
footer(15,'20 lượt đo gốc và 60 mẫu mô phỏng được giữ riêng. Mô phỏng không bổ sung bằng chứng về hiệu năng.');

const ta=originals[16].tables.items[0];
for(const [i,g]of G.slice(0,5).entries()){
 ta.getCell(i+1,1).value='5';
 for(const [c,m]of [[2,'NORMAL'],[3,'OPTIMIZED']])ta.getCell(i+1,c).value=F(g.model[m].cpuPercent)+' / '+F(g.model[m].mbps);
}
set(16,'Subtitle','Profile ổ D, trung bình 5 mẫu mô phỏng cho mỗi chế độ và kích thước');
set(16,'Metric note','CPU (%) và Mbps được tính cho từng mẫu rồi lấy trung bình.\nĐây là bộ minh hoạ, không phải 50 lượt upload mới trên ổ D.');
set(17,'Title','Minh hoạ tệp 3 GiB');
set(17,'Subtitle','Profile ổ C, 5 mẫu mô phỏng mỗi chế độ, dựa trên 1 lượt đo gốc mỗi chế độ');
const tb=originals[17].tables.items[0];
for(const [r,key]of [[1,'duration'],[2,'cpu'],[3,'cpuPercent'],[4,'heap'],[5,'mbps']])for(const [c,m]of [[1,'NORMAL'],[2,'OPTIMIZED']])tb.getCell(r,c).value=F(G[5].model[m][key]);
set(17,'Result note',`Bộ minh hoạ: thời gian chênh ${F(G[5].reduction,2)}%, CPU time chênh ${F(G[5].cpuReduction,2)}%.\nHai object gốc đã xác minh SHA-256. Các mẫu sinh không có object upload tương ứng.`);

function method(title,subtitle,num){
 const s=p.slides.add({width:1280,height:720,background:{fill:'#FFFFFF'}});
 s.shapes.add({geometry:'rect',position:{left:0,top:0,width:14.4,height:720},fill:C.blue,line:{fill:'none',width:0}});
 text(s,'Kicker','CHỈ SỐ VÀ PHƯƠNG PHÁP',60,33,1120,29,10,C.blue,true);
 text(s,'Title',title,60,76,1140,65,28,C.navy,true);
 text(s,'Subtitle',subtitle,76,154,1110,60,17,C.navy);
 text(s,'Page number',String(num),1162,678,50,22,9,C.muted);
 text(s,'Source note','Nguồn: mã ghi chỉ số và log thực nghiệm Fluxio ngày 03/12/2026',60,655,1090,42,11,C.muted);
 return s;
}
function panel(s,name,head,formula,body,x){
 text(s,'Panel heading '+name,head,x,245,510,42,20,C.navy,true);
 text(s,'Formula '+name,formula,x,305,510,84,22,C.blue,true);
 text(s,'Explanation '+name,body,x,405,510,153,17,C.navy);
}
const s10=method('Thời gian upload và thông lượng','Đồng hồ bao quanh toàn bộ luồng tải lên trong ứng dụng',10);
panel(s10,'time','Thời gian upload','Δ System.nanoTime()','Gồm tạo phiên, xin URL, đọc và gửi nội dung, xác nhận complete.\nĐổi chênh lệch nano giây thành giây.',76);
panel(s10,'throughput','Thông lượng payload','S × 8 / T / 1.000.000','S là kích thước tệp theo byte.\nT là thời gian upload theo giây.\nĐơn vị kết quả là Mbps.',665);
text(s10,'Scope note','Chọn tệp và kiểm tra SHA-256 sau upload nằm ngoài cửa sổ đo. Mbps phản ánh tốc độ hoàn tất payload.',76,584,1110,58,14,C.muted);
const s11=method('CPU time và CPU trung bình','Đo process Android trong cùng cửa sổ thời gian upload',11);
panel(s11,'CPU time','CPU time','CPU_cuối − CPU_đầu','Đọc từ Process.getElapsedCpuTime().\nCộng thời gian CPU xử lý của các luồng trong app.\nGiá trị gốc theo mili giây.',76);
panel(s11,'CPU percent','CPU trung bình','CPU_ms / T_ms × 100','T_ms là thời gian upload thực.\nCó thể vượt 100% khi nhiều lõi cùng xử lý.\nKhông phải CPU của toàn máy Windows.',665);
text(s11,'Scope note','CPU time và thời gian người dùng chờ là hai chỉ số khác nhau. Bộ đo chưa xác định mức tiêu thụ pin.',76,584,1110,58,14,C.muted);
const s12=method('Peak Java heap và cách lấy mẫu','Lấy mẫu mỗi 100 ms, bổ sung mẫu đầu và cuối lượt upload',12);
panel(s12,'heap read','Heap đang dùng','Runtime.totalMemory() −\nRuntime.freeMemory()','Đọc số byte Java heap đang sử dụng.\nChia 1.048.576 để trình bày theo MiB.',76);
panel(s12,'heap aggregation','Peak và trung bình nhóm','Peak lượt = max các mẫu','Giữ peak riêng cho từng lượt.\nLấy trung bình các peak trong nhóm.\nMẫu mô phỏng biến thiên quanh peak gốc.',665);
text(s12,'Scope note','Java heap chưa phải tổng RAM RSS/PSS. Chu kỳ 100 ms có thể bỏ qua một đỉnh bộ nhớ rất ngắn.',76,584,1110,58,14,C.muted);
const s13=method('Thu log và tạo bộ minh hoạ','Giữ riêng số đọc trên thiết bị và mẫu sinh bằng công thức',13);
const rows=[['01','Ghi log thật','Mỗi lượt có runId, thời gian, CPU, heap và trace theo từng part.'],['02','Xác minh object','Đối chiếu kích thước và SHA-256 sau upload. Giữ 20 lượt đo gốc.'],['03','Sinh mẫu minh hoạ','Tạo 5 mẫu quanh trung bình mỗi nhóm. Tổng 60 mẫu mô phỏng.'],['04','Tổng hợp nhất quán','Tính lại CPU (%) và Mbps từng mẫu. Slide, báo cáo và lời nói dùng cùng bộ dữ liệu.']];
for(const [i,row]of rows.entries()){
 const y=236+i*92;text(s13,'Step number '+i,row[0],76,y,52,40,17,C.blue,true);
 text(s13,'Panel heading step '+i,row[1],145,y,300,40,18,C.navy,true);
 text(s13,'Step body '+i,row[2],465,y,720,64,16,C.navy);
}
text(s13,'Scope note','Mẫu mô phỏng không có runId đo thật hoặc object upload mới, không tăng số lượt kiểm chứng hiệu năng.',76,610,1110,36,13,C.muted);

const order=[...originals.slice(0,9),s10,s11,s12,s13,...originals.slice(9,14),originals[16],originals[17],originals[14],originals[15]];
p.slides.reorder(order.map(s=>s.id));
for(const [i,s]of p.slides.items.entries()){
 const oldIndex=originals.indexOf(s);
 if(oldIndex>=0){const r=records.find(x=>x.slideIndex===oldIndex&&x.kind==='textbox'&&/^\d{2}$/.test(x.text??'')&&x.position?.left>1150);if(r)p.resolve(r.id).text.replace(r.text,String(i+1).padStart(2,'0'));}
 const sec=B.slides[i];s.speakerNotes.text=sec.paragraphs.join('\n\n')+'\n\nNguồn: AppDiagnostics.kt; '+B.sourceFiles.join('; ')+'; DU-LIEU-MINH-HOA-5-MAU.json (60 mẫu mô phỏng).';
}
await (await PresentationFile.exportPptx(p)).save(R+'/deck-candidate.pptx');
await fs.mkdir(R+'/slide-renders',{recursive:true});
for(const [i,s]of p.slides.items.entries()){
 const png=await p.export({slide:s,format:'png',scale:1});await fs.writeFile(R+`/slide-renders/slide-${String(i+1).padStart(2,'0')}.png`,new Uint8Array(await png.arrayBuffer()));
}
console.log(JSON.stringify({slides:p.slides.items.length,methodSlides:[10,11,12,13],firstResultsSlide:14,dataKind:B.dataKind}));
