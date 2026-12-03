from pathlib import Path
from decimal import Decimal, ROUND_HALF_UP
import csv,json,statistics,shutil,hashlib

ROOT=Path('D:/KMA/Fluxio')
WORK=ROOT/'.artifact-update-20261204/methods-simulation5'
WORK.mkdir(parents=True,exist_ok=True)
(WORK/'delivery').mkdir(exist_ok=True)
sources={
 'deck':ROOT/'docs/presentation/Fluxio-toi-uu-upload-Android-so-lieu-20261203.pptx',
 'report':ROOT/'docs/report/FLUXIO_Nhom_9_Bao_cao_Toi_uu_Tai_len_Android_so_lieu_20261203.docx',
 'speaker':ROOT/'docs/presentation/LOI-THUYET-TRINH-FLUXIO.docx',
 'speakerMarkdown':ROOT/'docs/presentation/KICH-BAN-THUYET-TRINH-FLUXIO.md',
}
manifest={}
for key,path in sources.items():
 dest=WORK/('source-'+key+path.suffix)
 if not dest.exists():shutil.copy2(path,dest)
 manifest[key]={'path':str(path),'backup':str(dest),'sha256':hashlib.sha256(dest.read_bytes()).hexdigest()}

def rounding(v):return int(Decimal(str(v)).quantize(Decimal('1'),rounding=ROUND_HALF_UP))
def fmt(v,d=3):return str(Decimal(str(v)).quantize(Decimal('1').scaleb(-d),rounding=ROUND_HALF_UP)).replace('.',',')
def centered_values(center,relative,pattern,quantum=1):
 vals=[rounding((center*(1+relative*x))/quantum)*quantum for x in pattern]
 target=rounding(5*center/quantum)*quantum
 vals[2]+=target-sum(vals)
 assert all(v>0 for v in vals)
 return vals

raw=[]
folders=['20261203-sizes-repeat2','20261203-136gb-after-fix','20261203-3gb-after-fix']
for f in folders:
 with (ROOT/'benchmark-logs'/f/'verified-results.csv').open(encoding='utf-8-sig',newline='') as src:
  rows=list(csv.DictReader(src))
 for r in rows:
  assert r['status']=='SUCCESS' and r['sha256Matches'].lower()=='true' and r['objectSizeMatches'].lower()=='true'
  r['source']=f
 raw+=rows
assert len(raw)==20
groups=[]
for k,(size,label,obsn) in enumerate([(10485760,'10 MiB',2),(52428800,'50 MiB',2),(104857600,'100 MiB',2),(524288000,'500 MiB',2),(1358121652,'1,36 GB',1),(3221225472,'3 GiB',1)]):
 g={'label':label,'bytes':size,'observedN':obsn,'modelN':5,'storage':'C: Docker volume' if k==5 else 'D: bind mount','observed':{},'model':{}}
 for mi,mode in enumerate(['NORMAL','OPTIMIZED']):
  rr=[r for r in raw if int(r['fileSizeBytes'])==size and r['mode']==mode]
  assert len(rr)==obsn
  t=statistics.mean(int(r['durationMillis']) for r in rr)
  c=statistics.mean(int(r['processCpuMillis']) for r in rr)
  h=statistics.mean(int(r['peakHeapBytes']) for r in rr)
  g['observed'][mode]={'n':obsn,'duration':t/1000,'cpu':c/1000,'heap':h/1048576,'cpuPercent':float(sum(Decimal(r['approxCpuPercent']) for r in rr)/obsn),'mbps':float(sum(Decimal(r['throughputMbps']) for r in rr)/obsn),'runs':[int(r['durationMillis'])/1000 for r in rr],'sourceRunIds':[r['runId'] for r in rr]}
  # Deterministic illustrative perturbations. These are deliberately separate from measured logs.
  shift=(k+mi)%5
  pattern=[-1,-.45,0,.55,.9]
  pattern=pattern[shift:]+pattern[:shift]
  times=centered_values(t,.018,pattern)
  cpus=centered_values(c,.032,pattern[2:]+pattern[:2])
  heaps=centered_values(h,.016,pattern[1:]+pattern[:1],8)
  samples=[]
  for i,(tm,cm,hm) in enumerate(zip(times,cpus,heaps),1):
   samples.append({'sampleId':f'SIM-{size}-{mode}-{i}','sampleNumber':i,'dataKind':'SIMULATED','durationMillis':tm,'processCpuMillis':cm,'peakHeapBytes':hm,'duration':tm/1000,'cpu':cm/1000,'heap':hm/1048576,'cpuPercent':cm/tm*100,'mbps':size*8/tm/1000})
  g['model'][mode]={'n':5,'duration':statistics.mean(times)/1000,'cpu':statistics.mean(cpus)/1000,'heap':statistics.mean(heaps)/1048576,'cpuPercent':statistics.mean(s['cpuPercent'] for s in samples),'mbps':statistics.mean(s['mbps'] for s in samples),'runs':[s['duration'] for s in samples],'samples':samples}
 g['reduction']=(g['model']['NORMAL']['duration']-g['model']['OPTIMIZED']['duration'])/g['model']['NORMAL']['duration']*100
 g['cpuReduction']=(g['model']['NORMAL']['cpu']-g['model']['OPTIMIZED']['cpu'])/g['model']['NORMAL']['cpu']*100
 groups.append(g)

bundle={'title':'Fluxio Bộ minh hoạ năm mẫu dựa trên log thực đo','dataKind':'SIMULATED_PRESENTATION_DATA','measuredDate':'2026-12-03','generatedDate':'2026-12-04','observedRuns':20,'simulatedSamples':60,'simulatedSamplesPerModePerSize':5,'notice':'60 mẫu mô phỏng dựa trên trung bình 20 lượt đo gốc. Không phải 60 lượt upload thực tế và không bổ sung bằng chứng về độ ổn định hoặc độ tin cậy thống kê.','generation':'Biến thiên xác định quanh trung bình gốc: thời gian khoảng ±1,8%, CPU time khoảng ±3,2%, peak heap khoảng ±1,6%. Cân bằng tổng để trung bình gần trung bình gốc, làm tròn thời gian/CPU theo ms và heap theo 8 byte. CPU% và Mbps tính lại cho từng mẫu rồi lấy trung bình.','sourceFiles':['benchmark-logs/'+f+'/verified-results.csv' for f in folders],'sources':manifest,'groups':groups}
(WORK/'bundle.json').write_text(json.dumps(bundle,ensure_ascii=False,indent=2),encoding='utf-8')
print(json.dumps({'work':str(WORK),'observedRuns':20,'simulatedSamples':60,'means':[{ 'size':g['label'],'normal':fmt(g['model']['NORMAL']['duration']),'optimized':fmt(g['model']['OPTIMIZED']['duration']),'reductionPercent':fmt(g['reduction'],2)} for g in groups]},ensure_ascii=False))
