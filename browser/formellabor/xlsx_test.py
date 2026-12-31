"""Exercise the local XLSX reader in Chromium. Uses the same Playwright setup as browser_test.py."""
import base64
import io
import os
from pathlib import Path
import struct
from zipfile import ZIP_DEFLATED, ZIP_STORED, ZipFile

from playwright.sync_api import sync_playwright


WORKBOOK = '''<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
    xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
    <sheets><sheet name="First" sheetId="2" r:id="rId2"/>
    <sheet name="Second" sheetId="1" r:id="rId1"/></sheets></workbook>'''
RELS = '''<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
    <Relationship Id="rId1" Type="urn:test/worksheet" Target="worksheets/sheet1.xml"/>
    <Relationship Id="rId2" Type="urn:test/worksheet" Target="/xl/worksheets/sheet2.xml"/>
    </Relationships>'''
STRINGS = '''<sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
    <si><r><t>Zeit</t></r><r><t> [s]</t></r></si><si><t>Wert "y"</t></si></sst>'''
SHEET = '''<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
    <sheetData>
    <row r="1"><c r="A1" t="s"><v>0</v></c>
    <c r="B1" t="inlineStr"><is><t>Größe</t></is></c><c r="C1" t="s"><v>1</v></c></row>
    <row r="2"><c r="A2"><v>0</v></c><c r="C2"><v>1.5E-3</v></c></row>
    <row r="3"><c><v>1</v></c><c t="b"><v>1</v></c><c><v>-2</v></c></row>
    </sheetData></worksheet>'''
EXPECTED = 'Zeit [s]\tGröße\t"Wert ""y"""\n0\t\t1.5E-3\n1\t1\t-2'


def archive(method=ZIP_DEFLATED, sheet=SHEET, rels=RELS, extras=None):
    stream = io.BytesIO()
    with ZipFile(stream, 'w', compression=method) as z:
        z.writestr('xl/workbook.xml', WORKBOOK)
        z.writestr('xl/worksheets/sheet1.xml', '<worksheet/>')
        z.writestr('xl/worksheets/sheet2.xml', sheet)
        z.writestr('xl/sharedStrings.xml', STRINGS)
        z.writestr('xl/_rels/workbook.xml.rels', rels)
        for key, value in (extras or {}).items():
            z.writestr(key, value)
    return stream.getvalue()


def read(page, data, lang='en'):
    return page.evaluate('''async ([data,lang])=>{
      const bytes=Uint8Array.from(atob(data),c=>c.charCodeAt(0));
      try { return {text:await LabWorkbook.read(new File([bytes],'test.xlsx'),lang)} }
      catch(e) { return {error:e.message} }
    }''', [base64.b64encode(data).decode('ascii'), lang])


def main():
    if not __debug__:
        raise RuntimeError("Run with Python assertions enabled")
    with sync_playwright() as pw:
        browser = pw.chromium.launch(executable_path=os.getenv('CHROMIUM'), headless=True, args=['--disable-gpu'])
        page = browser.new_page(offline=True)
        requests = []
        page.on('request', lambda request: requests.append(request.url))
        page.add_script_tag(path=str(Path(__file__).with_name('xlsx.js')))
        assert read(page, archive()) == {'text': EXPECTED}
        assert read(page, archive(ZIP_STORED)) == {'text': EXPECTED}
        relative = RELS.replace('/xl/worksheets/sheet2', 'worksheets/sheet2')
        assert read(page, archive(rels=relative)) == {'text': EXPECTED}
        formula = archive(sheet=SHEET.replace('<v>-2', '<f>A3*2</f><v>-2'))
        assert 'Formeln' in read(page, formula, 'de')['error']
        assert 'formulas' in read(page, formula)['error']
        assert 'external links' in read(page, archive(rels=RELS.replace(
            'Target="/xl/', 'TargetMode="External" Target="https://invalid.example/')))['error']
        assert 'macros' in read(page, archive(extras={'xl/vbaProject.bin': b''}))['error']
        assert 'too large' in read(page, archive(sheet=SHEET.replace('C2', 'DZ2')))['error']
        assert 'too large' in read(page, archive(extras={'oversized': b'0'*(8*1024*1024+1)}))['error']
        # The actual uncompressed stream must fit even if both headers claim a smaller size.
        false_size = bytearray(archive())
        struct.pack_into('<I', false_size, 22, 10)
        struct.pack_into('<I', false_size, false_size.index(b'PK\x01\x02')+24, 10)
        invalid = [
            b'not an XLSX', archive()[:-1], archive(ZIP_STORED).replace(b'1.5E-3', b'2.5E-3'),
            false_size, archive(sheet='<!DOCTYPE worksheet>'+SHEET),
            archive(sheet=SHEET.replace('A2', 'A3')), archive(sheet=SHEET.replace('C2', 'A2')),
            archive(sheet=SHEET.replace('<v>1.5E-3', '<v>NaN')),
            archive(rels=RELS.replace('/xl/worksheets/', '../')),
        ]
        for data in invalid:
            assert 'Invalid' in read(page, data)['error']
        assert not requests, requests
        print('Local XLSX value and integrity checks passed, no requests')
        browser.close()


if __name__ == '__main__':
    main()
