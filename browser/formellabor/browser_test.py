"""Optional comparison of the generated HTML's real worker and the JVM reference from the same build."""

import csv
import io
import json
import math
import os
from pathlib import Path

from playwright.sync_api import expect, sync_playwright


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


def load_table(page, size):
    name = f"werte-{size}.csv"
    text = "\n".join(f"{i};{2*i+3}" for i in range(size))
    page.locator("#file").set_input_files({"name": name, "mimeType": "text/csv", "buffer": text.encode()})
    expect(page.locator("#source")).to_have_text(name)


def check_inputs(page):
    load_table(page, 1025)
    expect(page.locator("#state.error")).to_be_visible()
    expect(page.locator("#result")).to_be_hidden()
    for data in ["1 1\n2 2", "x;y\n1;2\n1;3", "3;NaN", "<script>", "1;1e309"]:
        page.fill("#xy", data)
        page.click("#run")
        assert page.locator("#state.error").is_visible()
        assert not page.locator("#result").is_visible()

    # Spaces after a CSV delimiter must not merge two columns into one decimal.
    page.fill("#xy", "a,b,c,d\n1,2, 3,4\n5,6,7,8")
    expect(page.locator("#size")).to_contain_text("2 × 4")
    expect(page.locator("#ycol")).to_have_value("3")
    page.fill("#xy", "x y\n1,2 3,4\n5,6 7,8")
    expect(page.locator("#size")).to_contain_text("2 × 2")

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


def download(page, selector):
    with page.expect_download() as downloaded:
        page.click(selector)
    return downloaded.value.path().read_text(encoding="utf-8-sig")


def check_operator_limits(page):
    # The optional ERBench preference must leave the square root usable.
    page.click("#none")
    page.check("#curve4")
    page.click("#language summary")
    page.click("#erbench")
    expect(page.locator("#operator_SQRT")).to_have_value("allow")
    page.select_option("#example", "root")
    wait_for_fit(page)
    assert page.inner_text("#name") == "Wurzel"
    # Only the explicit second action excludes this model for the same data.
    page.click("#only")
    expect(page.locator("#operator_SQRT")).to_have_value("off")
    page.click("#run")
    expect(page.locator("#state.error")).to_contain_text("Operatoren")
    expect(page.locator("#result")).to_be_hidden()
    page.click("#unlimited")
    page.click("#language summary")
    page.click("#run")
    wait_for_fit(page)
    assert page.inner_text("#name") == "Wurzel"
    print("ERBench preference, strict exclusion and recovery on identical data passed")


def check_measurements(page):
    page.click("#none")
    page.click("#run")
    assert "mindestens eine" in page.inner_text("#state")
    for idx, fn, label in [(6, math.cos, "Kosinus"), (7, math.exp, "Exponentialfunktion"), (8, math.tan, "Tangens")]:
        page.click("#none")
        page.check(f"#curve{idx}")
        series = "\n".join(f"{i/20};{3+2*fn(i/20)}" for i in range(1, 21))
        page.fill("#xy", '"Zeit; in s";"Ergebnis"\n' + series)
        page.click("#run")
        wait_for_fit(page)
        assert page.inner_text("#name") == label
        assert page.locator("#ranking tr").count() == 1
        assert float(page.inner_text("#rmse").replace(",", ".")) < 1e-8
    page.click("#all")
    page.select_option("#example", "power")
    wait_for_fit(page)
    assert page.inner_text("#name") == "Produkt"
    page.click("#forecast summary")
    page.fill("#qx", "7,5")
    page.fill("#qz", "3")
    page.click("#compute")
    expect(page.locator("#prediction")).to_contain_text("22,5")
    page.click("#language summary")
    page.select_option("#operator_MULTIPLY", "off")
    page.click("#run")
    wait_for_fit(page)
    assert "Produkt" not in page.inner_text("#ranking")
    assert "*" not in page.inner_text("#full")
    page.click("#unlimited")
    page.click("#language summary")
    page.select_option("#example", "sensor")
    wait_for_fit(page)
    assert page.inner_text("#name") == "Gerade"
    records = ["Versuch;Zeit;Strecke"] + [
        f"{i*i};{i},25;{2*i+3},50" for i in range(15)]
    page.locator("#file").set_input_files({
        "name": "messung.csv", "mimeType": "text/csv", "buffer": ("\ufeff" + "\r\n".join(records)).encode()})
    page.select_option("#xcol", "1")
    page.select_option("#ycol", "2")
    page.check("#blind")
    page.click("#run")
    wait_for_fit(page)
    assert page.inner_text("#name") == "Gerade"
    assert not page.locator("#testscore").is_visible()
    assert len(download(page,"#download").splitlines()) == 13
    page.click("#reveal")
    assert "3 Zeilen" in page.inner_text("#testscore")
    original = [page.inner_text(s) for s in ("#full", "#ranking")]
    records[-1] = "196;14,25;41,50"
    page.fill("#xy", "\n".join(records))
    page.click("#run")
    wait_for_fit(page)
    assert original == [page.inner_text(s) for s in ("#full", "#ranking")]
    page.click("#reveal")
    page.click("#toggle")
    assert "Residuen" in page.inner_text("#axes")
    rows = list(csv.DictReader(io.StringIO(download(page, "#download")), delimiter=";"))
    assert len(rows) == 15 and rows[-1]["Verwendung"] == "Abschlusstest"
    assert math.isclose(float(rows[-1]["Residuum"].replace(",", ".")), 10)
    assert math.isclose(float(rows[-1]["Vorhersage"].replace(",", ".")), 31.5)
    page.click("#apitab")
    assert len(json.loads(download(page, "#saveapi"))["data"].splitlines()) == 12
    assert len(download(page, "#savecsv").splitlines()) == 12
    page.click("#localtab")
    page.uncheck("#blind")
    load_table(page, 1024)
    page.click("#run")
    wait_for_fit(page)
    assert page.inner_text("#name") == "Gerade"
    assert len(download(page, "#download").splitlines()) == 1025
    for width in (320, 375, 810, 1280):
        page.set_viewport_size({"width": width, "height": 900})
        page.wait_for_function("document.documentElement.scrollWidth <= window.innerWidth + 1")


def check_export(page):
    catalog = json.loads((TARGET / "catalog.json").read_text(encoding="utf-8"))
    page.fill("#xy", "temp,x,y\n" + "\n".join(f"{i%3},{i},{3+2*i+4*(i%3)}" for i in range(40)))
    page.select_option("#xcol", "1")
    page.click("#apitab")
    page.check("#extras input")
    assert page.locator(".method").count() == len(catalog["capabilities"])
    page.fill("#filter", "JOINT_SCALE")
    page.select_option("#op_JOINT_SCALE", "DISABLED")
    result = json.loads(download(page, "#saveapi"))
    assert set(result) == {"profile","overrides","cpuMillis","positiveRealReciprocals","data"}
    assert result["overrides"] == {"JOINT_SCALE":"DISABLED"}
    assert result["data"].splitlines()[4] == "4,1,15"
    page.click("#language summary")
    page.select_option("#operator_SIN", "off")
    page.click("#erbench")
    for k in catalog["constants"]:
        page.uncheck("#constant_" + k)
    result = json.loads(download(page, "#saveapi"))
    assert result["allowedOperators"] == [k for k in catalog["operators"] if k != "SIN"]
    assert set(result["preferredOperators"]) == set(catalog["erbenchPreset"]) - {"SIN"}
    assert result["allowedConstants"] == []
    page.click("#only")
    strict = json.loads(download(page, "#saveapi"))
    assert strict["allowedOperators"] == strict["preferredOperators"]
    page.select_option("#profile","SIGNAL_ANALYSIS")
    assert "0 geändert" in page.inner_text("#counts")
    switched = json.loads(download(page, "#saveapi"))
    for key in ("allowedOperators", "preferredOperators", "allowedConstants"):
        assert switched[key] == strict[key]
    for width in (320, 375, 810, 1280):
        page.set_viewport_size({"width": width, "height": 900})
        page.wait_for_function("document.documentElement.scrollWidth <= window.innerWidth + 1")


def check_reserved_export(page):
    # Non-default x, z, y order, 16 inputs, one unused text column, 23 data rows.
    header = ["Notiz", "Ziel", *(f"Messung{i}" for i in range(16))]
    measurements = []
    for i in range(23):
        offset = 100 * i if i < 19 else 98765000 + 100 * i
        measurements.append(["Text", *(str(offset + j) for j in range(1, 18))])
    data = "\n".join(";".join(row) for row in [header, *measurements])
    page.locator("#file").set_input_files({
        "name": "multivariat.csv", "mimeType": "text/csv", "buffer": data.encode()})
    expect(page.locator("#source")).to_have_text("multivariat.csv")
    page.select_option("#ycol", "1")
    page.select_option("#xcol", "2")
    page.select_option("#zcol", "17")
    for idx in range(3, 17):
        page.check(f'#extras input[value="{idx}"]')
    expected = [",".join(row[j] for j in [2, 17, *range(3,17), 1]) for row in measurements]
    page.check("#blind")
    expect(page.locator("#exportRows")).to_contain_text("19 von 23")
    expect(page.locator("#exportRows")).to_contain_text("4 Zeilen")
    raw = download(page, "#saveapi")
    csv_text = download(page, "#savecsv")
    assert json.loads(raw)["data"].splitlines() == expected[:19]
    assert csv_text.splitlines() == expected[:19]
    for withheld in measurements[19:]:
        assert all(cell not in raw and cell not in csv_text for cell in withheld[1:])
    expect(page.locator("#apistate")).to_contain_text("19 Messungen")
    page.uncheck("#blind")
    expect(page.locator("#exportRows")).to_contain_text("23 von 23")
    assert json.loads(download(page, "#saveapi"))["data"].splitlines() == expected
    assert download(page, "#savecsv").splitlines() == expected
    # The Workbench must have at least eight non-reserved observations.
    load_table(page, 8)
    page.check("#blind")
    page.click("#saveapi")
    expect(page.locator("#apistate.error")).to_contain_text("8")
    print("16 inputs, custom columns, 19/23 rows in both training exports, zero reserved values, full export on opt-out")


def main():
    if not __debug__:
        raise RuntimeError("Run with Python assertions enabled")
    reference = json.loads((TARGET / "jvm-reference.json").read_text(encoding="utf-8"))
    with sync_playwright() as pw:
        browser = pw.chromium.launch(executable_path=os.getenv("CHROMIUM"), headless=True, args=["--disable-gpu"])
        page = browser.new_page(viewport={"width": 1270, "height": 1000}, offline=True, accept_downloads=True)
        page.set_default_timeout(12000)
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
        wait_for_fit(page)
        page.click("#families summary")
        for i in (6, 7, 8):
            page.uncheck("#curve" + str(i))
        page.click("#run")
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
        print("Legacy Java and browser predictions match")
        check_inputs(page)
        page.click("#all")
        print("Input boundaries and separators passed")
        check_operator_limits(page)
        check_measurements(page)
        print("New models, reserved rows and CSV passed")
        check_export(page)
        check_reserved_export(page)
        assert not errors, errors
        print(f"Chromium {browser.version}, {models} fits, {predictions} predictions, "
              f"max |delta| including RMSE {worst:.8g}, offline checks passed")
        browser.close()


if __name__ == "__main__":
    main()
