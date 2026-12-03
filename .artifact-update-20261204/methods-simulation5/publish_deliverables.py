from pathlib import Path
import hashlib
import json
import shutil

workspace = Path('D:/KMA/Fluxio')
task = workspace / '.artifact-update-20261204/methods-simulation5'
validation = json.loads((task / 'consistency-validation.json').read_text(encoding='utf-8'))
assert validation['status'] == 'PASS'

copies = [
    (task / 'delivery/deck.pptx', workspace / 'docs/presentation/Fluxio-toi-uu-upload-Android-minh-hoa-5-mau.pptx'),
    (task / 'delivery/report.docx', workspace / 'docs/report/FLUXIO_Nhom_9_Bao_cao_Toi_uu_Tai_len_Android_minh_hoa_5_mau.docx'),
    (task / 'delivery/speaker.docx', workspace / 'docs/presentation/LOI-THUYET-TRINH-FLUXIO-5-MAU-MINH-HOA.docx'),
    (task / 'speaker.md', workspace / 'docs/presentation/KICH-BAN-THUYET-TRINH-FLUXIO-5-MAU-MINH-HOA.md'),
]

bundle = json.loads((task / 'bundle.json').read_text(encoding='utf-8'))
public_bundle = {key: value for key, value in bundle.items() if key not in {'sources', 'slides'}}
json_target = workspace / 'docs/presentation/DU-LIEU-MINH-HOA-5-MAU.json'
json_bytes = (json.dumps(public_bundle, ensure_ascii=False, indent=2) + '\n').encode('utf-8')

def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()

# All targets are checked before any public file is written.
for source, target in copies:
    assert source.is_file(), source
    if target.exists():
        assert sha(source) == sha(target), f'Existing destination differs: {target}'
if json_target.exists():
    assert json_target.read_bytes() == json_bytes, f'Existing destination differs: {json_target}'

manifest = {'validation': validation, 'pages': {'slides': 22, 'report': 35, 'speaker': 6}, 'files': []}
for source, target in copies:
    if not target.exists():
        shutil.copy2(source, target)
    assert sha(source) == sha(target)
    manifest['files'].append({'path': target.relative_to(workspace).as_posix(), 'sha256': sha(target), 'bytes': target.stat().st_size})
if not json_target.exists():
    json_target.write_bytes(json_bytes)
manifest['files'].append({'path': json_target.relative_to(workspace).as_posix(), 'sha256': sha(json_target), 'bytes': json_target.stat().st_size})
(task / 'delivery-manifest.json').write_text(json.dumps(manifest, ensure_ascii=False, indent=2), encoding='utf-8')
print(json.dumps(manifest, ensure_ascii=False))
