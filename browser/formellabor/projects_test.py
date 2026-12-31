"""Offline project round trips and static publication. Run after building the HTML."""
import json
import os
from pathlib import Path
from xml.etree import ElementTree

from playwright.sync_api import sync_playwright


def save(page, selector):
    with page.expect_download() as downloaded:
        page.locator(selector).click()
    return downloaded.value.path().read_text(encoding="utf-8")


def load(page, project, success=True):
    page.evaluate("document.getElementById('state').textContent=''")
    page.set_input_files('#projectFile', {
        'name': 'demo.json', 'mimeType': 'application/json',
        'buffer': json.dumps(project).encode('utf-8')
    })
    page.wait_for_function("() => document.getElementById('state').textContent.length > 0")
    assert page.locator('#state').evaluate("el=>el.classList.contains('error')") != success


def check(page):
    page.wait_for_selector('#result')
    page.locator('#domain').evaluate('el=>el.checked=true')
    page.select_option('#locale', 'en')
    for code, count in [('cooling', 61), ('oscillation', 80), ('norris', 36), ('repeats', 60)]:
        page.click(f'[data-sample="{code}"]')
        page.wait_for_selector('#result')
        doc = json.loads(save(page, '#projectSave'))
        assert not page.is_checked('#domain')
        assert doc['lang'] == 'en' and len(doc['mask']) == count
        assert '2' in doc['mask'] and not doc['revealTest']
        assert page.is_visible('#sampleSource') == (code == 'norris')
        if code == 'cooling':
            assert 'exp(' in page.inner_text('#formula')
            assert page.inner_text('#rmse') == '0'
    page.select_option('#locale', 'de')
    page.select_option('#example', 'poly')
    page.wait_for_selector('#result')
    assert page.input_value('#engine') == 'fit' and not page.is_checked('#blind')
    assert page.input_value('#tolerance') == page.input_value('#uncertainty') == ''
    page.check('#blind')
    page.click('#run')
    page.wait_for_selector('#result')
    page.click('#toggle')
    page.select_option('#compareWith', index=1)
    page.locator('#tolerance').evaluate("el=>el.value='0.5'")
    original = json.loads(save(page, '#projectSave'))
    assert original['quick'] and not original['revealTest']
    assert original['settings']['residuals'] and original['settings']['tolerance'] == 0.5
    assert 'pred' not in original['entries'][0] and 'hold' not in original['entries'][0]
    report = save(page, '#report')
    assert report.count('<svg') == 2 and 'verdeck' in report
    svg = ElementTree.fromstring(save(page, '#saveSvg'))
    assert len(svg.findall('{*}circle')) == len(original['mask'].replace('2', ''))
    assert len(svg.findall('{*}rect')) == 1
    with page.expect_file_chooser() as picker:
        page.locator('#projectOpen').evaluate('button=>button.click()')
    assert picker.value.element.get_attribute('id') == 'projectFile'
    page.click('#clear')
    load(page, original)
    assert page.is_visible('#reveal') and not page.is_visible('#testscore')
    assert page.input_value('#compareWith')
    assert page.input_value('#tolerance') == '0.5'
    page.click('#reveal')
    fixed = json.loads(save(page, '#projectSave'))
    load(page, fixed)
    assert 'Erkundung' in page.inner_text('#testscore')
    assert 'explorativ' in save(page, '#report')
    page.locator('#ranking button').nth(1).click()
    revealed = json.loads(save(page, '#projectSave'))
    assert revealed['revealTest'] and revealed['frozen'] != revealed['selected']
    expr = page.text_content('#full')
    page.click('#clear')
    load(page, revealed)
    assert page.text_content('#full') == expr
    assert 'Erkundung' in page.inner_text('#testscore')
    assert 'explorativ' in save(page, '#report')
    # Keep the formula fixed and replace the observation table. The restored
    # errors must be derived from its values, not from stale project fields.
    before = page.inner_text('#rmse')
    changed = '\n'.join(f'{i};{1000000+i}' for i in range(len(revealed['mask'])))
    load(page, {**revealed, 'text': changed})
    assert page.inner_text('#rmse') != before and page.text_content('#full') == expr
    load(page, revealed)
    assert page.inner_text('#rmse') == before
    for change in [
        {'mask': '0'*len(revealed['mask'])}, {'schema': 'other'},
        {'settings': {**revealed['settings'], 'syntax': '__proto__'}},
        {'indices': [0, 0]}, {'frozen': None},
        {'entries': [{**revealed['entries'][0], 'expr': 'alert(1)'}]},
        {'entries': [{**revealed['entries'][0], 'pred': [7]}]},
    ]:
        load(page, {**revealed, **change}, success=False)
        assert page.text_content('#full') == expr

    rows = ['Zeit [s]\t<img src=invalid>\tWert [V]']
    rows.extend(f'{i}\t{i*i}\t{1+i*i+3*i}' for i in range(20))
    page.fill('#xy', '\n'.join(rows))
    page.select_option('#engine', 'discovery')
    page.select_option('#zcol', '1')
    page.check('#block')
    page.click('#run')
    page.wait_for_selector('#result')
    project = json.loads(save(page, '#projectSave'))
    assert project['indices'] == [0, 1, 2] and not project['quick']
    formerly_hidden = project['text'].splitlines()
    formerly_hidden[-1] = '19\t361\t987654321'
    load(page, project)
    concealed = save(page, '#report').split('<h1>', 1)[1]
    load(page, {**project, 'text': '\n'.join(formerly_hidden)})
    assert save(page, '#report').split('<h1>', 1)[1] == concealed
    project['lang'] = 'en'
    page.click('#clear')
    load(page, project)
    assert page.is_checked('#block') and page.input_value('#zcol') == '1'
    assert page.text_content('#full') == project['entries'][0]['expr']
    report = save(page, '#report')
    assert '<img' not in report and '&lt;img src=invalid&gt;' in report
    assert 'All candidates' in report and 'unverified' in report
    assert '<script' not in report and 'Content-Security-Policy' in report


def check_edit(page):
    page.click('[data-sample=cooling]')
    page.wait_for_selector('#result')
    page.locator('#domain').evaluate('el=>el.checked=true')
    page.fill('#xy', page.input_value('#xy') + '\n')
    assert not page.is_checked('#domain')
    assert page.input_value('#engine') == 'discovery' and page.is_checked('#blind')
    assert page.input_value('#tolerance') == '0.5'
    assert page.evaluate('symbolRows().fit.length') == 40
    page.click('#apitab')
    training = json.loads(save(page, '#saveapi'))
    assert len(training['data'].splitlines()) == 49
    assert not training['positiveRealReciprocals']


def main():
    if not __debug__:
        raise RuntimeError('Run with Python assertions enabled')
    with sync_playwright() as pw:
        browser = pw.chromium.launch(executable_path=os.getenv('CHROMIUM'), headless=True, args=['--disable-gpu'])
        page = browser.new_page(offline=True, accept_downloads=True)
        page.set_default_timeout(12000)
        errors = []
        page.on('pageerror', lambda e: errors.append(str(e)))
        page.on('request', lambda r: errors.append(r.url) if r.url.startswith('http') else None)
        page.goto((Path(__file__).parent.resolve() / 'target/Regelsuche-Formellabor.html').as_uri())
        check(page)
        page.reload()
        check_edit(page)
        assert not errors, errors
        print('Projects, test isolation, import rejection, reports and SVG passed')
        browser.close()


if __name__ == '__main__':
    main()
