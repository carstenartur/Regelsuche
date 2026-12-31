"""Acceptance checks for symbolic models in the single, offline HTML file."""
import json
import math
import os

from browser_test import TARGET, download, sync_playwright, wait_for_fit


def verify(page):
    errors = []
    page.on("pageerror", lambda e: errors.append(str(e)))
    page.on("request", lambda r: errors.append(r.url) if r.url.startswith("http") else None)
    page.goto((TARGET / "Regelsuche-Formellabor.html").as_uri())
    wait_for_fit(page)
    table = [f"{i};{20 + 60 * math.exp(-i / 30)}" for i in range(61)]
    page.fill("#xy", "\n".join(table))
    page.check("#blind")
    page.click("#run")
    wait_for_fit(page)
    assert page.inner_text("#name") == "Kubische Kurve"
    page.click("#reveal")
    assert "0,662" in page.inner_text("#testscore")
    page.select_option("#engine", "discovery")
    page.click("#run")
    wait_for_fit(page)
    assert "exp" in page.text_content("#full")
    assert page.locator("#ranking tr").count() > 2
    assert not page.locator("#testscore").is_visible()
    assert len(download(page, "#download").splitlines()) == 50
    page.click("#expressionPanel summary")
    assert "\\exp" in download(page, "#fileCode")
    page.select_option("#syntax", "json")
    assert json.loads(download(page, "#fileCode"))["schema"] == "regelsuche.formula/1"
    before = json.loads(download(page, "#allModels"))
    assert any(item["pareto"] for item in before["items"])
    page.click("#reveal")
    assert page.evaluate("() => Math.max(...current[0].map((r,i)=>Math.abs(r[1]-current[1].pred[i])))") < 1e-8
    page.click("#forecast summary")
    page.fill("#qx", "120")
    page.click("#compute")
    assert "21,099" in page.inner_text("#prediction")
    page.select_option("#compareWith", "1")
    assert page.locator("#graph path").count() == 1
    page.locator("#ranking button").nth(1).click()
    assert "Erkundung" in page.inner_text("#testscore")
    page.fill("#xy", "\n".join(table[:49] + [f"{i};999" for i in range(49, 61)]))
    page.click("#run")
    wait_for_fit(page)
    after = json.loads(download(page, "#allModels"))
    assert before["items"][0] == after["items"][0]
    assert not page.locator("#testscore").is_visible()
    page.uncheck("#blind")
    page.select_option("#engine", "fit")
    page.fill("#xy", "\n".join(f"{i // 3};{i // 3 + i % 3 / 100}" for i in range(45)))
    page.click("#run")
    wait_for_fit(page)
    assert page.input_value("#engine") == "discovery"
    assert page.evaluate("() => [...session.mask].every((v,i)=>session.mask[i-i%3]===v)")
    page.click("#diagnosticPanel > summary")
    page.fill("#tolerance", "0.5")
    assert "Wiederholungen" in page.inner_text("#diagnostics")
    for width in (320, 810, 1280):
        page.set_viewport_size({"width":width,"height":920})
        page.wait_for_function("() => document.documentElement.scrollWidth <= window.innerWidth + 1")
    assert not errors, errors
    print("Cooling, control data, exports, prediction, selection, grouping and diagnostics passed")


if __name__ == "__main__":
    if not __debug__:
        raise RuntimeError("Run with assertions enabled")
    with sync_playwright() as pw:
        browser = pw.chromium.launch(executable_path=os.getenv("CHROMIUM"), headless=True, args=["--disable-gpu"])
        verify(browser.new_page(offline=True, accept_downloads=True))
        browser.close()
