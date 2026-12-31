"""Run the packaged JVM search via its actual user interface. Requires JDK 25."""
import json
import os
from pathlib import Path
import subprocess

from playwright.sync_api import sync_playwright


def check(page):
    page.wait_for_selector('#result')
    page.check('#blind')
    page.click('#apitab')
    with page.expect_request('**/search') as post:
        page.click('#javaRun')
    rows = post.value.post_data_json['data'].splitlines()
    # The default 21-row example reserves four rows for the final test and
    # every fifth development row for selection. Only 14 may reach the JVM.
    assert len(rows) == 14
    expected = [line for n, line in enumerate(page.input_value('#xy').splitlines()[:17], 1) if n % 5]
    assert [[float(x) for x in line.split(',')] for line in rows] == [
        [float(x) for x in line.split(';')] for line in expected]
    page.wait_for_selector('#javaCompare')
    page.click('#javaCompare')
    page.wait_for_selector('#result')
    assert page.is_visible('#reveal') and not page.is_visible('#testscore')
    assert 'Java' in page.inner_text('#name')
    page.click('#apitab')
    with page.expect_download() as downloaded:
        page.click('#javaSave')
    report = json.loads(downloaded.value.path().read_text(encoding='utf-8'))
    assert report['formula'] == page.inner_text('#javaFormula') and 'stages' in report
    page.uncheck('#blind')
    assert not page.is_visible('#javaSave')


def main():
    if not __debug__:
        raise RuntimeError('Run with Python assertions enabled')
    jar = Path(__file__).resolve().parent / 'target/Regelsuche-Formellabor.jar'
    server = subprocess.Popen(['java', '-Xmx256m', '-jar', str(jar)], stdout=subprocess.PIPE, text=True)
    try:
        url = server.stdout.readline().strip().split()[-1]
        assert url.startswith('http://127.0.0.1:')
        with sync_playwright() as pw:
            browser = pw.chromium.launch(executable_path=os.getenv('CHROMIUM'), headless=True)
            page = browser.new_page(accept_downloads=True)
            page.set_default_timeout(15000)
            errors = []
            page.on('pageerror', lambda error: errors.append(str(error)))
            page.on('request', lambda r: errors.append(r.url) if r.url.startswith('http')
                    and r.url not in (url, url + 'search') else None)
            page.goto(url)
            check(page)
            assert not errors, errors
            browser.close()
    finally:
        server.terminate()
        server.wait(timeout=10)
    print('JVM training partition, model inspection and report lifecycle passed')


if __name__ == '__main__':
    main()
