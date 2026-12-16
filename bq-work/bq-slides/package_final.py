"""Collect only verified uploads. Usage: python package_final.py suite-directory pair-directories..."""
import csv,hashlib,json,sys,shutil,statistics,zipfile,os
from pathlib import Path
root=Path(__file__).resolve().parents[2]
out=root/'bq-final'
dst=out/'bq-results'
dst.mkdir(parents=True,exist_ok=True)
M=1<<20
def fmt(x,d=3):
    return f'{x:.{d}f}'.replace('.',',')
def trim(x):
    return fmt(x,4).rstrip('0').rstrip(',')
def sample(d,name,label):
    files=list(d.glob(name+'-*'))
    for f in files:
        shutil.copyfile(f,dst/(label+f.name[len(name):]))
    with (d/(name+'-lab.csv')).open(encoding='utf-8-sig') as f:
        rows=[{k:(int(v) if v.isdecimal() else v) for k,v in x.items()} for x in csv.DictReader(f)]
    r=rows[-1]
    assert r['status']=='COMPLETED' and r['sizeBytes']==r['confirmedBytes']
    assert r['parts']==r['confirmedParts'] and r['attemptedBytes']+r['reusedBytes']==r['sizeBytes']
    return rows
suite=Path(sys.argv[1])
for label in ['normal','two']:
    shutil.copyfile(suite/(label+'-live.png'),dst/(label+'-live.png'))
demo=[sample(suite,n,n)[-1] for n in ['normal','two','optimized']]
assert all(r['retries']==1 and r['inject503']=='true' and r['sizeBytes']==36*M for r in demo)
a,b=sample(suite,'resume','resume')
assert a['status']=='PAUSED' and b['reusedBytes']==a['confirmedBytes'] and b['resumed']=='true'
r=dict(sent=trim(a['attemptedBytes']/M),reused=trim(b['reusedBytes']/M),remaining=trim(b['attemptedBytes']/M),delta=trim((a['attemptedBytes']-a['confirmedBytes'])/M),stop=a['stopMs'])
pairs={}
for i,d in enumerate(map(Path,sys.argv[2:]),1):
    def read(n):
        f='run'+str(i)+'-'+n
        row=sample(d,n,f)[-1]
        assert row['inject503']=='false' and row['resumed']=='false' and row['retries']==0
        mid=d/f"bq-{n}-{row['sizeBytes']//M}"
        pss=mid.parent/(mid.name+'-pss.txt')
        if mid.with_suffix('.png').exists() and pss.is_file():
            shutil.copyfile(mid.with_suffix('.png'),dst/(f+'-live.png'))
            shutil.copyfile(pss,dst/(f+'-pss.txt'))
            row['pssKiB']=int(pss.read_text(encoding='utf-8-sig').split('TOTAL PSS:')[1].split()[0])
        return dict(row,file=f)
    x,y=read('normal'),read('optimized')
    assert x['sizeBytes']==y['sizeBytes'] and x['preset']=='REFERENCE' and y['preset']=='FULL'
    size=x['sizeBytes']//M
    pairs.setdefault(size,[]).append((x,y))
rows=[]
for size,rr in sorted(pairs.items()):
    t,u=[statistics.median(item[c]['durationMs'] for item in rr)/1000 for c in [0,1]]
    rows.append([str(size)+' MiB',fmt(t)+' s',fmt(u)+' s',fmt(size/t,2),fmt(size/u,2)])
maxsize=max(pairs)
x,y=pairs[maxsize][-1]
v=dict(size=maxsize,seconds=fmt(y['durationMs']/1000),speed=fmt(maxsize*1000/y['durationMs'],2),count=y['parts'],file=y['file'],id=y['runId'][:8],shot=y['file']+('-live' if y.get('pssKiB') else '-running'))
t,u=[statistics.median(item[c]['durationMs'] for item in pairs[maxsize])/1000 for c in [0,1]]
diff=100*(1-u/t)
msg=f"Với {maxsize} MiB, Optimized mất {fmt(u)} giây, "+("giảm " if diff>0 else "tăng ")+fmt(abs(diff),1)+"% so với Normal. "
n,tw,f=demo
comment=f"Normal hẹn thử lại sau 5 giây. FULL hẹn sau {f['scheduledWaitMs']} ms. Mỗi cột là một lượt, nên chưa thể chọn số tác vụ chỉ từ bảng này."
detail='Số cặp theo dung lượng là '+', '.join(f'{size} MiB ({len(rr)} cặp)' for size,rr in sorted(pairs.items()))+'.'
text=msg+('Bảng dùng trung vị thời gian từng bản.' if any(len(p)>1 for p in pairs.values()) else 'Mỗi cỡ tệp chỉ có một cặp, cần đo lặp trước khi suy rộng.')
conclusion=msg+f"Máy chủ thử đã xác minh đủ {v['count']} phần. Mức dùng bộ nhớ vẫn cần theo dõi riêng."
summary=dict(demo=demo,resume=r,verify=v,comment=comment,largeRows=rows,large_note=detail,large_text=text,conclusion=conclusion,allRuns=pairs)
(dst/'summary.json').write_text(json.dumps(summary,ensure_ascii=False,indent=2),encoding='utf8')
for flavor in ('normal','optimized'):
    shutil.copyfile(root/f'Fluxio-Android/app/build/outputs/apk/{flavor}/benchmark/app-{flavor}-benchmark.apk',out/f'Fluxio-{flavor.title()}.apk')
shutil.copyfile(root/'bq-work/bq_device_fixture.py',out/'bq_device_fixture.py')
for k in ('LIVE-95ce7524','Study-992a9a60','M3-589cbfa4','M5-160de5c0','M6-589cbfa4','RESTART-4d744f18'):
    src=root/f'bq-results/bq-{k}.csv'
    shutil.copyfile(src,dst/src.name)
print(text,detail,r,v)
