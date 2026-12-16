import path from 'node:path'
import {pathToFileURL} from 'node:url'
const skill=process.env.SKILL_DIR,work=process.cwd(),tmp=path.resolve('bq-work/bq-slides')
const {finalizePresentation}=await import(pathToFileURL(path.join(skill,'container_tools/artifact_tool_utils.mjs')))
const ts=[4,7,8,9,11,17,19,21,25,26,29]
const r=await finalizePresentation({
 maxTotalSlideCount:30,workspaceDir:work,candidatePath:path.join(tmp,'bq-final-draft.pptx'),finalPath:path.resolve('bq-final/Fluxio-Nhom-9.pptx'),
 pythonExecutable:process.env.RUNTIME_PYTHON,
 integrityValidatorPath:path.join(skill,'container_tools/inspect_presentation_package_integrity.py'),
 layoutValidatorPath:path.join(skill,'container_tools/inspect_presentation_layout_geometry.py'),
 layoutArgs:['--expected-slide-size-emu','12192000,6858000','--validate-bullet-geometry',...ts.flatMap(n=>['--require-native-table-slide',String(n)])],
 requiredNativeTableOwnerSlides:ts,requiredNativeChartOwnerSlides:[10,13,15,16,22],
 materializeLiteralChartWorkbooks:false,nativeChartTargetApplication:'powerpoint',
 fontPolicy:{basis:'reference',referencePath:path.resolve('bq-work/bq-slides/bq-template.pptx'),referenceSha256:'cbc71f65a1b12b3e6ef36a3dc4431bf6e10ab6def41ad8ec8efbdbed3c487960',families:['Segoe UI','Consolas']},verifyArtifactToolImport:true,receiptPath:path.join(tmp,'validated30-'+Date.now()+'.json')
})
console.log(r.finalSha256, 'finished')
