import fs from 'node:fs/promises';
import crypto from 'node:crypto';
import {pathToFileURL} from 'node:url';
const root='D:/KMA/Fluxio/.artifact-update-20261204';
const skill='C:/Users/hoang/.codex/plugins/cache/openai-primary-runtime/presentations/26.1201.11735/skills/presentations';
const source=root+'/original-Fluxio-toi-uu-upload-Android.pptx';
await fs.mkdir(root+'/delivery',{recursive:true});
const {finalizePresentation}=await import(pathToFileURL(skill+'/container_tools/artifact_tool_utils.mjs').href);
const result=await finalizePresentation({
 workspaceDir:root,candidatePath:root+'/updated-deck-candidate.pptx',finalPath:root+'/delivery/updated-deck.pptx',
 pythonExecutable:'C:/Users/hoang/.cache/codex-runtimes/codex-primary-runtime/dependencies/python/python.exe',
 integrityValidatorPath:skill+'/container_tools/inspect_presentation_package_integrity.py',
 layoutValidatorPath:skill+'/container_tools/inspect_presentation_layout_geometry.py',
 layoutArgs:['--expected-slide-size-emu','12192000,6858000','--validate-bullet-geometry','--cover-role','preserve','--require-native-table-slide','17','--require-native-table-slide','18'],
 sourcePresentationPath:source,requestedSlideCount:18,
 requiredNativeTableOwnerSlides:[17,18],
 fontPolicy:{basis:'reference',families:['Arial'],referencePath:source,referenceSha256:crypto.createHash('sha256').update(await fs.readFile(source)).digest('hex')},
 verifyArtifactToolImport:true,
 receiptPath:root+'/deck-validation.json'
});
console.log(JSON.stringify(result));
