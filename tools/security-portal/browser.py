"""Offline behavior checks for a locally generated page. Screenshots are public only."""
import argparse
from pathlib import Path
import sys
from urllib.parse import quote

from playwright.sync_api import expect, sync_playwright


def verify(condition):
    if not condition:
        raise ValueError("Unexpected portal behavior")


def exercise(browser, url, width, audience, screenshots):
    page = browser.new_page(offline=True, viewport={"width": width, "height": 940})
    page.set_default_timeout(5000)
    failures = []
    page.on("pageerror", lambda _: failures.append("script"))
    page.on("console", lambda m: failures.append("console") if m.type == "error" else None)
    page.on("request", lambda r: failures.append("request") if r.url != url else None)
    page.goto(url)
    get = page.locator
    expect(get("#catalog")).to_be_visible()
    verify(page.evaluate("snapshot.audience") == audience)

    def capture(name):
        verify(page.evaluate("document.documentElement.scrollWidth <= innerWidth"))
        if screenshots:
            page.screenshot(path=screenshots / f"{width}-{name}.png")

    def navigate(key):
        page.goto(url + "#" + quote(key))
        expect(get("#permalink")).to_have_text(key)

    def relation(key):
        get(f'#trace a[href="#{quote(key)}"]').first.click()
        expect(get("#permalink")).to_have_text(key)
        expect(get("#heading")).to_be_focused()

    capture("index")
    page.keyboard.press("Tab")
    expect(get(".brand")).to_be_focused()
    page.keyboard.press("Tab")
    page.keyboard.press("Tab")
    expect(get("#skip")).to_be_focused()
    page.keyboard.press("Tab")
    expect(get("#search")).to_be_focused()
    verify(page.evaluate("getComputedStyle(document.activeElement).outlineStyle !== 'none'"))
    get("#search").fill("ничего-не-найдено-99")
    expect(get("#results a")).to_have_count(0)
    get("#reset").click()
    expect(get("#search")).to_be_focused()
    get("#more").click()
    expect(get("#results a").nth(100)).to_be_focused()
    get("#search").fill("просмотр статуса и проверка")
    expect(get('#results a[href="#OPS-10"]')).to_be_visible()
    get("#search").fill("scheduled head remained readable")
    expect(get('#results a[href="#OPS-10"]')).to_be_visible()
    for query, key in (("заявлено 1023", "SD-SMB-01.A-01"), ("подменить цель", "CHECK-K01-1")):
        get("#search").fill(query)
        get(f'#results a[href="#{key}"]').click()
        expect(get("#permalink")).to_have_text(key)
        get("#translation").click()
        expect(get("#document")).to_be_visible()
        for word in query.split():
            expect(get("#raw")).to_contain_text(word, ignore_case=True)
        get("#back").click()
        expect(get("#document")).to_be_hidden()
        get("#back").click()
        expect(get("#catalog")).to_be_visible()
        expect(get("#search")).to_have_value(query)
    get("#reset").click()
    if get("#extra").is_hidden():
        get("#toggle").click()
    for selector in ("library", "area", "priority", "operation", "status", "applicability",
                     "kind", "confirmation"):
        field = get("#" + selector)
        field.select_option(index=1)
        verify(get("#results a").count() > 0)
        field.select_option(index=0)
    get('#shortcuts button[value="Module"]').click()
    expect(get("#kind")).to_have_value("Module")
    get("#reset").click()
    get("#status").select_option("Agreed")
    get("#search").fill("SD-SMB-02.1")
    get("#results a").first.click()
    expect(get("#permalink")).to_have_text("SD-SMB-02.1")
    expect(get("#summary")).to_contain_text("Agreed")
    expect(get("#facts")).to_contain_text("Draft")
    get("#open").click()
    expect(get("#proof")).to_contain_text("Нет подтверждения")
    get("#back").click()
    get("#back").click()
    expect(get("#status")).to_have_value("Agreed")
    get("#reset").click()
    get("#module").select_option("adapters/adapter-transport-smb")
    get("#kind").select_option("Requirement")
    get("#search").fill("SD-SMB-01.1")
    if width < 600:
        get("#toggle").click()
    page.evaluate("window.scrollTo(0,0)")
    capture("filtered")
    selected = get('#results a[href="#SD-SMB-01.1"]')
    selected.focus()
    page.keyboard.press("Enter")
    expect(get("#permalink")).to_have_text("SD-SMB-01.1")
    capture("requirement")
    get("#source").press("Enter")
    expect(get("#raw")).to_contain_text("SD-SMB-01.1")
    expect(get("#raw mark")).to_have_text("SD-SMB-01.1")
    get("#translation").click()
    expect(get("#raw")).to_contain_text("Область и границы")
    expect(get("#raw mark")).to_have_text("SD-SMB-01.1")
    get("#back").click()
    expect(get("#document")).to_be_hidden()
    get("#back").click()
    expect(selected).to_be_focused()
    expect(get("#module")).to_have_value("adapters/adapter-transport-smb")
    expect(get("#search")).to_have_value("SD-SMB-01.1")
    get("#reset").click()
    get("#search").fill("k04-2")
    get("#results a").first.click()
    expect(get("#permalink")).to_have_text("К04.2")
    verify("k04-2" not in page.url)
    page.goto(url + "#k04-2")
    expect(get("#permalink")).to_have_text("К04.2")
    navigate("ASSET-DOC-43")
    for key in ("THR-DOC-43", "RISK-DOC-43", "SD-DOC-04.3", "К03.1", "CHECK-K03-1",
                "К03.1", "SD-DOC-04.B-03", "RESULT-SD-DOC-04.scope-check"):
        relation(key)
    get("#open").click()
    expect(get("#proof")).to_contain_text("FIND-DOC-43")
    expect(get("#proof-meta")).to_contain_text("440b1d51")
    page.reload()
    expect(get("#proof")).to_be_visible()
    capture("evidence")
    relation("REVIEW-SD-DOC-04")
    get("#open").click()
    expect(get("#proof-meta")).to_contain_text("6899d35d")
    for key in ("RESULT-SD-DOC-04.scope-check", "SD-DOC-04.B-03", "К03.1", "SD-DOC-04.3",
                "RISK-DOC-43", "THR-DOC-43", "ASSET-DOC-43"):
        relation(key)
    navigate("OPS-10")
    get("#open").click()
    expect(get("#proof")).to_contain_text("2026-12-20")
    expect(get("#published-history")).to_contain_text("scheduled head")
    expect(get("#proof")).not_to_contain_text("scheduled head")
    relation("SD-CSV-04.B-03")
    relation("RESULT-SD-CSV-04.status")
    get("#open").click()
    table = get("#proof table").first
    expect(table.locator("th[scope=col]")).to_have_count(3)
    expect(table.locator("th").first).to_have_text("Stable ledger")
    if width < 600:
        scroll = get("#proof .table-wrap").first
        scroll.focus()
        expect(scroll).to_be_focused()
        verify(scroll.evaluate("s => s.scrollWidth > s.clientWidth"))
    table.scroll_into_view_if_needed()
    capture("table")
    relation("SD-CSV-04.B-01")
    navigate("SD-OPS-05.B-02")
    relation("RESULT-SD-OPS-05.outputs")
    relation("SD-OPS-05.B-03")
    page.goto(url + "#not-a-real-id")
    expect(get("#record")).to_be_hidden()
    if audience == "private":
        for key in ("source", "supplement"):
            row = page.evaluate("""key => rows.find(r => r[key]?.startsWith('registry/'))?.id""", key)
            if row:
                navigate(row)
                get("#open").click()
                if key == "supplement":
                    expect(get("#dossier-proof")).to_be_visible()
                    expect(get("#dossier-meta")).to_contain_text("registry/")
                    expect(get("#proof-meta")).to_contain_text("docs/")
                    expect(get("#proof-meta")).not_to_contain_text("registry/")
                    verify(get("#observation").inner_text().strip())
                else:
                    expect(get("#dossier-proof")).to_be_hidden()
                    expect(get("#proof-meta")).to_contain_text("registry/")
                get("#" + key).click()
                expect(get("#document")).to_be_visible()
                verify(get("#raw").inner_text().strip())
                capture("owner")
    else:
        verify(not page.evaluate("rows.some(r => r.supplement || r.source.startsWith('registry/'))"))
    verify(not failures)
    page.close()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("index", type=Path)
    parser.add_argument("--audience", choices=["public", "private"], required=True)
    parser.add_argument("--screenshots", type=Path)
    args = parser.parse_args()
    if args.screenshots:
        if args.audience != "public":
            parser.error("Screenshots require a public page")
        args.screenshots.mkdir(mode=0o700)
    try:
        with sync_playwright() as pw:
            browser = pw.chromium.launch(args=["--disable-background-networking"])
            for width in (1280, 360):
                exercise(browser, args.index.resolve().as_uri(), width, args.audience, args.screenshots)
                print(f"Chromium {browser.version} {args.audience} {width} PASS")
            browser.close()
    except Exception:
        if args.audience == "private":
            sys.exit("Owner page check failed")
        raise


if __name__ == "__main__":
    main()
