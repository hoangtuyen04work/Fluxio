import site,os,time
from pathlib import Path
root=Path('D:/KMA/Fluxio/.artifact-update-20261204')
site.addsitedir(str(root/'pydeps'))
os.add_dll_directory(str(root/'pydeps/pywin32_system32'))
import pythoncom
import win32com.client
pythoncom.CoInitialize()
word=None;doc=None
try:
    print('Create isolated Word instance',flush=True)
    word=win32com.client.DispatchEx('Word.Application')
    word.Visible=False
    word.DisplayAlerts=0
    word.Options.UpdateFieldsAtPrint=False
    word.Options.UpdateLinksAtPrint=False
    print('Open staged report',flush=True)
    doc=word.Documents.Open(str(root/'final-report-candidate.docx'),ConfirmConversions=False,ReadOnly=False,AddToRecentFiles=False,Visible=False,NoEncodingDialog=True)
    print('Refresh contents and page references',flush=True)
    doc.Repaginate()
    doc.Fields.Update()
    for toc in doc.TablesOfContents:toc.Update()
    for tof in doc.TablesOfFigures:tof.Update()
    doc.Repaginate()
    for toc in doc.TablesOfContents:toc.UpdatePageNumbers()
    for tof in doc.TablesOfFigures:tof.UpdatePageNumbers()
    doc.SaveAs2(str(root/'delivery/updated-report.docx'),16)
    print('Export PDF with explicit arguments',flush=True)
    doc.ExportAsFixedFormat(OutputFileName=str(root/'delivery/updated-report.pdf'),ExportFormat=17,OpenAfterExport=False,OptimizeFor=0,Range=0,Item=0,IncludeDocProps=True,KeepIRM=True,CreateBookmarks=1,DocStructureTags=True,BitmapMissingFonts=True,UseISO19005_1=False)
    print('PDF ready',flush=True)
finally:
    if doc is not None:doc.Close(False)
    if word is not None:word.Quit()
    pythoncom.CoUninitialize()
