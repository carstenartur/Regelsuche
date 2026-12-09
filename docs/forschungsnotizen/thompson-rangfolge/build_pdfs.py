"""Typeset the two HTML notes as A4 PDFs. Requires ReportLab and DejaVu Serif."""
import os
from html import escape
from pathlib import Path
from urllib.parse import urljoin
from xml.etree import ElementTree as ET

from reportlab import rl_config
from reportlab.lib import colors
from reportlab.lib.enums import TA_LEFT, TA_RIGHT
from reportlab.lib.pagesizes import A4
from reportlab.lib.styles import ParagraphStyle
from reportlab.lib.units import mm
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.ttfonts import TTFont
from reportlab.platypus import KeepInFrame, PageBreak, Paragraph, SimpleDocTemplate, Spacer, Table, TableStyle

HERE = Path(__file__).resolve().parent
SITE = 'https://carstenartur.github.io/Regelsuche/forschungsnotizen/thompson-rangfolge/'
INK = colors.HexColor('#172d32')
TEAL = colors.HexColor('#075e55')
MUTED = colors.HexColor('#425b5f')
WIDTH = A4[0] - 40 * mm - 12


def fonts():
    directory = Path(os.environ.get('DEJAVU_FONT_DIR', '/usr/share/fonts/truetype/dejavu'))
    for name, file in [('PrintSerif', 'DejaVuSerif'), ('PrintSerifBold', 'DejaVuSerif-Bold'),
                       ('PrintSerifItalic', 'DejaVuSerif-Italic'),
                       ('PrintSerifBoldItalic', 'DejaVuSerif-BoldItalic')]:
        pdfmetrics.registerFont(TTFont(name, str(directory / (file + '.ttf'))))
    pdfmetrics.registerFontFamily('PrintSerif', normal='PrintSerif', bold='PrintSerifBold',
                                  italic='PrintSerifItalic', boldItalic='PrintSerifBoldItalic')


def style(name, size, leading, **kw):
    return ParagraphStyle(name, fontName=kw.pop('fontName', 'PrintSerif'), fontSize=size,
                          leading=leading, textColor=kw.pop('textColor', INK), **kw)


def inline(element):
    parts = [escape(element.text or '')]
    for child in element:
        item = inline(child)
        if child.tag == 'a':
            href = escape(urljoin(SITE, child.attrib['href']), quote=True)
            item = f'<a href="{href}" color="#075e55"><u>{item}</u></a>'
        elif child.tag in ('strong', 'em', 'i', 'sub', 'sup'):
            tag = {'strong': 'b', 'em': 'i', 'sup': 'super'}.get(child.tag, child.tag)
            item = f'<{tag}>{item}</{tag}>'
        parts.extend([item, escape(child.tail or '')])
    return ''.join(parts)


def build(html_file, output, language):
    txt = (HERE / html_file).read_text(encoding='utf-8')
    content = txt[txt.index('<article>'):txt.index('</article>') + len('</article>')]
    article = ET.fromstring(content.replace('&nbsp;', '&#160;'))
    title = ''.join(article.find('h1').itertext())
    edition = ''.join(article.find("p[@class='meta']").itertext())
    doc = SimpleDocTemplate(str(HERE / output), pagesize=A4, topMargin=17*mm, bottomMargin=17*mm,
                            leftMargin=20*mm, rightMargin=20*mm, title=title,
                            author='Primachsenraum / Regelsuche', subject=edition, lang=language)
    body = style('Body', 10.1, 13.6, spaceAfter=5)
    heading = style('Heading', 14.8, 18, spaceBefore=5, spaceAfter=4,
                    keepWithNext=True, textColor=TEAL)
    meta = style('Meta', 8, 10.5, spaceAfter=6, textColor=MUTED)
    title_style = style('Title', 23, 26, spaceAfter=8)
    caption = style('Caption', 9.5, 12, spaceAfter=4, fontName='PrintSerifBold')
    cells = [style('CellLeft', 9.5, 12, alignment=TA_LEFT),
             style('CellRight', 9.5, 12, alignment=TA_RIGHT)]
    story = []
    for child in article:
        if child.tag == 'table':
            story.append(Paragraph(inline(child.find('caption')), caption))
            rows = []
            for row in child.findall('.//tr'):
                rows.append([Paragraph(inline(cell), cells[j]) for j, cell in enumerate(row)])
            table = Table(rows, colWidths=[WIDTH * .8, WIDTH * .2], hAlign='LEFT')
            table.setStyle(TableStyle([
                ('BACKGROUND', (0, 0), (-1, 0), colors.HexColor('#e5f1ed')),
                ('BACKGROUND', (0, 3), (-1, 3), colors.HexColor('#f0f7f4')),
                ('VALIGN', (0, 0), (-1, -1), 'MIDDLE'),
                ('LINEBELOW', (0, 0), (-1, -1), .3, colors.HexColor('#a1b6b3')),
                ('TOPPADDING', (0, 0), (-1, -1), 4),
                ('BOTTOMPADDING', (0, 0), (-1, -1), 4)]))
            story.extend([table, Spacer(1, 7)])
        elif child.tag in ('p', 'h1', 'h2'):
            if child.get('class') == 'page-break':
                story.append(PageBreak())
            chosen = meta if child.get('class') == 'meta' else {'p': body, 'h1': title_style,
                                                               'h2': heading}[child.tag]
            story.append(Paragraph(inline(child), chosen))

    def decorate(canvas, _doc):
        width, height = A4
        canvas.setStrokeColor(colors.HexColor('#aec2bd'))
        canvas.setLineWidth(.5)
        canvas.line(22*mm, 12*mm, width-22*mm, 12*mm)
        canvas.setFillColor(MUTED)
        canvas.setFont('PrintSerif', 7.7)
        label = 'Regelsuche · Forschungsnotizen' if language == 'de' else 'Regelsuche · Research notes'
        canvas.drawString(22*mm, 8*mm, label)
        canvas.drawRightString(width-22*mm, 8*mm, str(canvas.getPageNumber()))
    sections = [[]]
    for flowable in story:
        if isinstance(flowable, PageBreak):
            sections.append([])
        else:
            sections[-1].append(flowable)
    pages = []
    for section in sections:
        if pages:
            pages.append(PageBreak())
        pages.append(KeepInFrame(WIDTH, doc.height - 15, section, mode='shrink'))
    doc.build(pages, onFirstPage=decorate, onLaterPages=decorate)


if __name__ == '__main__':
    os.environ.setdefault('SOURCE_DATE_EPOCH', '1796688000')  # Publication date, 2026-12-08 UTC.
    rl_config.invariant = 1
    fonts()
    build('index.html', 'thompsons-wurzel-v2.pdf', 'de')
    build('english.html', 'thompson-order-v2.pdf', 'en')
