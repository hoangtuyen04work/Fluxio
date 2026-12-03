import fs from 'node:fs/promises';
import { FileBlob, PresentationFile } from '@oai/artifact-tool';
const root = 'D:/KMA/Fluxio/.artifact-update-20261204';
const p = await PresentationFile.importPptx(await FileBlob.load(root+'/original-Fluxio-toi-uu-upload-Android.pptx'));
const snapshot = await p.inspect({ select:'$.slides[*]', include:['id','index','elements.id','elements.name','elements.kind','elements.text','elements.position'] });
await fs.writeFile(root+'/deck-inspection.json',JSON.stringify(snapshot,null,2));
await fs.mkdir(root+'/original-slide-renders',{recursive:true});
for (const [i,s] of p.slides.items.entries()) {
  if (![0,7,9,10,11,12,13,15].includes(i)) continue;
  const png=await p.export({slide:s,format:'png',scale:1});
  await fs.writeFile(root+`/original-slide-renders/slide-${i+1}.png`,new Uint8Array(await png.arrayBuffer()));
}
await (await PresentationFile.exportPptx(p)).save(root+'/roundtrip.pptx');
console.log(JSON.stringify({slides:p.slides.items.length,records:snapshot.records?.length,roundtrip:true}));
