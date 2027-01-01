from pathlib import Path
from playwright.sync_api import sync_playwright
import os,json

base=Path(__file__).resolve().parents[1]
with sync_playwright() as pw:
    browser=pw.chromium.launch(executable_path=os.environ.get('CHROMIUM'))
    page=browser.new_page(viewport={'width':390,'height':845})
    errors=[]
    expected=json.loads((base/"solar/expected.json").read_text())
    samples=json.loads((base/"solar/samples.json").read_text())
    page.on('pageerror',lambda e: errors.append(str(e)))
    page.goto((base/'target/Regelsuche-Formellabor.html').as_uri()+'#solar')
    page.set_default_timeout(5000)
    print(errors,page.locator('#solar').get_attribute('open'),page.locator('#pvCase').inner_text())
    for n in range(7):
        page.select_option('#pvCase',index=n)
        if n==0:
            for j in range(10):
                page.locator('#pvSlider').fill(str(3*j))
                page.click('#pvMeasure')
        else:
            page.click('#pvReveal')
        page.wait_for_selector('#pvRows tr')
        assert page.locator('#pvRows tr').count()==10
        name,_,volts,amps=samples[n]
        for method in page.locator('#pvTrack option').evaluate_all("options=>options.map(o=>o.value)"):
            page.select_option('#pvTrack',method)
            idx=list(map(int,expected[name+' '+method].split()))
            shown=page.inner_text('#pvTrace').removesuffix(' V').split(' → ')
            assert len(shown)==10 and all(abs(float(a)-volts[b])<.005001 for a,b in zip(shown,idx))
        print(name,'passed')
        assert page.evaluate('document.documentElement.scrollWidth<=innerWidth')
    page.select_option('#locale','en')
    page.locator('#pvInput').evaluate('el=>el.parentElement.open=true')
    page.fill('#pvInput','V;A\n'+'\n'.join(f'{k};{10-k}' for k in range(10)))
    page.click('#pvLoad')
    page.click('#pvReveal')
    page.wait_for_selector('#pvRows tr')
    assert '25.00' in page.inner_text('#pvStatus')
    assert not errors,errors
    browser.close()
