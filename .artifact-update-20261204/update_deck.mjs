import fs from 'node:fs/promises';
import {FileBlob,PresentationFile} from '@oai/artifact-tool';
const root='D:/KMA/Fluxio/.artifact-update-20261204';
const data=JSON.parse(await fs.readFile(root+'/measured-data.json','utf8'));
const records=(await fs.readFile(root+'/roundtrip.pptx.inspect.ndjson','utf8')).trim().split(/\r?\n/).map(JSON.parse);
const p=await PresentationFile.importPptx(await FileBlob.load(root+'/original-Fluxio-toi-uu-upload-Android.pptx'));
const fmt=(x,d=3)=>(Math.round((x+Number.EPSILON*Math.max(1,Math.abs(x)))*10**d)/10**d).toFixed(d).replace('.',',');
function rec(i,name){const r=records.find(r=>r.slideIndex===i&&r.name===name);if(!r)throw Error(`Missing ${i}:${name}`);return r;}
function shape(i,name){return p.resolve(rec(i,name).id);}
function set(i,name,text){const r=rec(i,name);const s=p.resolve(r.id);if(r.text)s.text.replace(r.text,text);else s.text=text;}
function bar(i,name,value,max){const r=rec(i,name);shape(i,name).position={...r.position,width:561.6*value/max};}
const C={navy:'#10253F',blue:'#2463C5',green:'#157A65',pale:'#EDF4FB',muted:'#5A6B7C',line:'#CFDBE8'};
function txt(s,name,text,left,top,width,height,size=16,color=C.muted,bold=false){
 return s.shapes.add({name,geometry:'textbox',position:{left,top,width,height},fill:'none',line:{fill:'none',width:0},text:{text,style:{typeface:'Arial',fontSize:size,color,bold,verticalAlignment:'middle',insets:0}}});
}
function footer(i,text){txt(p.slides.items[i],'Source note',text,60,655,1090,42,14.6666666667);}

set(7,'Text 10','Thời gian upload, CPU process và Java heap');
set(7,'Text 14','20 lượt thực đo ngày 03/12: n=2/chế độ ở 10–500 MiB; n=1/chế độ ở 1,36 GB và 3 GiB. Dùng trung bình cộng.');
shape(7,'Text 14').position={...rec(7,'Text 14').position,height:96};
footer(7,'CPU (%) và Mbps: phụ lục slide 17–18. Heap lấy mẫu 100 ms, không phải tổng RAM.');
set(8,'Text 15','ADB reverse: bộ 10 MiB–1,36 GB dùng cổng 9100, MinIO ổ D:. Cặp 3 GiB dùng cổng 9000, Docker volume ổ C:.');
shape(8,'Text 15').position={...rec(8,'Text 15').position,height:84};
footer(8,'Hai chế độ được đối chiếu trong cùng profile; không gộp hai cấu hình lưu trữ.');
for(const [i,g] of data.slice(0,5).entries()){
 for(const [name,mode] of [[`Text ${12+4*i}`,'NORMAL'],[`Text ${13+4*i}`,'OPTIMIZED']]){
  const m=g[mode];set(9,name,`n=${g.n}   ${fmt(m.duration)} s   ${fmt(m.cpu)} s   ${fmt(m.heap)} MiB`);
 }
}
set(9,'Text 8','NORMAL: n / upload (s) / CPU (s) / heap');
set(9,'Text 9','OPTIMIZED: n / upload (s) / CPU (s) / heap');
footer(9,'Trung bình từ log 03/12/2026, profile ổ D:. 1,36 GB = 1.358.121.652 byte; n là mỗi chế độ.');

function pairs(slide,groups,metric,maxes,suffix){
 for(const [j,g]of groups.entries()){
  const start=8+9*j;
  const max=typeof maxes==='number'?maxes:maxes(j,g);
  for(const [offset,mode]of [[0,'NORMAL'],[4,'OPTIMIZED']]){
   set(slide,`Text ${start+1+offset}`,`${mode} (n=${g.n})`);
   set(slide,`Text ${start+4+offset}`,`${fmt(g[mode][metric])} ${suffix}`);
   bar(slide,`Shape ${start+3+offset}`,g[mode][metric],max);
  }
 }
}
set(10,'Text 7','Thời gian upload trung bình, thang 0–6 giây');
pairs(10,data.slice(0,3),'duration',6,'s');
set(10,'Text 35','Ở 10–100 MiB, OPTIMIZED chậm hơn trung bình 0,140–0,332 giây (n=2 mỗi chế độ).');
footer(10,'Nguồn: 20261203-sizes-repeat2/verified-results.csv. Thời gian gồm điều khiển phiên và complete.');
set(11,'Text 7','Thời gian upload trung bình, thang 0–50 giây');
pairs(11,data.slice(3,5),'duration',50,'s');
set(11,'Text 26','Giảm 5,75% ở 500 MiB (n=2); 12,72% ở 1,36 GB (n=1, so sánh mô tả).');
footer(11,'Nguồn: 20261203-sizes-repeat2 và 20261203-136gb-after-fix, verified-results.csv; cùng ổ D:.');
set(12,'Text 7','CPU time trung bình (giây). Thang riêng từng hàng; không so độ dài giữa các kích thước.');
pairs(12,data.slice(0,5),'cpu',(_,g)=>Math.max(g.NORMAL.cpu,g.OPTIMIZED.cpu)*1.05,'s');
footer(12,'CPU time giảm ở cả 5 nhóm ổ D:; 500 MiB giảm 80,74%. Đây không phải số đo pin hoặc thời gian thực.');
set(13,'Text 7','Trung bình peak Java heap (MiB). Thang riêng từng hàng; không phải tổng RAM/RSS/PSS.');
pairs(13,data.slice(0,5),'heap',(_,g)=>Math.max(g.NORMAL.heap,g.OPTIMIZED.heap)*1.05,'MiB');
footer(13,'Nguồn: verified-results.csv của bộ lặp 2 và cặp 1,36 GB. Heap OPTIMIZED cao hơn ở cả 5 nhóm.');
set(15,'Text 12','Upload 3 GiB mới thành công, SHA-256 khớp; download 100 MiB phục hồi trong các bài thử lịch sử.');
set(15,'Text 14','Thời gian giảm ở tệp lớn trong bộ mới');
set(15,'Text 15','500 MiB: −5,75% (n=2); 1,36 GB: −12,72% (n=1). CPU time thấp hơn, Java heap cao hơn.');
footer(15,'10–100 MiB chậm hơn; mẫu ít, chưa khái quát sang thiết bị thật. 3 GiB thuộc profile ổ C: riêng.');

function newSlide(title,subtitle,num){
 const s=p.slides.add({width:1280,height:720,background:{fill:'#FFFFFF'}});
 s.shapes.add({geometry:'rect',position:{left:0,top:0,width:14.4,height:720},fill:C.blue,line:{fill:'none',width:0}});
 txt(s,'Kicker','PHỤ LỤC SỐ LIỆU • 03/12/2026',60,33,1120,29,13.3333333333,C.blue,true);
 txt(s,'Title',title,60,76,1140,65,37.3333333333,C.navy,true);
 txt(s,'Subtitle',subtitle,76,154,1110,60,21.3333333333,C.navy);
 txt(s,'Page number',String(num),1162,678,50,22,12);
 return s;
}
function table(s,values,widths,top,height){
 const t=s.tables.add({rows:values.length,columns:values[0].length,left:76,top,width:1128,height,columnWidths:widths,values});
 t.borders.assign({fill:C.line,width:0.6,style:'solid'});
 t.cells.block({row:0,column:0,rowCount:values.length,columnCount:values[0].length}).assign({
   textStyle:{typeface:'Arial',fontSize:21.3333333333,color:C.navy},margins:{left:12,right:12,top:8,bottom:8},anchor:'center'});
 for(let r=0;r<values.length;r++)for(let c=0;c<values[0].length;c++){
   const cell=t.getCell(r,c);cell.fill=r===0?C.navy:(r%2?C.pale:'#FFFFFF');
   const normalCol=values[0].length===3?1:2;
   cell.text.style={typeface:'Arial',fontSize:21.3333333333,color:r===0?'#FFFFFF':(c===normalCol?C.blue:c===normalCol+1?C.green:C.navy),bold:r===0};
 }
 return t;
}
const a=newSlide('CPU trung bình và thông lượng','Profile ổ D: • cùng nguồn với slide 10–14 • n là số lượt mỗi chế độ',17);
table(a,[['Tệp','n','NORMAL\nCPU (%) / Mbps','OPTIMIZED\nCPU (%) / Mbps'],...data.slice(0,5).map(g=>[g.label,String(g.n),`${fmt(g.NORMAL.cpuPercent)} / ${fmt(g.NORMAL.mbps)}`,`${fmt(g.OPTIMIZED.cpuPercent)} / ${fmt(g.OPTIMIZED.mbps)}`])],[180,80,434,434],238,348);
txt(a,'Metric note','Trung bình các chỉ số từng lượt; CPU (%) = CPU time / thời gian upload × 100.\n10–500 MiB: 2 lượt/chế độ; 1,36 GB: 1 lượt/chế độ.',76,612,1120,44,17.3333333333);
txt(a,'Source note','Nguồn: benchmark-logs/20261203-sizes-repeat2 và 20261203-136gb-after-fix, verified-results.csv.',60,664,1090,30,14.6666666667);
const b=newSlide('3 GiB sau sửa đường truyền','Profile ổ C: riêng • 1 lượt mỗi chế độ • ADB reverse 9000 • 96 part × 32 MiB, tối đa 4 part',18);
const g=data[5];
table(b,[['Chỉ số','NORMAL','OPTIMIZED'],['Thời gian upload (s)',fmt(g.NORMAL.duration),fmt(g.OPTIMIZED.duration)],['CPU time (s)',fmt(g.NORMAL.cpu),fmt(g.OPTIMIZED.cpu)],['CPU trung bình (%)',fmt(g.NORMAL.cpuPercent),fmt(g.OPTIMIZED.cpuPercent)],['Peak Java heap (MiB)',fmt(g.NORMAL.heap),fmt(g.OPTIMIZED.heap)],['Thông lượng (Mbps)',fmt(g.NORMAL.mbps),fmt(g.OPTIMIZED.mbps)]],[480,324,324],238,342);
txt(b,'Result note','Thời gian giảm 8,34%; CPU time giảm 68,55%. Cả hai object đúng size và SHA-256.\nNguồn toàn byte 0; n=1 nên kết quả chỉ mô tả cặp đo, không đánh giá độ ổn định.',76,600,1120,48,17.3333333333);
txt(b,'Source note','Nguồn: benchmark-logs/20261203-3gb-after-fix/verified-results.csv. Heap là Java heap lấy mẫu.',60,664,1090,30,14.6666666667);
for(const [i,s]of p.slides.items.entries()){
 if([7,8,9,10,11,12,13,15].includes(i))s.speakerNotes.text='Cập nhật 04/12/2026 từ log thực đo 03/12. n=2 mỗi chế độ ở 10–500 MiB; n=1 ở 1,36 GB và 3 GiB. Không dùng số liệu mô phỏng. 3 GiB trên ổ C: khác profile ổ D: của các kích thước còn lại.';
}
await (await PresentationFile.exportPptx(p)).save(root+'/updated-deck-candidate.pptx');
await fs.mkdir(root+'/updated-slide-renders',{recursive:true});
for(const [i,s]of p.slides.items.entries()){
 const png=await p.export({slide:s,format:'png',scale:1});
 await fs.writeFile(root+`/updated-slide-renders/slide-${String(i+1).padStart(2,'0')}.png`,new Uint8Array(await png.arrayBuffer()));
}
console.log(JSON.stringify({slides:p.slides.items.length,output:'updated-deck-candidate.pptx'}));
