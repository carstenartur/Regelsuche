#!/usr/bin/env python3
"""Build the two reader pages and their typeset PDF versions from the manuscripts."""

import argparse
import html
import os
import re
import subprocess
import tempfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
PUBLISHED = 'https://carstenartur.github.io/Regelsuche/forschungsnotizen/'

TEX = r'''\documentclass[11pt,a4paper]{article}
\usepackage[utf8]{inputenc}
\usepackage[T1]{fontenc}\usepackage{lmodern}
\usepackage{amsmath,amssymb,booktabs,longtable,array,calc}
\usepackage[margin=22mm,top=18mm,bottom=19mm,footskip=9mm]{geometry}
\usepackage{xcolor,hyperref}
\usepackage{microtype}
\definecolor{ink}{HTML}{152B31}\definecolor{accent}{HTML}{006254}
\hypersetup{colorlinks=true,urlcolor=accent,linkcolor=accent,pdftitle={TITLE},pdfsubject={SUBTITLE},pdfauthor={Regelsuche / Primachsenraum},pdflang={LANG}}
\pdfgentounicode=1\input{glyphtounicode}
\newcommand{\tightlist}{\setlength{\itemsep}{0pt}\setlength{\parskip}{0pt}}
\setlength{\parindent}{0pt}\setlength{\parskip}{5pt plus .3pt minus .3pt}
\linespread{1.035}\setlength{\emergencystretch}{2em}\raggedbottom
\newcommand{\real}[1]{#1}
\makeatletter
\renewcommand\section{\@startsection{section}{1}{0pt}{11pt plus 1pt minus 1pt}{3pt}{\normalfont\Large\bfseries\color{ink}}}
\makeatother
\setcounter{secnumdepth}{0}
\begin{document}
{\sffamily\small\color{accent} AUTHOR \hfill DATE}\par\vspace{2pt}
{\color{accent}\hrule height .9pt}\vspace{8pt}
{\Huge\color{ink}TITLE\par}\vspace{2pt}
{\Large\itshape SUBTITLE\par}\vspace{7pt}
BODY
\end{document}
'''


def run(command, **kwargs):
    return subprocess.run(command, check=True, **kwargs)


def build(language, html_only):
    source = (HERE / f'{language}.md').read_text(encoding='utf-8')
    _, header, body = source.split('---', 2)
    meta = dict(item.strip().split(': ',1) for item in header.splitlines() if item.strip())
    german = language == 'de'
    page = 'index.html' if german else 'english.html'
    other = 'english.html' if german else 'index.html'
    other_label = 'English' if german else 'Deutsch'
    pdf = 'primzahlluecken-v1.pdf' if german else 'golomb-keller-prime-gaps-v1.pdf'
    label = 'Forschungsnotizen' if german else 'Research notes'
    proof = 'Prüfprogramm' if german else 'Verifier'
    command = ['pandoc','-f','markdown+raw_tex']
    fragment = run(command + ['-t','html5','--mathml','--wrap=none'],input=body,text=True,capture_output=True).stdout
    # Keep native MathML while letting the few long expressions scroll locally on small screens.
    fragment = re.sub(r'(<math\b(?![^>]*display="block")[^>]*>.*?</math>)',
                      r'<span class="inline-math">\1</span>', fragment, flags=re.DOTALL)
    table_label = 'Mögliche Primzahllücken' if german else 'Possible prime gaps'
    fragment = fragment.replace('<table>', f'<div class="table-scroll" role="region" tabindex="0" aria-label="{table_label}"><table>')
    fragment = fragment.replace('</table>', '</table></div>')
    title = html.escape(meta['title'])
    subtitle = html.escape(meta['subtitle'])
    page_text = f'''<!doctype html>
<html lang="{language}"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>{title} · Regelsuche</title>
<meta name="description" content="{subtitle}"><link rel="alternate" hreflang="{'en' if german else 'de'}" href="{other}">
<link rel="stylesheet" href="../stil.css"><style>
@media screen{{.table-scroll{{max-width:100%;overflow-x:auto}} .inline-math{{display:inline-block;max-width:100%;overflow-x:auto;vertical-align:middle}}}} @media screen and (max-width:40rem){{.table-scroll table{{font-size:.94rem}} .table-scroll th,.table-scroll td{{padding:.3rem .4rem}}}} .kicker{{font-family:var(--sans);color:var(--muted);font-size:.94rem}} h1{{margin-top:.5em}} .deck{{font-size:1.55rem;font-style:italic;line-height:1.22}} .nav{{display:flex;flex-wrap:wrap;column-gap:1.2em;row-gap:.3em}} math[display=block]{{overflow-x:auto;overflow-y:hidden;padding:.45em 0;max-width:100%}} math{{font-family:'STIX Two Math','DejaVu Math TeX Gyre',math}} tr{{break-inside:avoid}} @media print{{.deck{{font-size:15pt}} math[display=block]{{overflow:visible}}}}</style></head>
<body><header><nav class="nav screen-only" aria-label="Navigation"><a href="../">{label}</a><a href="{other}" hreflang="{'en' if german else 'de'}">{other_label}</a><a href="{pdf}">PDF</a><a href="verify.py">{proof}</a></nav></header>
<main><div class="kicker">{html.escape(meta['date'])}</div><h1>{title}</h1><p class="deck">{subtitle}</p>{fragment}</main>
<footer>{html.escape(meta['author'])}</footer></body></html>\n'''
    (HERE/page).write_text(page_text, encoding='utf-8')
    if html_only:
        return
    # Relative links work on the website. Use published URLs in a downloaded PDF.
    links = {'../golomb-keller/': PUBLISHED+'golomb-keller/',
             'verify.py': PUBLISHED+'primzahlluecken/verify.py',
             'README.md': 'https://github.com/carstenartur/Regelsuche/blob/main/docs/forschungsnotizen/primzahlluecken/README.md'}
    pdf_body = re.sub(r'\]\((\.\./golomb-keller/|verify\.py|README\.md)',lambda m: ']('+links[m[1]],body)
    tex_body = run(command + ['-t','latex','--wrap=none'],input=pdf_body,text=True,capture_output=True).stdout
    doc = TEX
    for key in ('title','subtitle','lang','date','author'):
        doc = re.sub(r'\b'+key.upper()+r'\b',lambda _:meta[key],doc)
    doc = doc.replace('BODY',tex_body)
    env = dict(os.environ)
    env.setdefault('SOURCE_DATE_EPOCH','1796688000')
    with tempfile.TemporaryDirectory() as work:
        texfile=Path(work)/'note.tex'
        texfile.write_text(doc, encoding='utf-8')
        for _ in range(2):
            args=['pdflatex','-interaction=nonstopmode','-halt-on-error','note.tex']
            result=subprocess.run(args,cwd=work,env=env,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True)
            if result.returncode:
                raise RuntimeError(result.stdout[-3500:])
        warnings = [line for line in (Path(work)/'note.log').read_text(errors='replace').splitlines() if 'Overfull' in line]
        if warnings:
            print(f'{language}: '+', '.join(warnings))
        (HERE/pdf).write_bytes((Path(work)/'note.pdf').read_bytes())


if __name__ == '__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--html-only',action='store_true')
    options=parser.parse_args()
    for language in ('de','en'):
        build(language, options.html_only)
