"""Optional comparison of the generated HTML's real worker and the JVM reference from the same build."""

import json
import math
import os
from pathlib import Path

from playwright.sync_api import sync_playwright


TARGET = Path(__file__).resolve().parent / "target"
SAMPLES = {"poly": "Parabel", "line": "Gerade", "cube": "Kubische Kurve",
           "log": "Logarithmus", "root": "Wurzel", "wave": "Sinus"}


def wait_for_fit(page):
    page.wait_for_function("() => !document.getElementById('run').disabled")
    assert page.locator("#result").is_visible(), page.inner_text("#state")


def compare(page, reference):
    # The worker is observed at its message boundary. No second JS fitter runs in the test.
    raw = page.evaluate("window.latestFit")
    models = predictions = 0
    worst = 0.0
    actual_mask, *actual_rows = raw.splitlines()
    expected_mask, *expected_rows = reference.splitlines()
    assert actual_mask == expected_mask == "00001" * 4 + "0"
    for actual, expected in zip(actual_rows, expected_rows, strict=True):
        got, want = actual.split("\t"), expected.split("\t")
        assert got[0] == want[0]
        assert len(got) == len(want) == 25
        for a, b in zip(got[2:], want[2:]):
            delta = abs(float(a) - float(b))
            assert math.isfinite(delta) and delta < 1e-10, (a, b)
            worst = max(worst, delta)
        predictions += len(got) - 4
        models += 1
    assert page.locator("#ranking tr").count() == models
    return models, predictions, worst


def check_inputs(page):
    for data in ["1 1\n2 2", "x;y\n1;2\n1;3", "3;NaN", "<script>", "1;10001",
                 "\n".join(f"{i};{i}" for i in range(129))]:
        page.fill("#xy", data)
        page.click("#run")
        assert page.locator("#state.error").is_visible()
        assert not page.locator("#result").is_visible()

    for delim in [";", ",", "\t", " "]:
        rows = [str(i) + delim + str(0.5 * i - 2).replace(".", "," if delim == ";" else ".")
                for i in range(10)]
        page.fill("#xy", "\n".join(["x" + delim + "y", *rows]))
        page.click("#run")
        wait_for_fit(page)
        assert page.inner_text("#name") == "Gerade"
        assert page.locator("#graph rect").count() == 2

    page.fill("#xy", "\n".join(f"{i};{2*i+4}" for i in range(128)))
    page.click("#run")
    wait_for_fit(page)
    assert page.inner_text("#name") == "Gerade"
    assert page.locator("#graph circle").count() == 103


def main():
    if not __debug__:
        raise RuntimeError("Run with Python assertions enabled")
    reference = json.loads((TARGET / "jvm-reference.json").read_text(encoding="utf-8"))
    with sync_playwright() as pw:
        browser = pw.chromium.launch(executable_path=os.getenv("CHROMIUM"), headless=True)
        page = browser.new_page(viewport={"width": 1270, "height": 1000}, offline=True)
        errors = []
        page.on("pageerror", lambda e: errors.append(str(e)))
        page.on("request", lambda r: errors.append(r.url) if r.url.startswith("http") else None)
        page.add_init_script("""window.Worker = class extends Worker {
            constructor(...args) {
                super(...args);
                this.addEventListener('message', e => window.latestFit = e.data);
            }
        };""")
        page.goto((TARGET / "Regelsuche-Formellabor.html").as_uri())
        models = predictions = 0
        worst = 0.0
        for sample, label in SAMPLES.items():
            if sample != "poly":
                page.select_option("#example", sample)
            wait_for_fit(page)
            assert page.inner_text("#name") == label
            assert page.text_content("#full")
            assert page.locator("#graph circle").count() == 17
            assert page.locator("#graph rect").count() == 4
            count, rows, error = compare(page, reference[sample])
            models += count
            predictions += rows
            worst = max(worst, error)
        assert (models, predictions) == (28, 588)
        page.set_viewport_size({"width": 375, "height": 800})
        page.wait_for_function("document.documentElement.scrollWidth === 375")
        assert page.locator("#example").bounding_box()["height"] >= 40
        check_inputs(page)
        assert not errors, errors
        print(f"Chromium {browser.version}, {models} fits, {predictions} predictions, "
              f"max |delta| including RMSE {worst:.8g}, offline checks passed")
        browser.close()


if __name__ == "__main__":
    main()
