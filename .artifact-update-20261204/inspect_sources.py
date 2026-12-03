import json
import shutil
import zipfile
from pathlib import Path
from docx import Document
import xml.etree.ElementTree as ET

ROOT = Path('D:/KMA/Fluxio')
WORK = ROOT / '.artifact-update-20261204'
WORK.mkdir(exist_ok=True)
files = {
    'slides': ROOT / 'docs/presentation/Fluxio-toi-uu-upload-Android.pptx',
    'report': ROOT / 'docs/report/FLUXIO_Nhom_9_Bao_cao_Toi_uu_Tai_len_Android.docx',
    'speaker': ROOT / 'docs/presentation/LOI-THUYET-TRINH-FLUXIO.docx',
}
for name, source in files.items():
    backup = WORK / ('original-' + source.name)
    if not backup.exists():
        shutil.copy2(source, backup)
    if source.suffix == '.docx':
        doc = Document(backup)
        content = {
            'paragraphs': [{'index': i, 'style': p.style.name, 'text': p.text} for i, p in enumerate(doc.paragraphs)],
            'tables': [{'index': i, 'rows': [[c.text for c in r.cells] for r in t.rows]} for i, t in enumerate(doc.tables)],
            'images': [],
        }
        with zipfile.ZipFile(backup) as z:
            ns = {'a': 'http://schemas.openxmlformats.org/drawingml/2006/main', 'wp': 'http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing'}
            content['media'] = [p for p in z.namelist() if p.startswith('word/media/')]
            rels = ET.fromstring(z.read('word/_rels/document.xml.rels'))
            content['relationships'] = [r.attrib for r in rels]
            for index, p in enumerate(doc.paragraphs):
                if p._p.xpath('.//a:blip'):
                    content['images'].append({'paragraph': index, 'xml': p._p.xml})
        (WORK / f'{name}-content.json').write_text(json.dumps(content, ensure_ascii=False, indent=2), encoding='utf-8')
        (WORK / f'{name}-content.txt').write_text('\n'.join(f"P{x['index']} [{x['style']}] {x['text']}" for x in content['paragraphs']) + '\n' + '\n'.join(f"TABLE {t['index']}\n" + json.dumps(t['rows'], ensure_ascii=False) for t in content['tables']), encoding='utf-8')
        print(name, len(doc.paragraphs), 'paragraphs', len(doc.tables), 'tables', len(content['images']), 'image paragraphs')

