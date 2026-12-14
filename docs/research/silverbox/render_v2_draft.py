"""Render a Silverbox Markdown report with embedded fonts and verified equations."""

import argparse
from datetime import datetime, timezone
import hashlib
import os
from pathlib import Path
import subprocess
from xml.etree import ElementTree as ET
from xml.sax.saxutils import escape, quoteattr

import matplotlib
matplotlib.use('Agg')
from matplotlib import font_manager, mathtext
from PIL import Image as PillowImage
from reportlab.lib import colors
from reportlab.lib.pagesizes import A4
from reportlab.lib.styles import ParagraphStyle
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.ttfonts import TTFont
from reportlab.pdfgen import canvas
from reportlab.platypus import (CondPageBreak, Image, KeepTogether, LongTable, PageBreak, Paragraph,
                               Preformatted, SimpleDocTemplate, Spacer, TableStyle)
import yaml


INK = colors.HexColor('#243746')
BLUE = colors.HexColor('#17566b')
WIDTH = A4[0] - 100


def clean(text):
    return text.replace('\u2013', '-').replace('\u2014', '-').replace('\u2011', '-')


def rich(node):
    text = escape(clean(node.text or ''))
    for child in node:
        value = rich(child)
        if child.tag in ('strong', 'em'):
            tag = 'b' if child.tag == 'strong' else 'i'
            value = f'<{tag}>{value}</{tag}>'
        elif child.tag == 'code':
            value = f'<font name="Mono" size="8.5" color="#17566b">{value}</font>'
        elif child.tag == 'a':
            target = child.attrib['href']
            if not target.startswith('https://'):
                raise ValueError(f'PDF reference is not an absolute public link: {target}')
            value = f'<a href={quoteattr(target)} color="#17566b"><u>{value}</u></a>'
        elif child.tag in ('sub', 'sup'):
            value = f'<{child.tag}>{value}</{child.tag}>'
        elif child.tag == 'br':
            value = '<br/>'
        else:
            raise ValueError(f'Unsupported inline element: {child.tag}')
        text += value + escape(clean(child.tail or ''))
    return text


def style(name, face='Body', size=10, leading=14.5, **kwargs):
    kwargs.setdefault('textColor', INK)
    return ParagraphStyle(name, fontName=face, fontSize=size, leading=leading,
                          **kwargs)


def build(source, destination, temporary):
    fonts = Path(matplotlib.get_data_path()) / 'fonts/ttf'
    for family, stem in (('Body', 'DejaVuSerif'), ('Head', 'DejaVuSans')):
        for suffix, file_suffix in (('', ''), ('Bold', '-Bold'), ('Italic', '-Italic' if family == 'Body' else '-Oblique'),
                                    ('BoldItalic', '-BoldItalic' if family == 'Body' else '-BoldOblique')):
            pdfmetrics.registerFont(TTFont(family + suffix, str(fonts / (stem + file_suffix + '.ttf'))))
        pdfmetrics.registerFontFamily(family, normal=family, bold=family+'Bold',
                                      italic=family+'Italic', boldItalic=family+'BoldItalic')
    pdfmetrics.registerFont(TTFont('Mono', str(fonts / 'DejaVuSansMono.ttf')))
    front = yaml.safe_load(source.read_text().split('---', 2)[1])
    report_date = datetime.strptime(front['date'], '%d %B %Y').replace(tzinfo=timezone.utc)
    os.environ['SOURCE_DATE_EPOCH'] = str(int(report_date.timestamp()))
    html = subprocess.check_output(['pandoc', '--from=markdown', '--to=html5', '--mathjax', '--wrap=none', str(source)])
    tree = ET.fromstring(b'<article>' + html + b'</article>')
    body = style('body', size=float(front.get('body_font_size', 10)),
                 leading=float(front.get('body_leading', 14.5)), spaceAfter=7)
    heading = style('section', 'HeadBold', 14, 18, spaceBefore=13, spaceAfter=7, keepWithNext=True)
    subheading = style('subsection', 'HeadBold', 11, 15, spaceBefore=9, spaceAfter=5, keepWithNext=True)
    cell = style('cell', size=8.2, leading=11)
    cell_number = style('cell-number', size=8.2, leading=11, alignment=2)
    header = style('header', 'HeadBold', 8, 10.5, textColor=colors.white)
    story = [Paragraph(front['title'], style('title', 'HeadBold', 23, 28, spaceAfter=12)),
             Paragraph(front['subtitle'], style('subtitle', 'Head', 12, 17, textColor=BLUE, spaceAfter=12)),
             Paragraph(f"{front['author']} | {front['date']} | Version {front['version']}",
                       style('byline', 'Head', 9, 13, spaceAfter=9)),
             Paragraph(front['status'], style('draft', 'HeadBold', 9, 13, textColor=colors.HexColor('#9c4a16'),
                                              backColor=colors.HexColor('#fff2e5'), borderPadding=7, spaceAfter=16))]
    for node in tree:
        if node.tag == 'div' and node.attrib.get('class') == 'sourceCode':
            node = node.find('pre')
            if node is None:
                raise ValueError('Missing preformatted code in Pandoc source block')
        if node.tag in ('h1', 'h2'):
            title = ''.join(node.itertext())
            if title.startswith('Appendix A.') or title == 'References and accompanying artifacts':
                story.append(PageBreak())
            elif node.tag == 'h1':
                story.append(CondPageBreak(80))
            story.append(Paragraph(rich(node), heading if node.tag == 'h1' else subheading))
        elif node.tag == 'p':
            span = node.find('span')
            if span is not None and 'math display' in span.attrib.get('class', ''):
                formula = ''.join(span.itertext()).strip()[2:-2].strip()
                name = hashlib.sha256(formula.encode()).hexdigest()[:16] + '.png'
                image = temporary / name
                mathtext.math_to_image('$' + formula + '$', str(image),
                                      prop=font_manager.FontProperties(size=14), dpi=500, format='png', color='#243746')
                with PillowImage.open(image) as picture:
                    width, height = (value * 72 / 500 for value in picture.size)
                factor = min(1.0, WIDTH / width)
                story.extend([Spacer(1, 5), Image(str(image), width=width*factor, height=height*factor), Spacer(1, 10)])
            else:
                story.append(Paragraph(rich(node), body))
        elif node.tag == 'table':
            names = [rich(value) for value in node.findall('thead/tr/th')]
            if len(names) == 2:
                ratios = (.31, .69) if 'term' in names[0] else (.73, .27)
            elif names[0] == 'Role':
                ratios = (.27, .25, .13, .35)
            elif names[0] == 'Profile':
                ratios = (.27, .27, .27, .19)
            else:
                ratios = (.34, .22, .22, .22)
            rows = [[Paragraph(value, header) for value in names]]
            for row in node.findall('tbody/tr'):
                rows.append([Paragraph(rich(value), cell if i == 0 or names[-1] == 'Chosen arm' and i == 3 else cell_number)
                             for i, value in enumerate(row)])
            table = LongTable(rows, colWidths=[WIDTH*ratio for ratio in ratios], repeatRows=1, hAlign='LEFT', spaceAfter=8)
            table.keepWithNext = True
            table.setStyle(TableStyle([
                ('BACKGROUND', (0,0), (-1,0), BLUE),
                ('ROWBACKGROUNDS', (0,1), (-1,-1), [colors.white, colors.HexColor('#f0f5f7')]),
                ('VALIGN', (0,0), (-1,-1), 'TOP'),
                ('LEFTPADDING', (0,0), (-1,-1), 6), ('RIGHTPADDING', (0,0), (-1,-1), 6),
                ('TOPPADDING', (0,0), (-1,-1), 5), ('BOTTOMPADDING', (0,0), (-1,-1), 5),
                ('LINEBELOW', (0,-1), (-1,-1), .5, colors.HexColor('#b7c9ce'))]))
            story.append(table)
        elif node.tag == 'pre':
            text = clean(''.join(node.itertext()).rstrip())
            story.append(KeepTogether([
                Preformatted(text, style('code', 'Mono', 7.6, 11, leftIndent=6, spaceBefore=4, spaceAfter=9))]))
        else:
            raise ValueError(f'Unsupported block element: {node.tag}')

    def furniture(sheet, doc):
        sheet.saveState()
        sheet.setFont('Head', 7.5)
        sheet.setFillColor(BLUE)
        sheet.drawString(50, A4[1] - 27, 'REGELSUCHE / SILVERBOX TECHNICAL REPORT')
        sheet.drawRightString(A4[0] - 50, A4[1] - 27,
                              front.get('page_label', 'UNPUBLISHED REVIEW DRAFT'))
        sheet.setStrokeColor(colors.HexColor('#bfd0d5'))
        sheet.line(50, A4[1] - 34, A4[0] - 50, A4[1] - 34)
        sheet.drawString(50, 27, front.get('footer',
                         'Version 2.0-draft | 12 December 2026 | Prior v1 DOI unchanged'))
        sheet.drawRightString(A4[0] - 50, 27, str(doc.page))
        sheet.restoreState()

    def deterministic_canvas(*args, **kwargs):
        return canvas.Canvas(*args, **{**kwargs, 'invariant': True})

    document = SimpleDocTemplate(str(destination), pagesize=A4, leftMargin=50, rightMargin=50,
                                 topMargin=49, bottomMargin=45,
                                 title=front['title'] + ' - v' + front['version'], author=front['author'],
                                 subject=front['subtitle'] + '; ' + front.get('pdf_status', 'unpublished review draft'))
    document.build(story, onFirstPage=furniture, onLaterPages=furniture, canvasmaker=deterministic_canvas)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--temporary', type=Path, default=Path('target/pdf-qa/silverbox-v2'))
    parser.add_argument('--source', type=Path)
    parser.add_argument('--output', type=Path)
    args = parser.parse_args()
    root = Path(__file__).resolve().parent
    args.temporary.mkdir(parents=True, exist_ok=True)
    build(args.source or root / 'technical-report-v2-draft.md',
          args.output or root / 'technical-report-v2-draft.pdf', args.temporary)


if __name__ == '__main__':
    main()
