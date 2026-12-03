import fs from 'node:fs/promises';
import crypto from 'node:crypto';
import {pathToFileURL} from 'node:url';
const R='D:/KMA/Fluxio/.artifact-update-20261204/methods-simulation5';
const S='C:/Users/hoang/.codex/plugins/cache/openai-primary-runtime/presentations/26.1123.11515/skills/presentations';
const {finalizePresentation}=await import(pathToFileURL(S+'/container_tools/artifact_tool_utils.mjs').href);
const result=await finalizePresentation({workspaceDir:R,candidatePath:R+'/deck-candidate.pptx',finalPath:R+'/delivery/deck.pptx',pythonExecutable:'C:/Users/hoang/.cache/codex-runtimes/codex-primary-runtime/dependencies/python/python.exe',integrityValidatorPath:S+'/container_tools/inspect_presentation_package_integrity.py',layoutValidatorPath:S+'/container_tools/inspect_presentation_layout_geometry.py',layoutArgs:['--expected-slide-size-emu','12192000,6858000','--expected-slide-count','22','--validate-bullet-geometry','--validate-heading-fit','--require-native-table-slide','19','--require-native-table-slide','20'],requiredNativeTableOwnerSlides:[19,20],fontPolicy:{basis:'reference',families:['Arial'],referencePath:R+'/source-deck.pptx',referenceSha256:crypto.createHash('sha256').update(await fs.readFile(R+'/source-deck.pptx')).digest('hex')},verifyArtifactToolImport:true,receiptPath:R+'/deck-validation.json'});
console.log(JSON.stringify({finalPath:result.finalPath,integrity:result.packageIntegrity?.status,layoutFindings:result.presentationLayout?.finding_count,layoutWarnings:result.presentationLayout?.warning_count,importPassed:result.firstPartyImport?.passed}));
