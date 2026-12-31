"""Offline smoke test for the sensor calibration workspace in the built HTML."""
import csv
import math
import os
import shutil
import subprocess
from pathlib import Path
from tempfile import TemporaryDirectory

from playwright.sync_api import sync_playwright


HTML = (Path(__file__).parent.resolve() / 'target/Regelsuche-Formellabor.html').as_uri()


def download(page, selector, filename=None):
    with page.expect_download() as downloaded:
        # Pace genuine clicks to avoid Chromium throttling bursts of downloads.
        page.click(selector, delay=120)
    file = downloaded.value
    if filename:
        assert file.suggested_filename == filename, file.suggested_filename
    return file.path().read_text(encoding='utf-8-sig')


def report(page):
    return download(page, '#calReport', 'calibration-report.html')


def check_width(page):
    page.set_viewport_size({'width': 360, 'height': 780})
    assert page.evaluate('document.documentElement.scrollWidth <= innerWidth')
    page.set_viewport_size({'width': 1200, 'height': 820})


def check_entry(page, language):
    # A fragment change alone would reuse the previous experiment.
    page.goto('about:blank')
    page.goto(HTML + ('#en/calibration' if language == 'en' else '#calibration'))
    page.wait_for_selector('#calResult')
    assert page.input_value('#locale') == language
    assert page.get_attribute('#calTab', 'aria-pressed') == 'true'
    assert page.input_value('#example') == 'chamber'
    assert page.is_visible('#chamberSource') and page.is_checked('#blind')
    assert page.inner_text('#calBest') and page.inner_text('#calFormula')
    assert page.locator('#calRank tr').count() >= 5
    assert page.locator('#calNext li').count() == 3
    assert page.is_visible('#calReveal') and page.is_visible('#calPlot svg')
    assert page.locator('#calPlot path').count() == 0
    check_width(page)
    page.check('#calStable')
    page.click('#calRun')
    assert ('Cross-validation' if language == 'en' else 'Kreuzvalidierung') in page.text_content('#calBasis')
    check_width(page)
    html = report(page)
    assert ('held-out fit levels' if language == 'en' else 'verdeckte Anpassungsstufen') in html
    assert ('Calibration report' if language == 'en' else 'Kalibrierbericht') in html
    assert 'g0.ID0' in html and 'CC BY 4.0' in html and 'Janne Erik Torvela' in html
    assert '26.423735715' not in html.replace(',', '.')
    assert '<script' not in html and 'Content-Security-Policy' in html


def check_firmware(page):
    assert 'typedef float calibration_value_t' in download(page, '#calHeader', 'calibration.h')
    for board, call in [('arduino', 'analogRead'), ('esp32', 'adc_oneshot_read'),
                        ('stm32', 'HAL_ADC_GetValue')]:
        page.select_option('#calTarget', board)
        assert call in download(page, '#calAdapter', 'calibration_adapter.h')
    before = page.inner_text('#calQuant')
    page.select_option('#calMode', 'fixed')
    assert page.inner_text('#calQuant') != before
    header = download(page, '#calHeader', 'calibration.h')
    tests = download(page, '#calTests', 'calibration_test.c')
    assert 'typedef int32_t calibration_value_t' in header and 'CAL_INPUT_SHIFT' in header
    assert 'INT32_MAX' in tests and '#include "calibration.h"' in tests
    assert 'HAL_ADC_GetValue' in download(page, '#calAdapter', 'calibration_adapter.h')
    html = report(page)
    assert 'STM32' in html and 'Fixed point' in html
    if shutil.which('cc'):
        with TemporaryDirectory() as tmp:
            directory = Path(tmp)
            (directory / 'calibration.h').write_text(header, encoding='utf-8')
            (directory / 'calibration_test.c').write_text(tests, encoding='utf-8')
            subprocess.run(['cc', '-std=c11', '-O2', '-ffp-contract=off', 'calibration_test.c',
                            '-lm', '-o', 'check'], cwd=tmp, check=True, timeout=30)
            subprocess.run([directory / 'check'], cwd=tmp, check=True, timeout=5)


def concealed(page, test_rows):
    rows = ['<img src=invalid>;Reference [V]']
    rows.extend(f'{x};{2*x+1}' for x in range(16))
    rows.extend(f'{x};{y}' for x, y in test_rows)
    page.fill('#xy', '\n'.join(rows))
    assert page.is_hidden('#calResult') and page.is_checked('#blind')
    page.click('#calRun')
    page.wait_for_selector('#calResult')
    assert page.is_visible('#calReveal') and page.is_hidden('#chamberSource')
    assert page.locator('#calPlot path').count() == 0
    html = report(page)
    assert 'Torvela' not in html and '<img' not in html and '&lt;img src=invalid&gt;' in html
    table = download(page, '#calCSV', 'calibration.csv')
    data = list(csv.DictReader(table.splitlines()))
    assert len(data) == 16 and {r['partition'] for r in data} == {'fit', 'selection'}
    assert {float(r['x']) for r in data} == set(range(16))
    assert '987654321' not in table + html
    return (html.split('<h1>', 1)[1], table, page.inner_html('#calPlot'),
            page.text_content('#calNext'), page.inner_text('#calRank'))


def check_custom(page):
    page.fill('#calAbsolute', '0.1')
    page.fill('#calRelative', '1')
    assert page.is_hidden('#calResult')
    # Change every reserved x and y. Even indirect effects on axis scaling,
    # recommendations or validation statistics would change this snapshot.
    before = concealed(page, [(1.25, 987654321), (3.25, 9), (5.25, 11), (7.25, 12)])
    test = [(1.5, 104), (3.5, 108), (5.5, 112), (7.5, 116)]
    # Even conversion of the reserved cells must wait until disclosure.
    assert before == concealed(page, [(1.5, 'bad'), *test[1:]])
    page.click('#calReveal')
    assert page.is_visible('#calStatus.error') and page.is_visible('#calReveal')
    assert page.locator('#calPlot path').count() == 0
    assert download(page, '#calCSV') == before[1]
    assert before == concealed(page, test)
    page.click('#calResult details:has(#calX) summary')
    page.fill('#calX', '4')
    assert page.inner_text('#calY').endswith(' = 9')
    page.fill('#calX', '99')
    assert 'within the measured range' in page.inner_text('#calY')
    choice = page.input_value('#calChoice')
    page.click('#calReveal')
    assert page.input_value('#calChoice') == choice
    score = page.inner_text('#calTest')
    assert 'RMSE 100' in score and 'MAE 100' in score and 'over tolerance 4' in score
    assert page.locator('#calPlot path').count() == 8
    html = report(page)
    assert 'Final test' in html and 'exploratory' not in html and '>116<' in html
    table = list(csv.DictReader(download(page, '#calCSV').splitlines()))
    assert len(table) == 20
    for (x, y), row in zip(test, table[-4:]):
        assert row['partition'] == 'test' and (float(row['x']), float(row['y'])) == (x, y)
        assert math.isclose(float(row['prediction']), 2*x+1)
        assert math.isclose(float(row['residual']), 100)
    check_width(page)
    different = next(value for value in page.locator('#calChoice option:enabled').evaluate_all(
        'opts=>opts.map(o=>o.value)') if value != choice)
    page.select_option('#calChoice', different)
    assert 'Exploratory' in page.inner_text('#calTest') and 'exploratory' in report(page)
    page.select_option('#locale', 'de')
    assert page.input_value('#calChoice') == different
    assert 'explorativ' in report(page)
    page.select_option('#calDirection', 'up')
    assert page.is_hidden('#calResult')
    page.click('#calRun')
    page.wait_for_selector('#calResult')
    page.click('#calReveal')
    assert 'explorativ' in report(page)
    page.uncheck('#blind')
    assert page.is_hidden('#calResult')
    page.click('#calRun')
    page.wait_for_selector('#calResult')
    assert page.is_hidden('#calReveal') and len(download(page, '#calCSV').splitlines()) == 21
    page.fill('#calRelative', '-1')
    page.click('#calRun')
    assert page.is_visible('#calStatus.error') and page.is_hidden('#calResult')
    page.fill('#calRelative', '0')
    page.click('#calForm details summary')
    page.fill('#calMin', '12')
    page.fill('#calMax', '10')
    page.click('#calRun')
    assert page.is_visible('#calStatus.error') and page.is_hidden('#calResult')


def main():
    if not __debug__:
        raise RuntimeError('Run with Python assertions enabled')
    with sync_playwright() as pw:
        browser = pw.chromium.launch(executable_path=os.getenv('CHROMIUM'), args=['--disable-gpu'])
        page = browser.new_page(offline=True, accept_downloads=True)
        page.set_default_timeout(12000)
        errors = []
        page.on('pageerror', lambda e: errors.append(str(e)))
        page.on('request', lambda r: errors.append(r.url) if r.url.startswith('http') else None)
        check_entry(page, 'de')
        check_entry(page, 'en')
        check_firmware(page)
        check_custom(page)
        assert not errors, errors
        browser.close()
        print('Calibration routes, isolation, residuals, reports and firmware downloads passed')


if __name__ == '__main__':
    main()
