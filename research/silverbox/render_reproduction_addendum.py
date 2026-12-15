"""Render the public Silverbox reproduction addendum with embedded fonts."""
import argparse
from pathlib import Path
from datetime import datetime, timezone
import os
import subprocess
import sys
from xml.etree import ElementTree as ET
from xml.sax.saxutils import escape, quoteattr

import matplotlib
from reportlab.lib import colors
from reportlab.lib.pagesizes import A4
from reportlab.lib.styles import ParagraphStyle
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.ttfonts import TTFont
from reportlab.platypus import SimpleDocTemplate, Paragraph, Spacer, Preformatted, LongTable, TableStyle, CondPageBreak
from reportlab.pdfgen.canvas import Canvas

os.environ['SOURCE_DATE_EPOCH'] = str(int(datetime(2026, 12, 14, tzinfo=timezone.utc).timestamp()))
WIDTH = A4[0] - 94
INK = colors.HexColor('#243746')
BLUE = colors.HexColor('#17566b')
fonts = Path(matplotlib.get_data_path()) / 'fonts/ttf'
for family, stem in [('Body', 'DejaVuSans'), ('Mono', 'DejaVuSansMono')]:
    for suffix in ['', '-Bold', '-Oblique', '-BoldOblique']:
        pdfmetrics.registerFont(TTFont(family + suffix, str(fonts / (stem + suffix + '.ttf'))))
    pdfmetrics.registerFontFamily(family, normal=family, bold=family+'-Bold', italic=family+'-Oblique', boldItalic=family+'-BoldOblique')

def clean(value):
    return value.replace('\u2011', '-').replace('\u2013', '-').replace('\u2014', '-')

def rich(node, code_size=8.1):
    output = escape(clean(node.text or ''))
    for child in node:
        text = rich(child, code_size)
        if child.tag in ('strong', 'em'):
            tag = 'b' if child.tag == 'strong' else 'i'
            text = f'<{tag}>{text}</{tag}>'
        elif child.tag == 'code':
            text = f'<font name="Mono" size="{code_size}" color="#17566b">{text}</font>'
        elif child.tag == 'a':
            text = f'<a href={quoteattr(child.attrib["href"])} color="#17566b"><u>{text}</u></a>'
        elif child.tag == 'br':
            text = '<br/>'
        elif child.tag in ('sup', 'sub'):
            text = f'<{child.tag}>{text}</{child.tag}>'
        elif child.tag == 'p':
            text += '<br/>'
        output += text + escape(clean(child.tail or ''))
    return output

def style(name, size=9.6, leading=14.1, **kwargs):
    return ParagraphStyle(name, fontName=kwargs.pop('fontName', 'Body'), fontSize=size, leading=leading, textColor=INK, **kwargs)

BODY = style('body', spaceAfter=7)
H1 = style('h1', 17, 22, fontName='Body-Bold', spaceBefore=14, spaceAfter=9, keepWithNext=True)
H2 = style('h2', 13.2, 18, fontName='Body-Bold', spaceBefore=12, spaceAfter=7, keepWithNext=True)
H3 = style('h3', 10.7, 15, fontName='Body-Bold', spaceBefore=10, spaceAfter=6, keepWithNext=True)
CELL = style('cell', 8, 11.6)
HEADER = style('header', 7.8, 10.7, fontName='Body-Bold')
HEADER.textColor = colors.white

def build(source, destination):
    content = subprocess.check_output(['pandoc', '--from=markdown', '--to=html5', '--wrap=none', str(source)])
    tree = ET.fromstring(b'<article>' + content + b'</article>')
    story = []
    document_title = source.stem
    references_section = False

    def append(node, indent=0):
        nonlocal document_title, references_section
        if node.tag == 'div' and node.attrib.get('class') == 'sourceCode':
            node = node.find('pre')
        if node.tag in ('h1', 'h2', 'h3'):
            heading_text = ''.join(node.itertext())
            references_section = heading_text in ('Quellen', '6. Public references')
            if not story:
                document_title = ''.join(node.itertext())
                story.append(Paragraph(rich(node), style('title', 23, 29, fontName='Body-Bold', spaceAfter=15)))
            else:
                story.append(CondPageBreak(230 if heading_text.startswith('5. Optional:') else 88))
                story.append(Paragraph(rich(node), {'h1':H1, 'h2':H2, 'h3':H3}[node.tag]))
        elif node.tag == 'p':
            story.append(Paragraph(rich(node), BODY))
        elif node.tag in ('ul', 'ol'):
            start = int(node.attrib.get('start', '1'))
            for number, item in enumerate(node.findall('li'), start):
                bullet = f'{number}.' if node.tag == 'ol' else '\u2022'
                list_style = (style('references', 8.2, 11.6, leftIndent=14, firstLineIndent=-11, spaceAfter=2)
                              if references_section else
                              style('list', 9.3, 13.7, leftIndent=14, firstLineIndent=-11, spaceAfter=5))
                story.append(Paragraph(rich(item), list_style, bulletText=bullet))
        elif node.tag == 'blockquote':
            for child in node:
                append(child, indent+1)
        elif node.tag == 'table':
            names = [rich(x, 7.1) for x in node.findall('thead/tr/th')]
            n = len(names)
            if n == 2:
                ratios = [.27, .73]
            elif n == 3:
                ratios = [.22, .37, .41]
            elif n == 4:
                ratios = [.34, .22, .22, .22]
            else:
                ratios = [1/n] * n
            data = [[Paragraph(x, HEADER) for x in names]]
            for row in node.findall('tbody/tr'):
                data.append([Paragraph(rich(x, 7.1), CELL) for x in row])
            table = LongTable(data, colWidths=[WIDTH*x for x in ratios], repeatRows=1, hAlign='LEFT', spaceAfter=11)
            table.setStyle(TableStyle([
                ('BACKGROUND', (0,0),(-1,0),BLUE),
                ('ROWBACKGROUNDS',(0,1),(-1,-1),[colors.white,colors.HexColor('#f0f5f7')]),
                ('VALIGN',(0,0),(-1,-1),'TOP'),
                ('LEFTPADDING',(0,0),(-1,-1),6),('RIGHTPADDING',(0,0),(-1,-1),6),
                ('TOPPADDING',(0,0),(-1,-1),6),('BOTTOMPADDING',(0,0),(-1,-1),6),
                ('LINEBELOW',(0,-1),(-1,-1),.5,colors.HexColor('#b7c9ce'))]))
            story.append(table)
        elif node.tag == 'pre':
            value = clean(''.join(node.itertext()).rstrip())
            longest = max((pdfmetrics.stringWidth(line, 'Mono', 7.6) for line in value.splitlines()), default=1)
            size = min(7.6, 7.6 * (WIDTH-10)/max(longest, 1))
            if size < 6.7:
                raise ValueError(f'Code line too long for a readable page: {source.name}: {size}')
            story.append(Preformatted(value, style('code', size, size*1.52, fontName='Mono', leftIndent=4, spaceBefore=5, spaceAfter=10)))
        elif node.tag == 'hr':
            story.append(Spacer(1, 8))
        else:
            raise ValueError(f'Unsupported block {node.tag}')

    for node in tree:
        append(node)

    def furniture(canvas, doc):
        canvas.saveState()
        canvas.setFont('Body', 7.3)
        canvas.setFillColor(BLUE)
        canvas.drawString(47, A4[1]-27, 'REGELSUCHE / SILVERBOX')
        canvas.drawRightString(A4[0]-47, A4[1]-27, 'REPRODUCTION ADDENDUM | 14 DEC 2026')
        canvas.setStrokeColor(colors.HexColor('#bfd0d5'))
        canvas.line(47,A4[1]-35,A4[0]-47,A4[1]-35)
        canvas.drawString(47,26,'Technical report version 2.1 / Verified results and source-bound reproduction')
        canvas.drawRightString(A4[0]-47,26,str(doc.page))
        canvas.restoreState()

    doc = SimpleDocTemplate(str(destination), pagesize=A4, leftMargin=47, rightMargin=47, topMargin=50, bottomMargin=45,
                            title=document_title, author='Carsten Hammer', subject='Silverbox version 2.1 reproduction addendum, 14 December 2026')
    doc.build(story,onFirstPage=furniture,onLaterPages=furniture,canvasmaker=lambda *a,**kw: Canvas(*a,**{**kw,'invariant':True}))
    print(destination)

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    root = Path(__file__).resolve().parent
    parser.add_argument("--source", type=Path, default=root / "reproduction-addendum-20261214.md")
    parser.add_argument("--output", type=Path, default=root / "reproduction-addendum-20261214.pdf")
    args = parser.parse_args()
    build(args.source, args.output)


if __name__ == "__main__":
    main()
