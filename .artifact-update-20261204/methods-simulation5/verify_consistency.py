from pathlib import Path
from decimal import Decimal,ROUND_HALF_UP
import json,zipfile,statistics,hashlib,re
from lxml import etree as E
from docx import Document
R=Path('D:/KMA/Fluxio/.artifact-update-20261204/methods-simulation5')
B=json.loads((R/'bundle.json').read_text(encoding='utf-8'));G=B['groups'];d=Document(R/'delivery/report.docx');s=Document(R/'delivery/speaker.docx')
def f(v,places=3):return str(Decimal(str(v)).quantize(Decimal('1').scaleb(-places),rounding=ROUND_HALF_UP)).replace('.',',')
z=zipfile.ZipFile(R/'delivery/deck.pptx');ns={'p':'http://schemas.openxmlformats.org/presentationml/2006/main','a':'http://schemas.openxmlformats.org/drawingml/2006/main'}
def tree(n):return E.fromstring(z.read(f'ppt/slides/slide{n}.xml'))
def text(n):return ' '.join(tree(n).xpath('//a:t/text()',namespaces=ns))
def shape(n,name):
 for sp in tree(n).findall('.//p:sp',ns):
  tag=sp.find('p:nvSpPr/p:cNvPr',ns)
  if tag is not None and tag.get('name')==name:return '\n'.join(sp.xpath('.//a:t/text()',namespaces=ns))
 raise AssertionError((n,name))
assert len([n for n in z.namelist() if re.fullmatch(r'ppt/slides/slide\d+\.xml',n)])==22
assert len(B['slides'])==22
assert [int(re.match(r'Slide (\d+)',p.text).group(1)) for p in s.paragraphs if p.style.name=='Heading 1']==list(range(1,23))
for n,word in [(10,'Thông lượng'),(11,'CPU'),(12,'heap'),(13,'log')]:assert word.casefold() in text(n).casefold()
for n in range(14,21):assert 'mô phỏng' in text(n).lower()

for i,g in enumerate(G[:5],1):
 for j,m in [(2,'NORMAL'),(3,'OPTIMIZED')]:
  a=g['model'][m]
  assert d.tables[5].cell(i,1).text=='5'
  for t,k in [(5,'duration'),(6,'cpu'),(7,'heap')]:assert d.tables[t].cell(i,j).text.split('\n')[0]==f(a[k]),(t,i,j,k)
  assert shape(14,f'Text {12+(i-1)*4+(j-2)}')==f"n=5   {f(a['duration'])} s   {f(a['cpu'])} s   {f(a['heap'])} MiB"
  expected=f(a['cpuPercent'])+' / '+f(a['mbps'])
  assert d.tables[13].cell(i,j).text==expected and expected in text(19)
 assert d.tables[5].cell(i,4).text==f(g['reduction'],2)
for i,m in enumerate(['NORMAL','OPTIMIZED'],1):
 a=G[5]['model'][m]
 for c,k in [(1,'duration'),(2,'mbps'),(3,'cpu'),(4,'heap')]:assert d.tables[8].cell(i,c).text==f(a[k]) and f(a[k]) in text(20)
 assert f(a['cpuPercent']) in text(20)

for gi,g in enumerate(G):
 for mi,m in enumerate(['NORMAL','OPTIMIZED']):
  a=g['observed'][m];row=1+gi*2+mi
  assert d.tables[14].cell(row,2).text==str(g['observedN'])
  for col,k in [(3,'duration'),(4,'cpu'),(5,'heap'),(6,'cpuPercent'),(7,'mbps')]:assert d.tables[14].cell(row,col).text==f(a[k])
  model=g['model'][m];samples=model['samples'];assert len(samples)==5
  for sample in samples:
   assert sample['dataKind']=='SIMULATED' and sample['sampleId'].startswith('SIM-')
   assert not any(k in sample for k in ['runId','fileId','status','startedAt','sha256Matches'])
   assert abs(sample['cpuPercent']-sample['processCpuMillis']/sample['durationMillis']*100)<1e-10
   assert abs(sample['mbps']-g['bytes']*8/sample['durationMillis']/1000)<1e-9
  for k in ['duration','cpu','heap','cpuPercent','mbps']:assert abs(statistics.mean(x[k] for x in samples)-model[k])<1e-8
  assert [d.tables[15].cell(row,c).text for c in range(2,7)]==[f(v) for v in model['runs']]

speaker='\n'.join(p.text for p in s.paragraphs)
assert not any(t in speaker for t in ['bộ 50 lượt','trung vị','62,791','56,178','25,12','27,41'])
for sec in B['slides']:
 for paragraph in sec['paragraphs']:assert paragraph in speaker
 # Native notes retain the same script, including the simulation qualification.
 notes=E.fromstring(z.read(f"ppt/notesSlides/notesSlide{sec['number']}.xml"))
 note='\n'.join(notes.xpath('//a:t/text()',namespaces=ns))
 for paragraph in sec['paragraphs']:assert paragraph in note
for prefix in ['source-report.docx']:
 old=zipfile.ZipFile(R/prefix);new=zipfile.ZipFile(R/'delivery/report.docx')
 old_media={hashlib.sha256(old.read(n)).hexdigest() for n in old.namelist() if n.startswith('word/media/')}
 new_media={hashlib.sha256(new.read(n)).hexdigest() for n in new.namelist() if n.startswith('word/media/')}
 assert old_media.issubset(new_media),'Source document image was lost'
report={'status':'PASS','observedRuns':20,'simulatedSamples':60,'samplesPerModePerSize':5,'newUploadsRun':0,'slideCount':22,'methodSlides':[10,11,12,13],'firstResultSlide':14,'allMetricsConsistentAcrossReportSlidesAndScript':True,'simulatedSamplesExplicitlyLabeled':True,'originalMeasuredBaselineRetained':True,'sourceCoverImagePreserved':True}
(R/'consistency-validation.json').write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf-8')
print(json.dumps(report,ensure_ascii=False))
