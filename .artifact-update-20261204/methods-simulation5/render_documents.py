from pathlib import Path
import sys,site,os,json
R=Path('D:/KMA/Fluxio/.artifact-update-20261204/methods-simulation5')
deps=R.parent/'pydeps';site.addsitedir(str(deps));os.add_dll_directory(str(deps/'pywin32_system32'))
import pythoncom,win32com.client
pythoncom.CoInitialize();word=None;doc=None
try:
 word=win32com.client.DispatchEx('Word.Application');word.Visible=False;word.DisplayAlerts=0
 word.Options.UpdateFieldsAtPrint=False;word.Options.UpdateLinksAtPrint=False
 for kind in (['report'] if '--only-report' in sys.argv else ['report','speaker']):
  print('Opening '+kind,flush=True)
  doc=word.Documents.Open(str(R/(kind+'-candidate.docx')),ConfirmConversions=False,ReadOnly=False,AddToRecentFiles=False,Visible=False,NoEncodingDialog=True)
  doc.Repaginate();doc.Fields.Update()
  for toc in doc.TablesOfContents:toc.Update()
  for tof in doc.TablesOfFigures:tof.Update()
  if kind=='report':
   for toc in doc.TablesOfContents:toc.Range.Font.Size=12;toc.Range.ParagraphFormat.SpaceAfter=2.5
   for tof in doc.TablesOfFigures:tof.Range.Font.Size=12
  doc.Repaginate()
  for toc in doc.TablesOfContents:toc.UpdatePageNumbers()
  for tof in doc.TablesOfFigures:tof.UpdatePageNumbers()
  for toc in doc.TablesOfContents:toc.Range.Font.Color=0;toc.Range.Font.Underline=0
  for tof in doc.TablesOfFigures:tof.Range.Font.Color=0;tof.Range.Font.Underline=0
  doc.SaveAs2(str(R/'delivery'/(kind+'.docx')),16)
  print('Exporting '+kind,flush=True)
  doc.ExportAsFixedFormat(OutputFileName=str(R/'delivery'/(kind+'.pdf')),ExportFormat=17,OpenAfterExport=False,OptimizeFor=0,Range=0,Item=0,IncludeDocProps=True,KeepIRM=True,CreateBookmarks=1,DocStructureTags=True,BitmapMissingFonts=True,UseISO19005_1=False)
  print(json.dumps({'document':kind,'pages':doc.ComputeStatistics(2)}),flush=True)
  doc.Close(False);doc=None
finally:
 if doc is not None:doc.Close(False)
 if word is not None:word.Quit()
 pythoncom.CoUninitialize()
