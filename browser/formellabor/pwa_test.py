"""Offline and update checks against the built page, using only a loopback origin."""

import os
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from threading import Thread

from playwright.sync_api import expect, sync_playwright


ROOT = Path(__file__).resolve().parent
DEMO = ROOT.parent.parent / "docs" / "demos"
PREFIX = "/Regelsuche/demos/"
PAGE = PREFIX + "Regelsuche-Formellabor.html"
ASSETS = {
    "formellabor-app.webmanifest": "application/manifest+json",
    "formellabor-icon.svg": "image/svg+xml",
    "formellabor-icon-180.png": "image/png",
    "formellabor-icon-192.png": "image/png",
    "formellabor-icon-512.png": "image/png",
}


def fixture(html):
    # No filesystem mapping for incoming URLs. Even deliberately odd paths
    # used by this test are explicit entries in the in-memory fixture.
    files = {
        PAGE: ("text/html", html),
        PAGE + "?private": ("text/plain", b"private"),
        PAGE + "-other": ("text/plain", b"similar prefix"),
        PREFIX + "other.html": ("text/plain", b"another demo"),
        "/api/data": ("text/plain", b"private"),
        "/session/": ("text/html", html.replace(b'data-engine="offline"', b'data-engine="jvm"')),
    }
    for name, mime in {**ASSETS, "formellabor-sw.js": "text/javascript"}.items():
        files[PREFIX + name] = (mime, (DEMO / name).read_bytes())
    return files


def handler(files):
    class PublicDemo(BaseHTTPRequestHandler):
        def log_message(self, *args):
            pass

        def do_GET(self):
            if self.path not in files:
                self.send_error(404)
                return
            mime, data = files[self.path]
            self.send_response(200)
            self.send_header("Content-Type", mime)
            self.send_header("Content-Length", str(len(data)))
            self.end_headers()
            self.wfile.write(data)

    return PublicDemo


def check_cache(page, origin):
    urls = page.evaluate("""async () => {
        const keys = await caches.keys();
        const contents = await Promise.all(keys.map(async key => (await caches.open(key)).keys()));
        return contents.flat().map(request => request.url);
    }""")
    expected = [origin + PAGE, *(origin + PREFIX + name for name in ASSETS)]
    assert sorted(urls) == sorted(expected), urls


def check(browser, server, files, html):
    origin = "http://127.0.0.1:" + str(server.server_port)
    context = browser.new_context()
    page = context.new_page()
    page.set_default_timeout(12000)
    errors = []
    page.on("pageerror", lambda error: errors.append(str(error)))
    page.on("request", lambda r: errors.append(r.url) if r.url.startswith("http") and
            not r.url.startswith(origin + "/") else None)
    page.goto(origin + PAGE)
    expect(page.locator("#lab-offline")).to_contain_text("Offline bereit", timeout=12000)
    scope = page.evaluate("navigator.serviceWorker.ready.then(r => r.scope)")
    assert scope == origin + PAGE, scope
    check_cache(page, origin)

    # A new document must be served even with an unchanged worker script.
    marker = b'<meta name="lab-test-revision" content="2">'
    files[PAGE] = ("text/html", html.replace(b"<title>", marker + b"<title>", 1))
    assert page.reload().from_service_worker
    expect(page.locator('meta[name="lab-test-revision"]')).to_have_count(1)
    cdp = context.new_cdp_session(page)
    cdp.send("Page.enable")
    manifest = cdp.send("Page.getAppManifest")
    assert not manifest["errors"], manifest["errors"]
    assert manifest["url"] == origin + PREFIX + "formellabor-app.webmanifest"
    issues = cdp.send("Page.getInstallabilityErrors")["installabilityErrors"]
    assert not issues, issues

    for path in [PREFIX + "other.html", "/session/", "/api/data", PAGE + "?private", PAGE + "-other"]:
        response = page.goto(origin + path)
        assert not response.from_service_worker, path
        if not path.startswith(PAGE):
            assert not page.evaluate("!!navigator.serviceWorker.controller"), path
        if path == "/session/":
            expect(page.locator("link[rel=manifest]")).to_have_count(0)
    page.goto(origin + PAGE)
    expect(page.locator("#result")).to_be_visible()
    page.fill("#xy", "x;y\n1;987654321")
    check_cache(page, origin)

    # Wrong content at the public URL must not replace the good offline copy.
    files[PAGE] = ("text/html", b'<html data-engine="jvm">private</html>')
    assert page.reload().from_service_worker
    expect(page.locator('meta[name="lab-test-revision"]')).to_have_count(1)
    context.set_offline(True)
    server.shutdown()
    assert page.reload().from_service_worker
    expect(page.locator('meta[name="lab-test-revision"]')).to_have_count(1)
    assert "987654321" not in page.input_value("#xy")
    expect(page.locator("#result")).to_be_visible()
    page.select_option("#example", "line")
    expect(page.locator("#name")).to_have_text("Gerade")
    check_cache(page, origin)
    assert not errors, errors
    context.close()


def main():
    if not __debug__:
        raise RuntimeError("Run with Python assertions enabled")
    html = (ROOT / "target" / "Regelsuche-Formellabor.html").read_bytes()
    assert b"formellabor-sw.js" in html, "Rebuild the Formellabor with PWA support first"
    files = fixture(html)
    with ThreadingHTTPServer(("127.0.0.1", 0), handler(files)) as server:
        thread = Thread(target=server.serve_forever, daemon=True)
        thread.start()
        try:
            with sync_playwright() as playwright:
                browser = playwright.chromium.launch(executable_path=os.getenv("CHROMIUM"), headless=True)
                check(browser, server, files, html)
                browser.close()
        finally:
            server.shutdown()
            thread.join()
    print("PWA installability, exact asset list, update, isolation and offline fit passed")


if __name__ == "__main__":
    main()
