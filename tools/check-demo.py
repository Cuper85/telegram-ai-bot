"""Optional UI regression test. Requires Python 3.10+, Playwright, Chromium and Node.js."""
from pathlib import Path
from datetime import date, timedelta
from tempfile import TemporaryDirectory
from subprocess import run
from shutil import which

from playwright.sync_api import sync_playwright, expect


def check(page):
    def action(name, target="", within=""):
        value = f'[data-id="{target}"]' if target else ""
        page.locator(f'{within} [data-act="{name}"]{value}:visible'.strip()).first.click()

    def nav(name):
        if page.locator("header .burger").is_visible():
            action("menu", within="header")
        action("nav", name, "nav")

    def submit():
        page.locator("button[type=submit]:visible").click()
        expect(page.locator("dialog")).not_to_be_visible()

    def reserve():
        action("new")
        page.select_option("[name=clientId]", "2")
        page.select_option("[name=service]", "Новая услуга")
        page.fill("[name=date]", (date.today() + timedelta(days=45)).isoformat())
        page.fill("[name=time]", "12:00")

    expect(page.locator(".event")).to_have_count(19)
    action("mode", "week")
    expect(page.locator(".dateCell")).to_have_count(7)
    action("mode", "month")
    action("day", within=".today")
    nav("inbox")
    action("visit", within="main")
    action("confirm")
    expect(page.locator("main .listRow")).to_have_count(2)

    nav("team")
    action("staff", within="header")
    page.fill('[name="name"]', "Тестовый мастер")
    submit()
    nav("service")
    action("service", within="header")
    page.fill('[name="name"]', "Новая услуга")
    page.check('[value="Тестовый мастер"]')
    submit()
    nav("calendar")
    reserve()
    submit()
    expect(page.locator(".event")).to_have_count(1)
    reserve()
    page.locator("button[type=submit]:visible").click()
    expect(page.locator("dialog .error")).to_contain_text("занят")
    action("close")
    action("visit", within="main")
    action("move")
    page.fill("[name=time]", "13:00")
    submit()
    expect(page.locator(".event")).to_contain_text("13:00")
    action("visit", within="main")
    action("cancel")
    action("decide")
    expect(page.locator(".event")).to_have_count(0)
    nav("ai")
    page.fill("[name=greeting]", "Добрый день!")
    expect(page.locator("#bubble")).to_have_text("Добрый день!")
    page.locator("[name=assistant]").uncheck()
    submit()
    expect(page.locator("[name=assistant]")).not_to_be_checked()
    action("reset")
    action("reminder")
    action("lead", 120)
    submit()
    action("reminder")
    expect(page.locator("dialog [name=minutes]")).to_have_value("120")
    action("close")
    action("visit", 102)
    action("cancel")
    action("decide")
    nav("queue")
    action("waitDetail", 1)
    expect(page.locator("dialog")).to_contain_text("14:30")
    action("take")
    expect(page.locator("[data-act=waitDetail]")).to_have_count(2)
    nav("calendar")
    expect(page.locator(".event")).to_have_count(19)
    action("reset")
    # A paid booking only counts after attendance is explicitly marked.
    nav("clients")
    action("client", 1)
    expect(page.locator(".crmAccount h1")).to_have_text("200")
    action("visit", 100, "dialog")
    action("attendance")
    action("finish")
    action("client", 1)
    expect(page.locator(".crmAccount h1")).to_have_text("350")
    action("profile", 1, "dialog")
    page.fill('[name="birthday"]', "31.02")
    page.locator("dialog button[type=submit]").click()
    expect(page.locator("dialog .error")).to_contain_text("рождения")
    action("close")
    action("segment", "lost", ".crmFilters")
    expect(page.locator(".personRow[data-id]")).to_have_count(12)
    action("crmSettings", within=".crmNav")
    page.fill('[name="inactive"]', "120")
    submit()
    expect(page.locator(".personRow[data-id]")).to_have_count(0)
    action("crmTab", "auto")
    action("simulate")
    expect(page.locator("main")).to_contain_text("День рождения")
    page.locator('[data-act="messagePreview"]').filter(has_text="Запрос отзыва").first.click()
    page.locator('[name="score"][value="5"]').check()
    page.fill('[name="comment"]', "Пример <b>отзыва</b>")
    submit()
    action("crmTab", "reviews")
    expect(page.locator("main")).to_contain_text("Пример <b>отзыва</b>")
    action("reset")
    for width in (320, 390, 768, 1140, 1440):
        page.set_viewport_size({"width": width, "height": 844})
        for view in ("ai", "clients", "inbox", "queue", "team", "service", "chart", "calendar"):
            nav(view)
            assert page.evaluate("document.body.scrollWidth <= innerWidth"), (view, width)
            if view == "clients":
                for tab in ("reviews", "auto", "base"):
                    action("crmTab", tab, ".crmNav")
                    assert page.evaluate("document.body.scrollWidth <= innerWidth"), (tab, width)


if __name__ == "__main__":
    with TemporaryDirectory() as folder, sync_playwright() as pw:
        html = Path(folder) / "sample.html"
        run(["node", str(Path(__file__).with_name("build-demo.mjs")), str(html)], check=True)
        browser = pw.chromium.launch(executable_path=which("chromium"))
        page = browser.new_page(reduced_motion="reduce")
        errors = []
        page.on("pageerror", lambda error: errors.append(str(error)))
        page.on("request", lambda request: errors.append(request.url) if request.url.startswith("http") else None)
        page.set_content(html.read_text(encoding="utf-8"))
        check(page)
        assert not errors, errors
        print("Luna AI standalone demo OK")
        browser.close()
