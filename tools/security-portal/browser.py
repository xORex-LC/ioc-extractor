"""Offline acceptance checks for a locally generated portal. Screenshots are public only."""

import argparse
from copy import deepcopy
import json
from pathlib import Path
import re
import sys
from urllib.parse import quote

from playwright.sync_api import expect, sync_playwright


def verify(condition):
    if not condition:
        raise ValueError("Unexpected portal behavior")


class Visit:
    """One local file in a clean browser context with all networking disabled."""

    def __init__(self, browser, file, width, audience, screenshots):
        self.url = file.resolve().as_uri()
        self.file = file
        self.width = width
        self.narrow = width < 600
        self.private = audience == "private"
        self.screenshots = screenshots
        self.context = browser.new_context(offline=True, viewport=dict(width=width, height=920),
                                           device_scale_factor=1, color_scheme="light")
        self.page = page = self.context.new_page()
        page.set_default_timeout(5000)
        self.failures = []
        page.on("pageerror", lambda _: self.failures.append("script"))
        page.on("console", lambda m: self.failures.append("console") if m.type == "error" else None)
        page.on("request", lambda r: self.failures.append("request") if r.url != self.url else None)
        page.on("download", lambda _: self.failures.append("download"))
        self.get = page.locator
        self.evaluate = page.evaluate
        page.goto(self.url)
        verify(page.evaluate("snapshot.audience") == audience)
        expect(self.get("h1").first).to_have_text("Обзор безопасности")

    def capture(self, name):
        verify(self.evaluate("document.documentElement.scrollWidth <= innerWidth"))
        if self.screenshots:
            self.page.screenshot(path=self.screenshots / f"{self.width}-{name}.png")

    def visit(self, address):
        self.page.goto(self.url + "#" + quote(address, safe="/"))
        if address:
            self.page.wait_for_function("() => frame.address === location.hash || restricted")

    def record(self, key):
        self.visit(key)
        expect(self.get("#permalink")).to_have_text(key)
        expect(self.get("#detail")).to_be_visible()
        if self.private:
            verify(quote(key) not in self.page.url)

    def at(self, key, scope="#results"):
        pos = self.evaluate("id => positions.get(lookup(id))", key)
        return self.get(f'{scope} a[data-record="{pos}"]').first

    def relation(self, key):
        link = self.at(key, "#connections")
        group = link.locator("xpath=..")
        if not group.evaluate("details => details.open"):
            group.locator("summary").click()
        link.click()
        expect(self.get("#permalink")).to_have_text(key)
        expect(self.get("#heading")).to_be_focused()

    def tab(self, kind):
        button = self.get(f'#shortcuts .tab[value="{kind}"]')
        if not button.is_visible():
            self.get("#show-tabs").click()
        button.click()
        expect(button).to_have_attribute("aria-pressed", "true")

    def choose(self, key, value=None, on=True):
        field = self.get("#" + key)
        if not field.is_visible():
            self.get("#toggle").click()
        field.locator("summary").click()
        if value is None:
            option = field.locator("input[type=checkbox]").first
        else:
            option = field.locator(f'input[value="{value}"]')
        option.set_checked(on)
        self.page.keyboard.press("Escape")

    def reset(self):
        self.get("#reset").click()
        expect(self.get("#search")).to_be_focused()

    def finish(self):
        verify(not self.failures and len(self.context.pages) == 1)
        self.context.close()


def dashboard(v):
    v.capture("home")
    page, get = v.page, v.get
    verify(v.evaluate("""() => [...document.querySelectorAll('.news')].every(link => {
      const row = rows[link.dataset.record];
      const date = link.querySelector('time').textContent;
      const names = [...link.querySelectorAll('span > span')].map(node => node.textContent);
      const primary = row.publicBasis ?? row;
      const expected = [[primary, row.title], [row.dossier, row.dossier?.title]]
        .filter(([item]) => item && (date === item.date || date === item.eventDate));
      return date === recentDate(row) && names.length === expected.length &&
        expected.every(([, name], i) => names[i].endsWith(name));
    })"""))
    page.keyboard.press("Tab")
    expect(get("#skip-main")).to_be_focused()
    page.keyboard.press("Enter")
    expect(get("#main")).to_be_focused()
    get("#snapshot").click()
    page.keyboard.press("Escape")
    expect(get("#snapshot")).to_be_focused()
    workspace = get("#workspace").bounding_box()["width"]
    if v.width >= 1440:
        verify(.8 <= workspace / v.width <= .901)
    verify(14 <= v.evaluate("parseFloat(getComputedStyle(document.body).fontSize)") <= 16)
    get("#menu").click()
    verify(get("#navigation").is_visible() == v.narrow)
    get("#menu").click()
    dated_records(v)
    closure_in_timeline(v)
    # Follow the same links used by the reader and compare complete distinct sets.
    verify(v.evaluate("""() => [...document.querySelectorAll('a[data-metric]')].every(link => {
      const expected = metrics.get(link.dataset.metric).items;
      const selection = destination(link.hash).selection;
      const items = sortedRows(candidates(selection), selection);
      return items.length === new Set(expected).size && items.every(row => expected.includes(row));
    })"""))
    from test_review_sections import DECISIONS
    from test_review_notes import OBSERVED
    for name, ids in (("design", {"REVIEW-SD-" + k for k in DECISIONS["Design Gate · FAIL"].split()}),
                      ("observed", OBSERVED),
                      ("failed", {"RESULT-SD-" + k for k in ("OPS-02.profile", "OPS-05.outputs", "OUT-03.binding",
                                                          "STATE-05.replay")})):
        tile = get(f'[data-metric="{name}"]')
        expect(tile.locator("strong")).to_have_text(str(len(ids)))
        tile.click()
        entries = get("#results .entry")
        while get("#more").is_visible():
            previous = entries.count()
            get("#more").click()
            verify(entries.count() > previous)
        expect(entries).to_have_count(len(ids))
        verify(set(entries.all_text_contents()) == ids)
        page.go_back()
        expect(tile).to_be_visible()
    get('[data-metric="critical"]').click()
    expect(get("#count")).to_contain_text("Найдено 3 из 3")
    expect(get("#results .entry")).to_have_count(3)
    v.page.go_back()
    expect(get('[data-metric="critical"]')).to_be_visible()
    get('[data-metric="total"]').click()
    expect(get("#shortcuts [aria-pressed=true]")).to_have_attribute("value", "Requirement")
    verify(v.evaluate("matches.length === group('Requirement').length && matches.every(r => !r.confirmed)"))
    expect(get("#shared-note")).to_contain_text("Реализация")
    get("#columns summary").click()
    get('#columns input[value="implementation"]').check()
    expect(get("#shared-note")).not_to_contain_text("Реализация")
    expect(get("td.col-implementation").first).to_be_visible()
    get('#columns input[value="implementation"]').uncheck()
    page.keyboard.press("Escape")
    expect(get("#shared-note")).to_contain_text("Реализация")
    v.capture("requirements")
    v.tab("")


def dated_records(v):
    """The home preview and full list must agree on order, dates and sources."""
    events = v.evaluate("""() => [...document.querySelectorAll('.news')].map(link => [
      link.dataset.record, link.querySelector("time").textContent,
      [...link.querySelectorAll("span > span")].map(node => node.textContent)
    ])""")
    v.get("a").filter(has_text="Все даты").click()
    expect(v.get("#count")).to_be_visible()
    if events:
        expect(v.get("th.col-date")).to_have_attribute("aria-sort", "descending")
    for i, (position, date, titles) in enumerate(events):
        line = v.get("#results tbody tr").nth(i)
        expect(line).to_have_attribute("data-pos", position)
        expect(line.locator(".col-date")).to_be_visible()
        expect(line.locator(".col-date")).to_contain_text(date)
        expect(line.locator(".col-title")).to_have_text(v.evaluate("pos => rows[pos].title", position))
        labels = line.locator(".col-date small")
        if v.evaluate("pos => Boolean(rows[pos].dossier)", position):
            expect(labels).to_have_text(titles)
        else:
            expect(labels).to_have_count(0)
    v.page.go_back()
    expect(v.get("#content .primary")).to_be_visible()


def closure_in_timeline(v):
    """A dated closure in the published history is reachable from the full list."""
    v.get("a").filter(has_text="Все даты").click()
    v.get("#search").fill("TOOL-8")
    expect(v.at("TOOL-8").locator("xpath=ancestor::tr").locator(".col-date")).to_contain_text("2026-12-02")
    v.at("TOOL-8").click()
    expect(v.get("#facts")).to_contain_text("Дата по истории")
    expect(v.get("#published-history")).to_contain_text("`closed` 2026-12-02")
    expect(v.get("#summary")).not_to_contain_text("Дата результата")
    v.get("#back").click()
    expect(v.get("#search")).to_have_value("TOOL-8")
    v.page.go_back()
    expect(v.get("#content .primary")).to_be_visible()


def search_and_filters(v):
    page, get = v.page, v.get
    get("#skip").click()
    expect(get("#count")).to_be_focused()
    get("#search").focus()
    page.keyboard.press("Tab")
    verify(v.evaluate("getComputedStyle(document.activeElement).outlineStyle !== 'none'"))
    search = get("#search")
    search.fill("ничего-не-найдено-99")
    expect(get("#results .entry")).to_have_count(0)
    v.reset()
    before = get("#results .entry").count()
    get("#more").click()
    expect(get("#results .entry").nth(before)).to_be_focused()
    for query in ("просмотр статуса и проверка", "scheduled head remained readable", "FIND-CSV-41"):
        search.fill(query)
        expect(v.at("OPS-10")).to_be_visible()
    for query, key in (("заявлено 1023", "SD-SMB-01.A-01"), ("подменить цель", "CHECK-K01-1")):
        search.fill(query)
        v.at(key).click()
        expect(get("#permalink")).to_have_text(key)
        get("#translation").click()
        expect(get("#document")).to_be_visible()
        for word in query.split():
            expect(get("#raw")).to_contain_text(word, ignore_case=True)
        get("#back").click()
        expect(get("#detail")).to_be_hidden()
        expect(search).to_have_value(query)
    for alias in ("К04.2", "K04.2", "k04-2"):
        search.fill(alias)
        expect(get("#results .entry").first).to_have_text("К04.2")
    v.reset()
    for field in ("library", "area", "priority", "operation", "status", "applicability",
                  "module", "confirmation", "outcome", "gap", "severity"):
        v.choose(field)
        expect(get("#results .entry").first).to_be_visible()
        v.reset()
    v.tab("Case")
    v.choose("resultConfirmation", "stale")
    expect(v.at("SD-CSV-04.B-03")).to_be_visible()
    search.fill("Другая ревизия")
    expect(v.at("SD-CSV-04.B-03")).to_be_visible()
    v.reset()
    v.tab("Requirement")
    v.choose("status", "Agreed")
    v.choose("status", "Accepted")
    verify(v.evaluate("matches.length === group('Requirement').filter(r => ['Agreed','Accepted'].includes(r.status)).length"))
    get("#chips button").first.click()
    verify(v.evaluate("matches.every(row => row.status === 'Accepted')"))
    v.choose("module", "adapters/adapter-transport-smb")
    v.tab("Asset")
    expect(get("#status")).to_have_count(0)
    verify(v.evaluate("!choices('', 'status').includes('Objective')"))
    expect(get("#confirmation")).to_have_count(0)
    expect(get("#notice")).to_contain_text("Статус")
    expect(get("#chips")).to_contain_text("adapter-transport-smb")
    v.reset()
    expect(get("#notice")).to_be_hidden()
    expect(get("#content")).to_contain_text("Числа открывают связанные записи")
    verify(v.evaluate("""() => group('Asset').every(row => {
      const modules = groupsByRow.get(row).get('Module') ?? new Map();
      const links = [...modules.values()].filter(reasons =>
        [...reasons].every(label => label.startsWith('Контекст операции')));
      const labels = listValues(row, 'module').querySelectorAll('small');
      return labels.length === (links.length && links.length === modules.size ? 1 : links.length);
    })"""))
    get("#columns summary").click()
    get('#columns input[value="owner"]').check()
    page.keyboard.press("Escape")
    expect(get("td.col-owner").first).to_be_visible()
    get("#density").click()
    expect(get("#density")).to_have_attribute("aria-pressed", "true")
    if v.narrow:
        get("#sort-select").select_option("risks")
        get("#reverse").click()
    else:
        get("th.col-risks button").click(click_count=1)
        get("th.col-risks button").click()
    verify(v.evaluate("matches.every((r,i) => !i || related(matches[i-1],'Risk').length >= related(r,'Risk').length)"))
    v.capture("assets")
    first = get("#results tbody tr").first
    expected = first.locator(".col-risks a").inner_text()
    first.locator(".col-risks a").click()
    expect(get("#count")).to_contain_text(f"Найдено {expected} из {expected}")
    verify(v.evaluate("new Set(matches).size === matches.length && matches.every(r => r.kind === 'Risk')"))
    page.go_back()
    expect(get("#density")).to_have_attribute("aria-pressed", "true")
    expect(get("th.col-risks")).to_have_attribute("aria-sort", "descending")


def save_and_restore(v):
    page, get = v.page, v.get
    v.choose("module", "adapters/adapter-transport-smb")
    get("#search").fill("SMB")
    address = page.url
    if v.private:
        verify("SMB" not in address and "adapter" not in address and "local=" in address)
    else:
        verify("SMB" in address and "sort=risks" in address)
        page.reload()
        expect(get("#search")).to_have_value("SMB")
    get("#save summary").click()
    get("#save input").fill("Мои активы")
    get("#save button").click()
    expect(get("#save [role=status]")).to_contain_text("Сохранено")
    verify("saved=" in page.url and "SMB" not in page.url)
    page.reload()
    expect(get("#search")).to_have_value("SMB")
    expect(get("#density")).to_have_attribute("aria-pressed", "true")
    expect(get("th.col-risks")).to_have_attribute("aria-sort", "descending")
    expect(get("td.col-owner").first).to_be_visible()
    if v.narrow:
        get("#menu").click()
    get("#pins button").click()
    expect(get("#pins")).to_be_hidden()
    verify(v.evaluate("localStorage.length === 0"))
    if v.narrow:
        get("#menu").click()
    if v.private:
        page.reload()
        expect(get("h1").first).to_have_text("Адрес недоступен")
        get("#content a").first.click()
    else:
        v.reset()
    v.tab("Finding")
    v.choose("severity", "Medium")
    if v.narrow:
        get("#sort-select").select_option("id")
    else:
        get("th.col-id button").click()
    v.at("FIND-DOC-43").scroll_into_view_if_needed()
    v.at("FIND-DOC-43").focus()
    scroll, url = v.evaluate("scrollY"), page.url
    verify(scroll > 0)
    page.keyboard.press("Enter")
    expect(get("#heading")).to_be_focused()
    expect(get("#detail")).to_have_attribute("role", "dialog")
    verify(v.evaluate("byId('workspace').inert && byId('masthead').inert"))
    v.capture("finding")
    v.relation("RESULT-SD-DOC-04.scope-check")
    get("#open").click()
    expect(get("#proof")).to_contain_text("FIND-DOC-43")
    expect(get("#proof-meta")).to_contain_text("440b1d51")
    for key in ("SD-DOC-04.B-03", "К03.1", "SD-DOC-04.3", "RISK-DOC-43",
                "THR-DOC-43", "ASSET-DOC-43", "MODULE-ioc-application"):
        v.relation(key)
    v.capture("module")
    v.relation("ASSET-DOC-43")
    modules = get('#connections .relation-group[data-kind="Module"]')
    if not modules.evaluate("details => details.open"):
        modules.locator("summary").click()
    modules.locator(".see-all").click()
    expect(get("#shortcuts [aria-pressed=true]")).to_have_attribute("value", "Module")
    expect(get("#detail")).to_be_hidden()
    page.go_back()
    expect(get("#detail")).to_have_attribute("role", "dialog")
    expect(get("#shortcuts [aria-pressed=true]")).to_have_attribute("value", "Finding")
    expect(get(".current-row .entry")).to_have_text("FIND-DOC-43")
    get("#graph-toggle").click()
    expect(get("#graph .node").first).to_be_visible()
    get("#graph").scroll_into_view_if_needed()
    v.capture("graph")
    get("#graph-kind").select_option("Threat")
    get("#graph").scroll_into_view_if_needed()
    get("#graph .node").first.click()
    expect(get("#permalink")).to_have_text("THR-DOC-43")
    get("#previous").click()
    expect(get("#graph-kind")).to_have_value("Threat")
    expect(get("#graph .node").first).to_be_focused()
    get("#graph .node").first.click()
    get("#standalone").click()
    expect(get("#detail")).to_have_attribute("role", "main")
    page.go_back()
    expect(get("#detail")).to_have_attribute("role", "dialog")
    expect(get("#workspace")).to_be_visible()
    expect(get("#permalink")).to_have_text("THR-DOC-43")
    page.go_forward()
    expect(get("#detail")).to_have_attribute("role", "main")
    get("#back").click()
    expect(get("#detail")).to_be_hidden()
    expect(v.at("FIND-DOC-43")).to_be_focused()
    expect(get(".current-row .entry")).to_have_text("FIND-DOC-43")
    expect(get("#chips")).to_contain_text("Средний")
    expect(get("th.col-id")).to_have_attribute("aria-sort", "ascending")
    verify(abs(scroll - v.evaluate("scrollY")) < 3 and page.url == url)
    v.at("FIND-DOC-43").click()
    page.go_back()
    expect(v.at("FIND-DOC-43")).to_be_focused()


def sources_and_history(v):
    page, get = v.page, v.get
    v.record("MODULE-ioc-application")
    get("#source").click()
    expect(get("#raw mark")).to_have_text("ioc-application")
    verify(v.evaluate("""() => group('Module').every(row =>
      ['source', 'translation'].every(view => {
        readDocument(row, view);
        return byId('raw').querySelector('mark')?.textContent === row.title;
      }))"""))
    v.record("SD-SMB-01.1")
    get("#source").press("Enter")
    expect(get("#raw mark")).to_have_text("SD-SMB-01.1")
    get("#translation").click()
    expect(get("#raw")).to_contain_text("Область")
    page.reload()
    expect(get("#permalink")).to_have_text("SD-SMB-01.1")
    expect(get("#document")).to_be_visible()
    v.record("SD-SMB-02.1")
    expect(get("#summary")).to_contain_text("Согласовано")
    expect(get("#facts")).to_contain_text("Проект")
    get("#open").click()
    expect(get("#proof")).to_contain_text("Нет подтверждения")
    v.record("SD-SMB-01.1")
    expect(get("#facts")).to_contain_text("Базовая версия в тексте")
    expect(get("#summary")).not_to_contain_text("Ревизия результата")
    v.visit("k04-2")
    expect(get("#permalink")).to_have_text("К04.2")
    v.visit("FIND-CSV-41")
    expect(get("#permalink")).to_have_text("OPS-10")
    get("#open").click()
    expect(get("#proof")).to_contain_text("2026-12-20")
    expect(get("#published-history")).to_contain_text("scheduled head")
    expect(get("#proof")).not_to_contain_text("scheduled head")
    v.relation("SD-CSV-04.3")
    expect(get("#summary")).to_contain_text("Пройдена")
    expect(get("#summary")).to_contain_text("Другая ревизия")
    expect(get("#facts")).to_contain_text("440b1d51")
    expect(get("#summary")).to_contain_text("Ревизия результата")
    expect(get("#summary")).to_contain_text("f26846ffd3fac116cf7891510f154365dd2c7188")
    v.record("OPS-10")
    v.relation("SD-CSV-04.B-03")
    v.relation("RESULT-SD-CSV-04.status")
    get("#open").click()
    table = get("#proof table").first
    expect(table.locator("th[scope=col]")).to_have_count(3)
    expect(table.locator("th").first).to_have_text("Stable ledger")
    if v.narrow:
        scroll = get("#proof .table-wrap").first
        scroll.focus()
        expect(scroll).to_be_focused()
        verify(scroll.evaluate("s => s.scrollWidth > s.clientWidth"))
    table.scroll_into_view_if_needed()
    v.capture("table")
    v.relation("SD-CSV-04.B-01")
    v.record("SD-OPS-05.B-02")
    v.relation("RESULT-SD-OPS-05.outputs")
    v.relation("SD-OPS-05.B-03")
    v.record("SD-SMB-02.B-05")
    replay = "RESULT-SD-STATE-05.replay"
    expect(v.at(replay, "#connections")).to_contain_text("Наблюдение без вердикта")
    v.relation(replay)
    expect(get("#summary")).to_contain_text("SD-STATE-05.B-03")
    v.relation("SD-STATE-05.B-03")
    expect(v.at(replay, "#connections")).to_contain_text("Не пройдена")
    v.relation(replay)
    v.relation("SD-SMB-02.B-05")
    expect(get("#summary")).not_to_contain_text("Не пройдена")
    v.record("SD-LIB-04.B-02")
    observation = get("#summary details").filter(has_text="RESULT-SD-LIB-04.residual")
    observation.locator("summary").click()
    expect(observation).to_contain_text("Повтор отклонён")
    expect(observation).not_to_contain_text("HOLDOVER")
    v.record("RESULT-SERVICE-REVIEW.local-execution")
    for tab, heading in (("source", "## Local execution"), ("translation", "## Локальные проверки")):
        get("#" + tab).click()
        expect(get("#raw mark")).to_have_text(heading)
    for key in ("FIND-DOC-43", "FIND-BASE-03"):
        v.record(key)
        get("#inventory").click()
        expect(get("#raw mark")).to_have_text(key)
    if v.private:
        for key in ("source", "supplement"):
            row = v.evaluate("key => rows.find(r => r[key]?.startsWith('registry/'))?.id", key)
            if row:
                v.record(row)
                get("#open").click()
                if key == "supplement":
                    expect(get("#dossier-proof")).to_be_visible()
                    expect(get("#dossier-meta")).to_contain_text("registry/")
                    expect(get("#proof-meta")).to_contain_text("docs/")
                    expect(get("#proof-meta")).not_to_contain_text("registry/")
                    verify(get("#observation").inner_text().strip())
                else:
                    expect(get("#dossier-proof")).to_be_hidden()
                get("#" + key).click()
                expect(get("#path")).to_contain_text("registry/")
    else:
        verify(v.evaluate("!Object.keys(documents).some(p => p.startsWith('registry/'))"))
    v.visit("not-a-real-id")
    expect(get("#record")).to_be_hidden()


def scoped_search(v):
    """A primary verdict remains searchable when a second case reuses part of the evidence."""
    get = v.get
    v.visit("checks")
    entries = get(".analytics-table tbody tr")
    for key, outcome, en, ru in (
            ("OUT-03.binding", "FAIL", "Dry run and reconciliation", "Пробный запуск и сверка"),
            ("STATE-05.replay", "FAIL", "One millisecond later", "На двух изолированных копиях"),
            ("OPS-02.profile", "FAIL", "Sibling with an unknown IOC key", "Без соседнего файла"),
            ("OPS-05.outputs", "FAIL", "printed the marker", "напечатал метку"),
            ("CSV-04.ops-10-verification", "PASS", "temporary SQLite files", "временные файлы SQLite")):
        get("#checks-result").select_option(outcome)
        for phrase in (en, ru):
            get("#checks-query").fill(phrase)
            expect(entries.filter(has_text="RESULT-SD-" + key)).to_have_count(1)
    for query, source, outcome in (
            ("Пробный запуск и сверка", "OUT-03.binding", "OBSERVED"),
            ("Dry run and reconciliation", "OUT-03.binding", "OBSERVED"),
            ("temporary SQLite files", "CSV-04.ops-10-verification", "OBSERVED"),
            ("TRACE", "OPS-05.outputs", "FAIL"),
            ("CR/LF", "OPS-05.outputs", "FAIL")):
        get("#checks-result").select_option(outcome)
        get("#checks-query").fill(query)
        expect(entries.filter(has_text="RESULT-SD-" + source)).to_have_count(0)
    # Both CSV passages mention an unresolved neighbouring issue. Only
    # the integration record supplies the direct verification of OPS-10.
    get("#checks-result").select_option("PASS")
    for term in ("FIND-OPS-42", "OPS-10", "FIND-CSV-41"):
        get("#checks-query").fill(term)
        expect(entries).to_have_count(2)
        for label in ("Локальная проверка", "После интеграции"):
            cell = entries.filter(has_text=label).locator("td").last
            matched = "OPS-10" if term == "FIND-CSV-41" else term
            expect(cell.get_by_role("link", name=matched, exact=True)).to_be_visible()
            for summary in cell.locator("details:not([open]) > summary").all():
                summary.click()
            for name in ("FIND-OPS-42", "OPS-10"):
                link = cell.get_by_role("link", name=name, exact=True)
                expect(link).to_be_visible()
                direct = name == "OPS-10" and label == "После интеграции"
                verify(link.evaluate("a => a.closest('td').innerText.indexOf(a.textContent) < "
                                     "a.closest('td').innerText.indexOf('Только упомянуты')") == direct)
    get("#checks-result").select_option("OBSERVED")
    # OPS-1 is a different, valid finding. A non-ID fragment still matches text.
    get("#checks-query").fill("OPS-1")
    expect(entries.filter(has_text="RESULT-SERVICE-REVIEW.probe")).to_have_count(0)
    for term in ("C4 and O4", "OPS-10", "FIND-CSV-41"):
        get("#checks-query").fill(term)
        probe = entries.filter(has_text="RESULT-SERVICE-REVIEW.probe")
        expect(probe).to_have_count(1)
        expect(probe.locator("td").last).to_contain_text("Только упомянуты")
        expect(probe.locator("td").last.get_by_role("link", name="OPS-10", exact=True)).to_be_visible()
    # Check source names absent from the title, including one in a Markdown
    # destination. The linked observations have no verification verdict.
    for term in ("FIND-CSV-41", "find-csv-41", "OPS-10"):
        get("#checks-query").fill(term)
        related = entries.filter(has_text="RESULT-SD-CSV-04.status")
        expect(related).to_have_count(1)
        expect(related).to_contain_text("SD-CSV-04.B-03")
        expect(related).not_to_contain_text("SD-CSV-04.B-01")
        expect(related.locator("td").last).to_contain_text("Только упомянуты")
        expect(related.locator("td").last.get_by_role("link", name="OPS-10", exact=True)).to_be_visible()
    get("#checks-query").fill("OUT-2")
    linked = entries.filter(has_text="RESULT-SD-CSV-02.g03")
    expect(linked).to_have_count(2)
    for case in ("SD-CSV-02.C-01", "SD-OUT-01.B-02"):
        expect(linked.filter(has_text=case)).to_contain_text("Только упомянуты")
    for name, subjects in (("FIND-OPS-51", {"B-01", "B-02"}), ("FIND-OPS-53", {"B-03"})):
        get("#checks-query").fill(name)
        outputs = entries.filter(has_text="RESULT-SD-OPS-05.outputs")
        expect(outputs).to_have_count(len(subjects))
        for case in subjects:
            excerpt = outputs.filter(has_text="SD-OPS-05." + case)
            expect(excerpt.locator("td").last).to_contain_text("Только упомянуты")
            expect(excerpt.locator("td").last.get_by_role("link", name=name, exact=True)).to_be_visible()
            expect(excerpt.locator("td").nth(4)).not_to_contain_text("Отклонения")
    get("#checks-result").select_option("FAIL")
    for name, key in (("FIND-OPS-51", "OPS-05.outputs"), ("FIND-OPS-53", "OPS-05.outputs"),
                      ("FIND-CSV-42", "STATE-05.replay"), ("FIND-SMB-12", "STATE-05.replay")):
        get("#checks-query").fill(name)
        expect(entries.filter(has_text="RESULT-SD-" + key)).to_have_count(0)
    get("#checks-query").fill("FIND-OPS-54")
    expect(entries.filter(has_text="RESULT-SD-OPS-05.outputs")).to_contain_text("SD-OPS-05.1")
    get("#checks-query").fill("")
    get("#checks-result").select_option("")
    # Read each case, clause, rule and finding back from the rendered table.
    # Check the matching rows and visibility, not just the number of hits.
    verify(v.evaluate("""() => {
      const read = () => [...byId("content").querySelectorAll("tbody tr")].map(tr => {
        const links = pos => [...tr.cells[pos].querySelectorAll("a[data-record]")].map(a => a.title.split(" · ")[0]);
        const cases = [...tr.cells[1].querySelectorAll(".column-list .column-list a[data-record]")]
          .map(link => link.textContent);
        return {key: JSON.stringify([links(1), links(2), links(3), tr.cells[4].textContent]),
          refs: [...cases, ...links(2), ...links(3), ...links(5)]};
      });
      const all = read(), field = byId("checks-query");
      for (const id of new Set(all.flatMap(row => row.refs))) {
        field.value = id;
        field.dispatchEvent(new Event('input'));
        const expected = all.filter(row => row.refs.includes(id));
        if (JSON.stringify(read()) !== JSON.stringify(expected)) return false;
        if ([...byId("content").querySelectorAll("tbody tr")].some(row =>
          ![...row.querySelectorAll("a[data-record]")].some(a =>
            a.textContent === id && a.getClientRects().length > 0))) return false;
      }
      return all.some(row => row.refs.length);
    }"""))
    v.visit("registry")
    v.tab("Case")
    for query, own, other in (("FIND-OPS-43", "B-03", "B-02"), ("FIND-OPS-42", "B-02", "B-03")):
        get("#search").fill(query)
        expect(v.at("SD-OPS-04." + own)).to_be_visible()
        expect(v.at("SD-OPS-04." + other)).to_have_count(0)


def context_links(v):
    get = v.get
    verify(v.evaluate("""() => group("Case").every(check => (check.caseMaterial ?? []).every(part => {
      const source = lookup(part.sourceRecord ?? part.review);
      return ["source", "translation"].every(view => {
        readDocument(source, view);
        return byId("raw").querySelector("mark")?.textContent === 'id="' + part.anchor + '"';
      });
    }))"""))
    for case in ("SD-BUILD-04.B-03", "SD-BUILD-04.C-01"):
        v.record(case)
        material = get("#summary details").filter(has_text="Разбор на бумаге")
        material.locator("summary").click()
        expect(material).to_contain_text("не испытывали")
        material.get_by_text("Открыть протокол", exact=True).click()
        expect(get("#raw mark")).to_have_text('id="g09"')
        v.page.reload()
        expect(get("#raw mark")).to_have_text('id="g09"')
    v.record("SD-SMB-03.B-04")
    dependency = get("#summary details").filter(has_text="Спор о владении")
    dependency.locator("summary").click()
    expect(dependency.get_by_text("SD-SMB-02.B-03", exact=True)).to_be_visible()
    dependency.get_by_text("RESULT-SD-SMB-02.residual", exact=True).click()
    expect(get("#proof")).to_contain_text("FIND-SMB-13")
    for case in ("SD-CSV-02.B-01", "SD-CSV-02.B-02"):
        v.record(case)
        detail = get("#summary details").filter(has_text="RESULT-SD-CSV-02.local")
        detail.locator("summary").click()
        expect(detail).to_contain_text("REJECTED")
        expect(detail).to_contain_text("[…]")
        expect(detail).not_to_contain_text("Семь отказов")
        detail.get_by_text("RESULT-SD-CSV-02.local", exact=True).click()
        combined = get("#summary details").filter(has_text="Общие итоги серии")
        expect(combined).to_have_count(1)
        combined.locator("summary").click()
        for phrase in ("В пяти примерах", "Семь отказов", "Четыре отдельные поставки"):
            expect(combined).to_contain_text(phrase)


def follow_all(v, origin, kind):
    get = v.get
    v.record(origin)
    group = get(f'#connections .relation-group[data-kind="{kind}"]')
    if not group.evaluate("details => details.open"):
        group.locator("summary").click()
    group.locator(".see-all").click()
    expect(get("#results tbody")).to_be_visible()


def experiment_search(v):
    """Keep the original report searchable without crediting its other experiments."""
    get = v.get
    copy = "RESULT-SD-SMB-03.residual"
    intake = "RESULT-SD-DOC-01.residual"
    retry = ("No partial remained at final inspection", "незавершённых копий не осталось")
    restart = ("one rename and one download", "одно переименование и одно скачивание")
    control = ("five artifacts", "пять артефактов")
    preview = ("Dry run created no business rows", "не появилось бизнес-строк")
    v.visit("checks")
    lines = get(".analytics-table tbody tr")
    for outcome in ("", "OBSERVED", "PASS", "FAIL"):
        get("#checks-result").select_option(outcome)
        for phrases, proof, case in ((retry, copy, None), (restart, copy, "SD-SMB-03.B-04"),
                                     (control, intake, "SD-DOC-01.B-03")):
            for phrase in phrases:
                get("#checks-query").fill(phrase)
                selected = lines.filter(has_text=proof)
                if case and outcome in ("", "OBSERVED"):
                    expect(selected).to_have_count(1)
                    expect(selected).to_contain_text(case)
                else:
                    expect(selected).to_have_count(0)
    v.visit("registry")
    v.tab("Evidence")
    for phrase in retry:
        get("#search").fill(phrase)
        expect(v.at(copy)).to_be_visible()
    get("#search").fill("")
    v.choose("outcome", "OBSERVED")
    for phrase in retry:
        get("#search").fill(phrase)
        expect(v.at(copy)).to_have_count(0)
    for origin, proof, include, exclude in (
            ("SD-SMB-03.B-04", copy, restart, retry),
            ("SD-DOC-01.B-01", intake, preview, control),
            ("SD-DOC-01.B-03", intake, control, preview),
            ("SD-DOC-01.5", intake, control, preview)):
        follow_all(v, origin, "Evidence")
        for phrase in include:
            get("#search").fill(phrase)
            expect(v.at(proof)).to_be_visible()
        for phrase in exclude:
            get("#search").fill(phrase)
            expect(v.at(proof)).to_have_count(0)
    v.record("SD-SMB-03.6")
    expect(v.at(copy, "#connections")).to_have_count(1)
    v.record("SD-SMB-03.7")
    expect(v.at(copy, "#connections")).to_have_count(0)
    expect(v.at("RESULT-SMB-PILOT-REVIEW.g06", "#connections")).to_have_count(1)


def experiment_filters(v):
    """Module, operation, subject and text must refer to the same observation."""
    get = v.get
    copy = "RESULT-SD-SMB-03.residual"
    intake = "RESULT-SD-DOC-01.residual"
    follow_all(v, "SD-SMB-03.B-04", "Evidence")
    get("#search").fill("adapter-ingest")
    expect(v.at(copy)).to_be_visible()
    v.choose("operation", "SD-CSV-01")
    expect(v.at(copy)).to_have_count(0)
    v.choose("operation", "SD-SMB-03")
    expect(v.at(copy)).to_be_visible()
    follow_all(v, "SD-DOC-01.5", "Evidence")
    get("#search").fill("five artifacts")
    v.choose("module", "adapters/adapter-source-process")
    expect(v.at(intake)).to_have_count(0)
    v.choose("module", "bootstrap/ioc-app")
    expect(v.at(intake)).to_be_visible()
    v.visit("registry")
    v.tab("Evidence")
    v.choose("module", "adapters/adapter-source-process")
    v.choose("operation", "SD-DOC-05")
    expect(v.at(intake)).to_have_count(0)
    v.choose("operation", "SD-DOC-01")
    get("#search").fill("не появилось бизнес-строк")
    expect(v.at(intake)).to_be_visible()
    get("#search").fill("пять артефактов")
    expect(v.at(intake)).to_have_count(0)
    # This finding is a document link outside all three observations.
    # It must not bypass the passage filters in either direction.
    for related in (True, False):
        if related:
            follow_all(v, "FIND-DOC-02", "Evidence")
        else:
            v.visit("registry")
            v.tab("Evidence")
            get("#search").fill("FIND-DOC-02")
        expect(v.at(intake)).to_be_visible()
        v.choose("module", "adapters/adapter-source-process")
        v.choose("operation", "SD-DOC-05")
        expect(v.at(intake)).to_have_count(0)
        if related:
            for phrase in ("five artifacts", "пять артефактов"):
                get("#search").fill(phrase)
                expect(v.at(intake)).to_have_count(0)


def deviation_scope(v):
    """Keep the other observed clause outside the deviation in both directions."""
    get = v.get
    finding = "FIND-SMB-13"
    proof = "RESULT-SD-SMB-02.residual"
    first, affected = "SD-SMB-02.1", "SD-SMB-02.2"
    follow_all(v, finding, "Evidence")
    link = v.at(proof).locator("xpath=ancestor::tr")
    expect(link).to_contain_text(affected)
    expect(link).not_to_contain_text(first)
    get("#search").fill(first)
    expect(v.at(proof)).to_have_count(0)
    get("#search").fill(affected)
    expect(v.at(proof)).to_be_visible()
    for clause in (first, affected):
        follow_all(v, clause, "Evidence")
        expect(v.at(proof)).to_be_visible()
        get("#search").fill(finding)
        expect(v.at(proof)).to_have_count(int(clause == affected))
    v.visit("registry")
    v.tab("Evidence")
    get("#search").fill(finding)
    v.choose("module", "core/ioc-application-tck")
    expect(v.at(proof)).to_have_count(0)
    v.choose("module", "core/ioc-application-tck", False)
    v.choose("module", "adapters/adapter-ingest")
    expect(v.at(proof)).to_be_visible()


def finding_links(v):
    """A finding can be the subject of verification, a deviation or just a reference."""
    get = v.get

    def row(key):
        return get("#results tbody tr").filter(has=get(".col-id").get_by_text(key, exact=True))

    output = "RESULT-SD-OPS-05.outputs"
    for finding, cases in (("FIND-OPS-53", ("B-03",)), ("FIND-OPS-51", ("B-01", "B-02"))):
        follow_all(v, finding, "Evidence")
        entry = row(output)
        expect(entry).not_to_contain_text("Не пройдена")
        expect(entry).to_contain_text("Только упоминание")
        expect(entry).to_contain_text("Наблюдение без вердикта")
        for case in ("B-01", "B-02", "B-03"):
            if case in cases:
                expect(entry).to_contain_text("SD-OPS-05." + case)
            else:
                expect(entry).not_to_contain_text("SD-OPS-05." + case)
        v.choose("outcome", "FAIL")
        expect(entry).to_have_count(0)
        v.choose("outcome", "FAIL", False)
        v.choose("outcome", "OBSERVED")
        expect(entry).to_have_count(1)
        # B-01 did print the marker. Only B-03 discusses protected intent.
        get("#search").fill("protected intent" if "B-01" in cases else "printed the marker")
        expect(entry).to_have_count(0)
        for phrase in (("printed the marker", "TRACE") if "B-01" in cases else ("CR/LF", "protected intent")):
            get("#search").fill(phrase)
            expect(entry).to_have_count(1)
    follow_all(v, "FIND-OPS-54", "Evidence")
    v.choose("outcome", "FAIL")
    expect(row(output)).to_contain_text("Не пройдена")
    expect(row(output)).to_contain_text("SD-OPS-05.1")
    expect(row(output)).not_to_contain_text("Только упоминание")
    for path in ("related", "registry", "checks"):
        if path == "registry":
            v.visit("registry")
            v.tab("Evidence")
            get("#columns summary").click()
            get('#columns input[value="outcome"]').check()
            v.page.keyboard.press("Escape")
            v.choose("outcome", "FAIL")
        if path == "checks":
            v.visit("checks")
            get("#checks-result").select_option("FAIL")
        search = get("#checks-query" if path == "checks" else "#search")
        target = get(".analytics-table tbody tr").filter(has_text=output) if path == "checks" else row(output)
        search.fill("printed the marker")
        expect(target).to_have_count(1)
        expect(target).to_contain_text("Не пройдена")
        partial = ("AUTH_FAILED", "CONFIG.YAML_INVALID", "Метки пароля не было")
        for phrase in partial:
            search.fill(phrase)
            expect(target).to_have_count(0)
        if path == "checks":
            get("#checks-result").select_option("OBSERVED")
        else:
            v.choose("outcome", "FAIL", False)
            v.choose("outcome", "OBSERVED")
        for phrase in partial:
            search.fill(phrase)
            expect(target).to_have_count(1)
            expect(target).to_contain_text("Наблюдение без вердикта")
            expect(target).not_to_contain_text("Не пройдена")
    follow_all(v, "FIND-OPS-42", "Evidence")
    v.choose("outcome", "PASS")
    for suffix in ("verification", "integration"):
        local = row("RESULT-SD-CSV-04.ops-10-" + suffix)
        expect(local).to_contain_text("Только упоминание")
        expect(local).to_contain_text("SD-CSV-04.3")
        expect(local).to_contain_text("SD-CSV-04.B-03")
    proof = "RESULT-SD-CSV-04.ops-10-integration"
    follow_all(v, "OPS-10", "Evidence")
    expect(row(proof)).to_contain_text("Проверка находки")
    expect(row(proof)).to_contain_text("Пройдена")
    def proof_link(key):
        return get(f'.analytics-table tbody td:nth-child(2) a[title^="{key} · "]')

    # The same case ID is displayed in a multi-passage local record and a
    # single integration record. Neither run is a verification of OPS-1.
    for path in ("OPS-10", "FIND-OPS-42", "registry", "checks"):
        if path == "checks":
            v.visit("checks")
            get("#checks-result").select_option("PASS")
        else:
            if path == "registry":
                v.visit("registry")
                v.tab("Evidence")
            elif path != "OPS-10":
                follow_all(v, path, "Evidence")
            v.choose("outcome", "PASS")
        search = get("#checks-query" if path == "checks" else "#search")
        for phrase, found in (("SD-CSV-04.B-03", True), ("SD-CSV-04.3", True), ("FIND-CSV-41", True),
                              ("OPS-1", False), ("SD-CSV-04.C-01", False), ("SD-CSV-04.B-01", False),
                              ("OPS-10", True), ("FIND-OPS-42", True)):
            search.fill(phrase)
            for record in (proof, "RESULT-SD-CSV-04.ops-10-verification"):
                match = proof_link(record) if path == "checks" else row(record)
                expect(match, f"{path} / {phrase} / {record}").to_have_count(int(found))
        for text in ("Host role checks", "роли на целевом узле"):
            search.fill(text)
            target = proof_link(proof) if path == "checks" else row(proof)
            expect(target).to_have_count(1)
    follow_all(v, proof, "Finding")
    expect(row("OPS-10")).to_contain_text("Проверка находки")
    for finding in ("FIND-OPS-42", "FIND-SMB-05", "FIND-CSV-42"):
        expect(row(finding)).to_contain_text("Только упоминание")
        expect(row(finding)).not_to_contain_text("Пройдена")
    follow_all(v, "FIND-CSV-42", "Evidence")
    entry = row("RESULT-SD-STATE-05.replay")
    expect(entry).to_contain_text("Только упоминание")
    v.choose("outcome", "FAIL")
    expect(entry).to_have_count(0)

    # Reviews have no outcome. The raw report can contain an OPS-10 heading
    # without any reference to OPS-1. Compare exact links with filters off.
    review = "REVIEW-SD-CSV-04"
    for path in ("registry", "reviews"):
        if path == "registry":
            v.visit("registry")
            v.tab("Evidence")
            query, target = get("#search"), row(review)
        else:
            v.visit("checks")
            get("#checks-mode").select_option("reviews")
            query, target = get("#checks-query"), proof_link(review)
        query.fill("FIND-CSV-42")
        expect(target).to_have_count(1)
        query.fill("OPS-1")
        expect(target).to_have_count(0)
        query.fill("Integration verification")
        expect(target).to_have_count(1)


def document_findings(v):
    """Match whole evidence links without converting a mention to an observation."""
    get = v.get

    # Build the expected set from the document graph independently of the
    # rendered table. A mention outside a tested passage belongs only here.
    records = {row["id"]: row for row in v.evaluate(
        """() => JSON.parse(document.getElementById("data").textContent).rows
            .map(({id, kind, links, incoming}) => ({id,kind,links,incoming}))""")}

    def linked(key, kind):
        source = records[key]
        return {edge["target"] for edge in source["links"] + source["incoming"]
                if records[edge["target"]]["kind"] == kind}

    v.visit("registry")
    v.tab("Evidence")
    for key, row in records.items():
        if row["kind"] != "Finding" or not (expected := linked(key, "Evidence")):
            continue
        verify(all(key in linked(proof, "Finding") for proof in expected))
        get("#search").fill(key)
        while get("#more").is_visible():
            get("#more").click()
        hits = get("#results .entry").all_text_contents()
        if len(hits) != len(expected) or set(hits) != expected:
            raise ValueError("Check whole-document links in the evidence registry")
    evidence = linked("OPS-10", "Evidence")
    outside = ("RESULT-SD-CSV-04.expiry", "RESULT-SD-STATE-01.g07")
    verify(set(outside) <= evidence)
    for proof in outside:
        verify("OPS-10" in linked(proof, "Finding"))
    for origin in (None, "OPS-10"):
        if origin:
            follow_all(v, origin, "Evidence")
        for key in ("OPS-10", "FIND-CSV-41"):
            get("#search").fill(key)
            expect(get("#results .entry")).to_have_count(len(evidence))
            verify(set(get("#results .entry").all_text_contents()) == evidence)
            for proof in outside:
                line = get("#results tbody tr").filter(has=get(".col-id").get_by_text(proof, exact=True))
                expect(line).to_contain_text("Вне проверяемого фрагмента")
                expect(line).not_to_contain_text("Пройдена")
        for result in ("OBSERVED", "FAIL", "PASS"):
            v.choose("outcome", result)
            for proof in outside:
                expect(v.at(proof)).to_have_count(0)
            v.choose("outcome", result, False)
    for proof in outside:
        if len(linked(proof, "Finding")) == 1:
            v.record(proof)
            v.relation("OPS-10")
            expect(get("#permalink")).to_have_text("OPS-10")
            continue
        follow_all(v, proof, "Finding")
        for key in ("OPS-10", "FIND-CSV-41"):
            get("#search").fill(key)
            expect(v.at("OPS-10")).to_be_visible()
        get("#search").fill("OPS-1")
        expect(v.at("OPS-10")).to_have_count(0)


def reports(v):
    page, get = v.page, v.get
    # The grouped reverse route must keep the same scope as the source
    # card, including search, proof links and the result filter.
    v.record("SD-CSV-04.C-01")
    group = get('#connections .relation-group[data-kind="Requirement"]')
    if not group.evaluate("details => details.open"):
        group.locator("summary").click()
    group.locator(".see-all").click()
    target = get("#results tbody tr").filter(has_text="SD-CSV-04.3")
    expect(target).to_contain_text("Нет данных о запуске")
    expect(target.locator(".col-proof a")).to_have_count(0)
    get("#search").fill("Другая ревизия")
    expect(target).to_have_count(0)
    get("#search").fill("")
    v.choose("outcome", "PASS")
    expect(target).to_have_count(0)
    v.choose("outcome", "PASS", False)
    expect(target).to_have_count(1)
    v.visit("analytics/matrix")
    expect(get('#analysis-gap option[value="clause"]')).to_have_count(0)
    matrix = get("#content tbody tr")
    get("#analysis-gap").select_option("riskClause")
    for risk in ("RISK-SMB-05", "RISK-SMB-06"):
        expect(matrix.filter(has_text=risk).first).to_contain_text("Нет ссылки")
    get("#analysis-gap").select_option("assetModule")
    expect(matrix.filter(has_text="ASSET-OUT-41").first).to_contain_text("Нет пути к модулю")
    get("#analysis-gap").select_option("")
    confirmed = matrix.filter(has_text="SD-CSV-04.B-03").filter(has_text="SD-CSV-04.3").first
    unverified = matrix.filter(has_text="SD-CSV-04.C-01").filter(has_text="SD-CSV-04.3").first
    expect(confirmed).to_contain_text("Пройдена")
    expect(confirmed).to_contain_text("SQLite")
    expect(confirmed).to_contain_text("Другая ревизия")
    expect(unverified).to_contain_text("Нет данных о запуске")
    expect(unverified).not_to_contain_text("Пройдена")
    for row, key, label in ((unverified, "C-01", "Нет данных о запуске"), (confirmed, "B-03", "Пройдена")):
        row.get_by_role("link", name="SD-CSV-04." + key, exact=True).click()
        link = v.at("SD-CSV-04.3", "#connections")
        expect(link).to_contain_text(label)
        if key == "C-01":
            expect(link).not_to_contain_text("Пройдена")
        else:
            expect(link).to_contain_text("Другая ревизия")
        page.keyboard.press("Escape")
        expect(get("#detail")).to_be_hidden()
    replay = matrix.filter(has_text="SD-CSV-04.B-02").filter(has_text="SD-CSV-04.2").first
    expect(replay).to_contain_text("Наблюдение без вердикта")
    expect(replay).not_to_contain_text("Не пройдена")
    for key in ("FIND-SMB-04", "FIND-CSV-42"):
        link = replay.get_by_role("link", name="Отклонение · " + key, exact=True)
        expect(link).to_have_count(1)
        link.click()
        expect(get("#permalink")).to_have_text(key)
        page.keyboard.press("Escape")
        expect(link).to_be_focused()
    get("#analysis-module").select_option(label="adapter-store-jdbc")
    common = matrix.filter(has_text="SD-CSV-04.C-01")
    expect(common.filter(has_text="SD-CSV-04.1")).to_have_count(0)
    expect(common.filter(has_text="SD-CSV-04.3").first).to_be_visible()
    get("#analysis-module").select_option(label="ioc-app")
    expect(matrix.filter(has_text="SD-OPS-05.B-02").first).to_contain_text("RESULT-SD-OPS-05.outputs")
    expect(matrix.filter(has_text="SD-OPS-05.B-03")).to_have_count(0)
    from test_review_notes import OBSERVED
    verify(v.evaluate("""observed => group("Module").every(mod => {
      const expected = mod.links.filter(edge => edge.kind === "implementation map" &&
        lookup(edge.target).kind === "Requirement").map(edge => edge.target);
      const subset = expected.filter(id => observed.includes(id));
      return coverage(mod).total === expected.length && coverage(mod).count === subset.length &&
        subset.every(id => observations(lookup(id)).length);
    })""", sorted(OBSERVED)))
    verify(v.evaluate("coverage(lookup('MODULE-ioc-app'))") == {"total": 32, "count": 26})
    get("#analysis-module").select_option("")
    for number in (1, 2, 3):
        case = f"SD-OPS-05.B-0{number}"
        clause = f"SD-OPS-05.{number}"
        line = matrix.filter(has_text=case).filter(has_text=clause).first
        expect(line).to_contain_text("RESULT-SD-OPS-05.outputs")
        expect(line).to_contain_text("Частичное наблюдение")
        requirement, check = line.locator("td").nth(2), line.locator("td").nth(4)
        if number == 1:
            expect(requirement).to_contain_text("Итог по пункту")
            expect(requirement).to_contain_text("Не пройдена")
        else:
            expect(requirement).not_to_contain_text("Не пройдена")
        expect(requirement).not_to_contain_text("Пройдена")
        expect(check).not_to_contain_text("Не пройдена")
        expect(check).not_to_contain_text("Пройдена")
        expect(matrix.filter(has_text="SD-OPS-05.C-01").filter(has_text=clause).first).to_contain_text("Нет наблюдения")
        line.locator("a").filter(has_text=clause).first.click()
        expect(get("#summary")).to_contain_text("Не пройдена" if number == 1 else "Наблюдение без вердикта")
        note = get("#summary details").filter(has_text=case).filter(has_text="RESULT-SD-OPS-05.outputs")
        note.locator("summary").click()
        verify(note.evaluate("el => el.clientWidth >= 0.95 * el.closest('dl').clientWidth"))
        expect(note).to_contain_text(("напечатал метку", "TRACE", "CR/LF")[number - 1])
        if number == 3:
            expect(note).to_contain_text("Оценка в том же протоколе")
            expect(note).to_contain_text("FIND-OPS-53")
            expect(note).to_contain_text("независимых оповещений")
        page.keyboard.press("Escape")
        expect(get("#detail")).to_be_hidden()
    for case, clause, source in (
            ("SD-OPS-02.B-02", "SD-OPS-02.2", "RESULT-SD-OPS-04.aggregate"),
            ("SD-STATE-06.B-01", "SD-STATE-06.1", "RESULT-SD-LIB-01.restart"),
            ("SD-CSV-03.B-02", "SD-CSV-03.2", "RESULT-SD-STATE-02.residual"),
            ("SD-DOC-01.B-01", "SD-DOC-01.4", "RESULT-SD-DOC-05.preview"),
            ("SD-OUT-01.B-02", "SD-OUT-01.2", "RESULT-SD-CSV-02.g03"),
            ("SD-STATE-04.B-01", "SD-STATE-04.1", "RESULT-SD-STATE-04.residual"),
            ("SD-STATE-04.B-02", "SD-STATE-04.2", "RESULT-SD-STATE-04.residual"),
            ("SD-STATE-04.B-02", "SD-STATE-04.2", "RESULT-SD-DOC-05.preview"),
            ("SD-SMB-02.B-01", "SD-SMB-02.1", "RESULT-SD-CSV-01.queue"),
            ("SD-SMB-02.B-04", "SD-SMB-02.1", "RESULT-SD-SMB-03.residual"),
            ("SD-SMB-02.B-04", "SD-SMB-02.5", "RESULT-SD-STATE-02.g01"),
            ("SD-CSV-04.B-01", "SD-CSV-04.1", "RESULT-SD-CSV-04.ops-10-verification"),
            ("SD-OPS-04.B-02", "SD-OPS-04.2", "RESULT-SD-CSV-04.ops-10-verification"),
            ("SD-DOC-01.B-03", "SD-DOC-01.5", "RESULT-SD-STATE-02.g01"),
            ("SD-DOC-01.B-03", "SD-DOC-01.5", "RESULT-SD-DOC-01.residual"),
            ("SD-SMB-01.B-06", "SD-SMB-01.3", "RESULT-SMB-PILOT-REVIEW.g06"),
            ("SD-SMB-01.B-06", "SD-SMB-01.6", "RESULT-SMB-PILOT-REVIEW.g06"),
            ("SD-SMB-03.B-05", "SD-SMB-03.5", "RESULT-SMB-PILOT-REVIEW.g06"),
            ("SD-SMB-03.B-05", "SD-SMB-03.7", "RESULT-SMB-PILOT-REVIEW.g06"),
            ("SD-SMB-03.B-04", "SD-SMB-03.6", "RESULT-SD-SMB-03.residual"),
            ("SD-OPS-01.B-02", "SD-OPS-01.2", "RESULT-SERVICE-REVIEW.ops-01"),
            ("SD-SMB-02.B-03", "SD-SMB-02.2", "Отклонение · FIND-SMB-13"),
            ("SD-OPS-05.B-03", "SD-OPS-05.3", "RESULT-SD-OPS-05.g08")):
        expect(matrix.filter(has_text=case).filter(has_text=clause).first).to_contain_text(source)
    for case, clause, label in (
            ("SD-SMB-01.A-08", "SD-SMB-01.2", "Разбор тестов"),
            ("SD-SMB-02.A-03", "SD-SMB-02.3", "Срок и статус без проверки классификации"),
            ("SD-SMB-02.A-03", "SD-SMB-02.6", "Срок и статус без проверки классификации"),
            ("SD-SMB-02.B-05", "SD-SMB-02.6", "Срок и статус без проверки классификации"),
            ("SD-OPS-04.B-03", "SD-OPS-04.3", "Анализ исходников"),
            ("SD-DOC-04.B-03", "SD-DOC-04.3", "Анализ исходников"),
            ("SD-OUT-02.B-02", "SD-OUT-02.2", "Контроль без повторного ввода истёкшей строки"),
            ("SD-OPS-06.C-01", "SD-OPS-06.2", "Условия на хосте"),
            ("SD-BUILD-04.B-03", "SD-BUILD-04.3", "Разбор на бумаге")):
        line = matrix.filter(has_text=case).filter(has_text=clause).first
        expect(line).to_contain_text(label)
        expect(line).to_contain_text("Нет наблюдения")
        expect(line).not_to_contain_text("Частичное наблюдение")
    expect(matrix.filter(has_text="SD-SMB-02.B-03").filter(has_text="SD-SMB-02.1").first).not_to_contain_text(
        "Отклонение · FIND-SMB-13")
    for case in ("SD-CSV-04.B-01", "SD-OPS-04.B-02"):
        partial = matrix.filter(has_text=case).first
        expect(partial).to_contain_text("Наблюдение без вердикта")
        expect(partial).not_to_contain_text("Пройдена")
        expect(partial).not_to_contain_text("RESULT-SD-CSV-04.ops-10-integration")
    v.at("SD-SMB-02.B-07", "#content tbody").click()
    summary = get("#summary details").filter(has_text="Пересказ другого протокола")
    summary.locator("summary").click()
    summary.get_by_role("link", name="RESULT-SD-CSV-04.replay").click()
    expect(get("#permalink")).to_have_text("RESULT-SD-CSV-04.replay")
    page.keyboard.press("Escape")
    v.at("SD-SMB-01.A-08", "#content tbody").click()
    context = get("#summary details").filter(has_text="Разбор тестов")
    context.locator("summary").click()
    expect(context).to_contain_text("проверки длительности")
    expect(get("#summary")).to_contain_text("Нет данных о запуске")
    page.keyboard.press("Escape")
    for case, clause in (("SD-SMB-01.B-06", "SD-SMB-01.7"), ("SD-SMB-03.B-05", "SD-SMB-03.4"),
                         ("SD-SMB-03.B-04", "SD-SMB-03.7"), ("SD-SMB-02.B-03", "SD-SMB-02.3"),
                         ("SD-DOC-01.B-01", "SD-DOC-01.1"), ("SD-OPS-03.B-02", "SD-OPS-03.2"),
                         ("SD-BUILD-02.C-01", "SD-BUILD-02.3"), ("SD-OUT-02.B-02", "SD-OUT-02.2")):
        expect(matrix.filter(has_text=case).filter(has_text=clause).first).to_contain_text("Нет наблюдения")
    v.at("SD-STATE-04.2", "#content tbody").click()
    expect(get("#summary")).to_contain_text("Наблюдение без вердикта")
    expect(get("#summary")).not_to_contain_text("SD-STATE-04.B-01")
    preview = get("#summary details").filter(has_text="RESULT-SD-DOC-05.preview")
    preview.locator("summary").click()
    expect(preview).to_contain_text("Строки перешли в историю")
    expect(preview).not_to_contain_text("FIND-DOC-53")
    cutoff = get("#summary details").filter(has_text="RESULT-SD-STATE-04.residual")
    cutoff.locator("summary").click()
    expect(cutoff).to_contain_text("исходная граница")
    v.at("REVIEW-SD-STATE-04", "#summary").click()
    expect(get("#permalink")).to_have_text("REVIEW-SD-STATE-04")
    expect(get("#raw")).to_contain_text("исходная граница")
    page.keyboard.press("Escape")
    get("#analysis-module").select_option(label="adapter-transport-smb")
    get("#analysis-gap").select_option("applicability")
    verify(get("#content tbody tr").count() > 0)
    v.capture("matrix")
    get("#content tbody a").first.click()
    page.keyboard.press("Escape")
    expect(get("#analysis-gap")).to_have_value("applicability")
    get('a[href="#analytics/gaps"]').last.click()
    get("#analysis-gap").select_option("riskClause")
    expect(get(".analytics-table")).to_contain_text("Нет прямой ссылки на пункт")
    verify(v.evaluate("""() => {
      const expected = group('Risk').filter(risk => !risk.accepted && ![...risk.links, ...risk.incoming]
        .some(edge => ['matrix', 'requirement'].includes(edge.kind) && lookup(edge.target).kind === 'Requirement'));
      const actual = [...byId('content').querySelectorAll('tbody tr')].map(tr => tr.cells[0].textContent);
      return ['RISK-SMB-05','RISK-SMB-06'].every(key => actual.includes(key)) &&
        new Set(actual).size === actual.length && actual.length === expected.length &&
        expected.every(risk => actual.includes(risk.id));
    }"""))
    get("#analysis-gap").select_option("assetModule")
    expect(get(".analytics-table")).to_contain_text("ASSET-OUT-41")
    verify(v.evaluate("""() => {
      const expected = group("Asset").filter(row => !related(row, "Module").length);
      const actual = [...byId("content").querySelectorAll("tbody tr")].map(tr => lookup(tr.cells[0].textContent));
      return expected.length === actual.length && expected.every(item => actual.includes(item));
    }"""))
    get("#analysis-gap").select_option("clause")
    verify(not v.evaluate("gaps.get(lookup('OPS-10')).has('clause')"))
    expect(get(".analytics-table")).not_to_contain_text("OPS-10")
    v.capture("gaps")
    v.visit("checks")
    get("#checks-result").select_option("PASS")
    expect(get(".analytics-table")).to_contain_text("Пройдена")
    expect(get(".analytics-table")).to_contain_text("Только упомянуты")
    expect(get(".analytics-table")).to_contain_text("Свидетельство · f26846ffd3")
    runs = get(".analytics-table tbody tr").filter(has_text="SD-CSV-04.B-03")
    expect(runs).to_have_count(2)
    expect(runs.first).to_contain_text("После интеграции")
    expect(runs.first).to_contain_text("Свидетельство · f26846ffd3")
    expect(runs.last).to_contain_text("Локальная проверка")
    expect(runs.last).to_contain_text("База · d8f5b29e")
    expect(runs.last).not_to_contain_text("Свидетельство ·")
    get("#checks-mode").select_option("reviews")
    reviews = get(".analytics-table tbody tr")
    expect(reviews.filter(has_text="Решение · 440b1d51").filter(has_text="База · 398bdba1")).to_have_count(1)
    expect(reviews.filter(has_text="Разбор без исполнения случая")).to_have_count(6)
    get("#checks-mode").select_option("observations")
    get("#checks-result").select_option("FAIL")
    expect(get(".analytics-table")).to_contain_text("Не пройдена")
    expect(get(".analytics-table")).to_contain_text("База · 440b1d51")
    expect(get(".analytics-table")).not_to_contain_text("Свидетельство · 440b1d51")
    v.capture("checks")
    protocol = get(".analytics-table tbody tr").filter(has_text="RESULT-SD-OPS-05.outputs")
    expect(protocol).to_have_count(1)
    expect(protocol).to_contain_text("SD-OPS-05.1")
    expect(protocol).not_to_contain_text("SD-OPS-05.B-")
    for number in (2, 3):
        get("#checks-query").fill(f"SD-OPS-05.{number}")
        expect(protocol).to_have_count(0)
        get("#checks-result").select_option("OBSERVED")
        expect(protocol).to_have_count(1)
        expect(protocol).to_contain_text(f"SD-OPS-05.B-0{number}")
        expect(protocol).to_contain_text("Частичное наблюдение")
        expect(protocol).not_to_contain_text("FIND-OPS-54")
        get("#checks-result").select_option("FAIL")
    get("#checks-result").select_option("OBSERVED")
    get("#checks-query").fill("SD-STATE-04.B-02")
    line = get(".analytics-table tbody tr")
    expect(line).to_have_count(2)
    for result in ("DOC-05.preview", "STATE-04.residual"):
        entry = line.filter(has_text="RESULT-SD-" + result)
        expect(entry).to_contain_text("SD-STATE-04.2")
        expect(entry).not_to_contain_text("SD-STATE-04.1")
    for query, source, expected, excluded in (
            ("Поставок и квитанций импорта нет", "CSV-02.g03", "CSV-02.C-01", "CSV-02.B-03"),
            ("identical bytes", "CSV-02.g03", "CSV-02.C-01", "OUT-01.B-02"),
            ("fill-missing", "CSV-03.residual", "CSV-03.B-01", "CSV-03.B-02"),
            ("Тесты компилятора", "CSV-03.residual", "CSV-03.B-01", "CSV-03.B-02"),
            ("Trusted Time 0.3.0", "BUILD-05.residual", "BUILD-05.C-01", "BUILD-05.B-01"),
            ("без повторной загрузки", "BUILD-05.g09", "BUILD-05.B-02", "BUILD-05.B-01"),
            ("foreign or changed inputs", "BUILD-05.g09", "BUILD-05.B-01", "BUILD-05.B-02"),
            ("2, 0, 0 и 1", "CSV-03.residual", "CSV-03.B-01", "CSV-03.B-02"),
            ("Recovery of one delivery", "CSV-03.residual", "CSV-03.B-02", "CSV-03.B-01"),
            ("голову очереди", "DOC-03.disposition", "DOC-03.B-03", "DOC-01.B-02"),
            ("one omitted digest", "BUILD-03.refresh", "BUILD-03.B-01", "BUILD-03.B-02"),
            ("Синтетический ключ", "BUILD-03.refresh", "BUILD-03.B-02", "BUILD-03.B-01"),
            ("in-memory transport", "LIB-01.restart", "STATE-06.B-01", "STATE-06.B-02"),
            ("шесть таблиц", "CSV-04.ops-10-verification", "CSV-04.B-01", "OPS-04.B-02"),
            ("aggregate DOWN", "CSV-04.ops-10-verification", "OPS-04.B-02", "CSV-04.B-01"),
            ("completed five artifacts", "DOC-01.residual", "DOC-01.B-03", "DOC-05.B-03"),
            ("duplicate headers", "CSV-02.local", "CSV-02.B-01", "CSV-02.B-02"),
            ("short input", "CSV-02.preview", "CSV-02.B-02", "CSV-02.B-01"),
            ("added write permissions", "BUILD-02.residual", "BUILD-02.B-01", "BUILD-02.B-02"),
            ("all seven annotated", "BUILD-05.g09", "BUILD-05.C-01", "BUILD-05.B-02")):
        get("#checks-query").fill(query)
        selected = line.filter(has_text="RESULT-SD-" + source)
        expect(selected.filter(has_text="SD-" + expected)).to_have_count(1)
        expect(selected.filter(has_text="SD-" + excluded)).to_have_count(0)
    get("#checks-query").fill("SD-CSV-04.B-02")
    replay = line.filter(has_text="RESULT-SD-CSV-04.replay")
    expect(replay).to_have_count(1)
    expect(replay).to_contain_text("Наблюдение без вердикта")
    for finding in ("FIND-SMB-04", "FIND-CSV-42"):
        expect(replay.get_by_role("link", name=finding, exact=True)).to_be_visible()
    get("#checks-query").fill("SD-BUILD-05.B-02")
    summary = line.filter(has_text="RESULT-SD-BUILD-05.residual")
    expect(summary).to_contain_text("Тот же опыт")
    expect(summary.get_by_role("link", name="RESULT-SD-BUILD-05.g09")).to_be_visible()
    expect(summary).not_to_contain_text("SD-BUILD-05.B-01")
    get("#checks-query").fill("SD-DOC-01.B-03")
    expect(line).to_have_count(3)
    for result in ("DOC-01.residual", "STATE-01.local"):
        expect(line.filter(has_text="RESULT-SD-" + result)).to_contain_text("2026-12-14")
    expect(line.last).to_contain_text("RESULT-SD-STATE-02.g01")
    expect(line.last).to_contain_text("2026-12-13")
    get("#checks-query").fill("SD-BUILD-02.C-01")
    expect(line).to_have_count(2)
    for item in ("g09", "residual"):
        expect(line.filter(has_text="RESULT-SD-BUILD-02." + item)).to_contain_text("Без привязки к пункту")
    get("#checks-query").fill("SD-SMB-02.B-05")
    expect(line.filter(has_text="RESULT-SD-STATE-05.replay")).to_contain_text("SD-SMB-02.7")
    get("#checks-result").select_option("FAIL")
    expect(line).to_have_count(0)
    get("#checks-query").fill("SD-STATE-05.B-03")
    expect(line).to_have_count(1)
    expect(line).to_contain_text("Не пройдена")
    expect(line).not_to_contain_text("SD-SMB-02")
    get("#checks-result").select_option("OBSERVED")
    for case, finding in (("OPS-04.B-02", "FIND-OPS-42"), ("DOC-05.B-03", "FIND-DOC-53"),
                          ("DOC-03.B-03", "FIND-DOC-33"), ("DOC-02.B-02", "FIND-DOC-22")):
        get("#checks-query").fill("SD-" + case)
        expect(line.get_by_text(finding, exact=True).first).to_be_visible()
    # Search in the reverse direction, including the clause-only finding.
    for finding, observed, unrelated in [
            ("FIND-OPS-54", "OPS-05.B-01", ("OPS-05.B-02", "OPS-05.B-03")),
            ("FIND-DOC-33", "DOC-03.B-03", ("DOC-01.B-02",)),
            ("FIND-OPS-71", "OPS-07.B-02", ("OPS-07.B-01", "OPS-07.C-01")),
            ("FIND-OPS-72", "OPS-07.B-01", ("OPS-07.B-02", "OPS-07.C-01")),
            ("FIND-DOC-53", "DOC-05.B-03", ("DOC-01.B-01", "STATE-04.B-02"))]:
        get("#checks-query").fill(finding)
        matched = line.filter(has_text="SD-" + observed)
        expect(matched.get_by_role("link", name=finding, exact=True)).to_be_visible()
        for other in unrelated:
            expect(line.filter(has_text="SD-" + other)).to_have_count(0)
    get("#checks-query").fill("")
    get("#checks-result").select_option("UNKNOWN")
    get("#checks-mode").select_option("plan")
    expect(get(".analytics-table")).to_contain_text("Нет данных о запуске")
    get("#checks-result").select_option("PASS")
    successful = get(".analytics-table tbody tr").filter(has_text="SD-CSV-04.B-03")
    expect(successful).to_contain_text("Пройдена")
    expect(successful).to_contain_text("Другая ревизия")
    get("#checks-result").select_option("OBSERVED")
    get("#theme").click()
    get("#checks-query").fill("SD-OPS-05.B-02")
    v.capture("dark")
    get("#theme").click()


def file_contents(body):
    return dict(name="sample.html", mimeType="text/html", buffer=body)


def compare_supplements(v):
    """Check dates, independent proposals and evidence on synthetic data."""
    from test_assurance import owner_comparison, owner_snapshot

    def events(day):
        return [dict(date=day, actor="Author", event="observe", reason="Follow-up")] if day else []

    earlier, later = "2026-12-10", "2026-12-19"
    for primary, other, expected in [(earlier, later, ["Owner"]), (later, earlier, ["Project"]),
                                     (later, later, ["Project", "Owner"]), (None, later, ["Owner"]),
                                     (later, None, ["Project"]), (None, None, [])]:
        row, = owner_snapshot(True, title="Owner", project_history=events(primary), history=events(other))["rows"]
        row["title"] = "Project"
        verify(v.evaluate("""([row, expected]) => {
          evidence(row);
          const dateOf = id => byId(id).querySelectorAll('dd')[1].textContent;
          const labelOf = id => byId(id).querySelectorAll('dt')[1].textContent;
          const latest = recentActivity(row);
          return dateOf("proof-meta") === (row.date || "Нет данных") &&
            dateOf("dossier-meta") === (row.dossier.date || "Нет данных") &&
            (!row.date || labelOf("proof-meta") === "Дата по истории") &&
            (!row.dossier.date || labelOf("dossier-meta") === "Дата по истории") &&
            latest.sources.map(entry => entry.title).join() === expected.join();
        }""", [row, expected]))
    for text in ("", "Public evidence"):
        verify(v.evaluate("""packets => {
          const [base, target] = packets.map(validatePacket);
          return [[base, target], [target, base]].every(([first, last]) => {
            const [change] = computeChanges(first, last).changes;
            return change.fields.includes("definition") && !change.fields.includes("hasEvidence");
          });
        }""", [owner_comparison(added, text) for added in (False, True)]))
    verify(v.evaluate("""packets => {
      const [old, revised, changed, owner] = packets.map(validatePacket);
      const fields = other => computeChanges(old, other).changes[0].fields;
      const subject = old.index.get('DEMO-77');
      return !subject.date && subject.eventDate === '2026-12-10' && subject.ownerEventDate === '2026-12-19' &&
        fields(revised).join() === 'date' && fields(changed).join() === 'eventDate' &&
        fields(owner).join() === 'ownerEventDate';
    }""", [owner_comparison(True, project_history=events(main), history=events(extra), record_date=record)
           for main, extra, record in ((earlier, later, None), (earlier, later, earlier),
                                      (later, later, None), (earlier, earlier, None))]))
    verify(v.evaluate("""packets => {
      const [original, revised, changed, removed] = packets.map(validatePacket);
      const fields = other => computeChanges(original, other).changes[0].fields;
      return fields(revised).join() === "proposedPriority" &&
        fields(changed).join() === "ownerProposedPriority" &&
        fields(removed).includes("ownerProposedPriority") && !fields(removed).includes("proposedPriority") &&
        packets.every(packet => packet[7][0][5] === "P2");
    }""", [owner_comparison(True, proposal="P1", proposedPriority="P0"),
           owner_comparison(True, proposal="P3", proposedPriority="P0"),
           owner_comparison(True, proposal="P1", proposedPriority="P3"),
           owner_comparison(False, proposal="P1")]))


def comparison_dates(v):
    """A record edit and an observation edit must not impersonate one another."""
    verify(v.evaluate("""() => {
      const data = JSON.parse(byId('comparison').textContent);
      const id = 'SD-CSV-04.3';
      const clause = present.index.get(id);
      const unknown = present.index.get('SD-STATE-05.1');
      if (clause.date !== '2026-12-14' || clause.resultDate !== '2026-12-20' ||
          unknown.date !== '2026-12-14' || unknown.resultDate || unknown.confirmed) return false;
      data[7].find(row => row[0] === id)[20] = '2026-12-15';
      const changed = validatePacket(data);
      for (const [left, right] of [[present, changed], [changed, present]]) {
        const {changes} = computeChanges(left, right);
        if (changes.length !== 1 || changes[0].fields.join() !== 'date' || changes[0].regression) return false;
        const box = document.createElement('div');
        diffTable(changes, left, right, box, 1);
        const row = box.querySelector('tbody tr');
        if (row.cells[2].textContent !== 'Дата записи' || row.cells[3].textContent !== left.index.get(id).date ||
            row.cells[4].textContent !== right.index.get(id).date) return false;
        const fields = row.querySelector('details dl').textContent;
        if (!fields.includes('Дата записи2026-12-15') || !fields.includes('Дата результата2026-12-20')) return false;
      }
      return true;
    }"""))


def comparison_origins(v):
    """A changed baseline cannot supply a missing result or replace an explicit one."""
    verify(v.evaluate("""() => {
      const data = JSON.parse(byId('comparison').textContent);
      const draft = present.index.get('SD-SMB-01.1');
      const checked = present.index.get('SD-CSV-04.3');
      const event = present.index.get('TOOL-8');
      if (!draft.baseline || draft.resultVersion || draft.evidenceAt || draft.latest.length ||
          checked.baseline !== '440b1d51' || checked.resultVersion !== 'f26846ffd3fac116cf7891510f154365dd2c7188' ||
          present.index.get('SD-OUT-03.2').resultVersion || event.eventDate !== '2026-12-02' ||
          event.date || event.resultDate) return false;
      for (const row of present.index.values()) {
        const proof = row.latest.length === 1 && present.index.get(row.latest[0]);
        if (row.resultVersion !== (proof ? proof.evidenceAt : '')) return false;
      }
      for (const [id, field, value] of [[draft.id, 19, draft.baseline], [draft.id, 38, 'bad'],
        [checked.id, 19, ''], [checked.id, 19, checked.baseline], [checked.id, 19, draft.baseline],
        [checked.id, 13, checked.resultVersion], [checked.latest[0], 19, checked.resultVersion],
        ['SD-CSV-04.B-03', 38, checked.baseline]]) {
        const invalid = structuredClone(data);
        invalid[7].find(row => row[0] === id)[field] = value;
        try { validatePacket(invalid); return false; } catch {}
      }
      for (const subject of [draft, checked]) {
        const changed = structuredClone(data);
        changed[7].find(row => row[0] === subject.id)[38] = 'abcd1234';
        const edited = validatePacket(changed);
        for (const [left, right] of [[present, edited], [edited, present]]) {
          const {changes} = computeChanges(left, right);
          if (changes.length !== 1 || changes[0].fields.join() !== 'baseline' || changes[0].regression) return false;
          const box = document.createElement('div');
          diffTable(changes, left, right, box, 1);
          const row = box.querySelector('tbody tr');
          if (row.cells[2].textContent !== 'Базовая версия в тексте' ||
              row.cells[3].textContent !== left.index.get(subject.id).baseline ||
              row.cells[4].textContent !== right.index.get(subject.id).baseline) return false;
          const details = row.querySelector('details dl').textContent;
          if (!details.includes('Базовая версия в текстеabcd1234') ||
              details.includes('Ревизия результата') !== Boolean(subject.resultVersion)) return false;
        }
      }
      return true;
    }"""))


def compare_plan_pairs(v, docs):
    """Keep both ends of a primary plan link. Add only a dated teaching run."""
    import assurance
    import portal
    from test_plan_scope import paired_samples

    def packet(pair, target):
        project = ("2" if target else "1") * 40
        date = "2026-12-30" if target else "2026-12-29"
        subject, case = pair
        proof = dict(id="RESULT-SAMPLE", title="Учебный результат", kind="Evidence",
                     status="Case review", source="docs/example.md", body="Synthetic run",
                     checkedCase=case["id"], checkedRequirement=subject["id"], scope="Synthetic scope",
                     links=[dict(kind="checked clause", target=subject["id"])],
                     date=date, evidenceAt=project, evidence="Synthetic run", outcome="FAIL" if target else "PASS")
        rows = [dict(subject, links=[dict(kind="planned case", target=case["id"])],
                     applicability="applicable", requiredChecks=[case["id"]]),
                dict(case, links=[dict(kind="observation", target=proof["id"])]), proof]
        for row in rows:
            row["confirmation"] = portal.confirmation(row, project)
        assurance.annotate(rows, project, date)
        return assurance.comparison(dict(rows=rows, count=len(rows), date=date, project=project, revision=project,
                                         audience="private" if v.private else "public"))

    for phrase, before, after, comparable in paired_samples(docs):
        if not v.evaluate("""([a, b, same, id]) => {
          const base = validatePacket(a), target = validatePacket(b);
          for (const [left, right, forward] of [[base, target, true], [target, base, false]]) {
            const result = computeChanges(left, right);
            const check = result.changes.find(x => x.before?.id === id);
            if (result.sameDenominator !== same || check?.regression !== (same && forward) ||
                check.worse.length !== Number(same && forward) || check.incompatible.length !== Number(!same) ||
                (!same && !check.incompatible[0].reason.includes("определение"))) return false;
          }
          return true;
        }""", [packet(before, False), packet(after, True), comparable, before[1]["id"]]):
            raise ValueError(f"Check comparison of {before[0]['id']} / {before[1]['id']} for {phrase}")


def compare_basis(v):
    """Parse real Markdown conditions, then supply paired synthetic run evidence."""
    import assurance
    import portal
    from test_browser import example
    from test_catalog import basis_samples, plan_samples, scope_samples
    from test_plan_scope import commentary_samples, referenced_samples, trace_samples

    project = v.evaluate("snapshot.project")
    docs = portal.snapshot(portal.PROJECT, project, portal.public_sources())
    compare_plan_pairs(v, docs)

    def packet(target, *definitions):
        data = example(target)
        data["example"] = False
        data["audience"] = "private" if v.private else "public"
        if target:
            # Keep the applicable set constant while exercising the rename.
            data["rows"] = [row for row in data["rows"] if row["id"] not in
                            {"THR-NEW", "REQ-EXTRA", "CASE-NEW", "RESULT-NEW"}]
            data["count"] = len(data["rows"])
        for definition in definitions:
            subject = next(row for row in data["rows"] if row["kind"] == definition["kind"])
            subject.update({k: definition[k] for k in ("baseline", "profile", "profileSource", "operationScope",
                                                       "implementationNote", "body", "conditionText")
                            if k in definition})
        return assurance.comparison(data)

    def scenario_pairs():
        for changed, control in referenced_samples(docs):
            yield changed, False
            yield control, True
        for before, after, targets in commentary_samples(docs):
            for case in targets:
                yield (before[case], after[case]), True

    for (before, after), comparable in scenario_pairs():
        verify(v.evaluate("""([a, b, same]) => {
          const base = validatePacket(a), target = validatePacket(b);
          for (const [left, right, forward] of [[base, target, true], [target, base, false]]) {
            const result = computeChanges(left, right);
            const check = result.changes.find(x => x.before?.id === 'CASE-READ');
            if (result.sameDenominator !== same || check?.regression !== (same && forward) ||
                check.fields.includes("definition") === same ||
                (same ? check.incompatible.length :
                  !check.incompatible.some(x => x.reason.includes("определение")))) return false;
          }
          return true;
        }""", [packet(False, before), packet(True, after), comparable]))
    before_access, after_access = scope_samples(docs)
    for before, after in trace_samples(docs):
        verify(v.evaluate("""([a, b]) => {
          const base = validatePacket(a), target = validatePacket(b);
          const result = computeChanges(base, target);
          const fields = result.changes.find(x => x.before?.id === 'REQ-OLD').fields;
          return result.sameDenominator && fields.includes("implementationMap") && !fields.includes("definition") &&
            result.changes.filter(x => x.regression).map(x => x.before.id).join() === "CASE-READ" &&
            !computeChanges(target, base).changes.some(x => x.regression);
        }""", [packet(False, before), packet(True, after)]))
    for before, after in plan_samples(docs):
        verify(v.evaluate("""([a, b]) => {
          const base = validatePacket(a), target = validatePacket(b);
          const {changes, sameDenominator} = computeChanges(base, target);
          const check = changes.find(x => x.before?.id === 'CASE-READ');
          const clause = changes.find(x => x.before?.id === 'REQ-OLD');
          return !sameDenominator && !changes.some(x => x.regression) &&
            check?.fields.includes("definition") && clause?.fields.includes("definition") &&
            check.incompatible.some(x => x.reason.includes("определение"));
        }""", [packet(False, *before), packet(True, *after)]))
    for key in ("SD-CSV-04.1", "SD-CSV-04.B-01"):
        verify(v.evaluate("""([a, b]) => {
          const base = validatePacket(a), target = validatePacket(b);
          const {changes, sameDenominator} = computeChanges(base, target);
          const check = changes.find(x => x.before?.id === 'CASE-READ');
          return !sameDenominator && !changes.some(x => x.regression) &&
            check?.incompatible?.some(x => x.reason.includes("граница операции"));
        }""", [packet(False, before_access[key]), packet(True, after_access[key])]))

    for _, (before, revised, moved, first, second) in basis_samples(docs):
        for left, right, comparable in [(before, revised, True), (before, moved, False), (first, second, False)]:
            verify(v.evaluate("""([a, b, comparable]) => {
              const base = validatePacket(a), target = validatePacket(b);
              const result = computeChanges(base, target);
              const reverse = computeChanges(target, base);
              if (result.sameDenominator !== comparable || reverse.sameDenominator !== comparable ||
                  reverse.changes.some(change => change.regression)) return false;
              const selected = result.changes.filter(x => x.regression);
              if (selected.length !== Number(comparable)) return false;
              const check = result.changes.find(x => x.before?.id === 'CASE-READ');
              const clause = result.changes.find(x => x.before?.id === 'REQ-OLD');
              if (!check || clause?.after?.id !== 'REQ-NEW') return false;
              const box = document.createElement('div');
              diffTable([check, clause], base, target, box, 2);
              const visible = box.textContent;
              if (comparable) return selected[0] === check && check.worse.length === 1 &&
                visible.includes('Регрессия') && visible.includes('Базовая версия в тексте') &&
                !visible.includes('Несопоставимы') && !clause.fields.includes('definition');
              return visible.includes('Несопоставимы · изменился профиль') && visible.includes('Условия профиля') &&
                !visible.includes('Регрессия') && reverse.changes.some(x => x.incompatible?.length);
            }""", [packet(False, left), packet(True, right), comparable]))


def compare_identifiers(v):
    """The same accepted, rejected and colliding strings as the producer tests."""
    import assurance
    from test_identifiers import COLLISIONS, INVALID, VALID, snapshot

    data = snapshot()
    data["audience"] = "private" if v.private else "public"
    verify(v.evaluate("""([raw, valid, invalid, collisions]) => {
      const positive = structuredClone(raw);
      positive[7][0][2] = valid;
      const accepted = validatePacket(positive);
      if (!valid.every(name => accepted.names.get(idKey(name)).id === 'DEMO-77')) return false;
      function rejected(data) {
        try { validatePacket(data); return false; } catch { return true; }
      }
      for (const field of [0, 2, 40]) {
        for (const [first, second] of [...invalid.map(id => [id, null]), ...collisions]) {
          const packet = structuredClone(raw);
          packet[7][0][4] = "closed";
          packet[7][0][field] = field ? [first] : first;
          if (second) packet[7][1][2] = [second];
          if (!rejected(packet)) return false;
        }
      }
      for (const [a, b] of collisions) {
        const first = structuredClone(raw), last = structuredClone(raw);
        first[7][0][0] = a;
        last[7][0][2] = [b];
        const change = computeChanges(validatePacket(first), validatePacket(last)).changes;
        if (change.length !== 1 || change[0].category !== "changed") return false;
        last[7][0][4] = "closed";
        last[7][0][2] = [];
        last[7][0][40] = [b];
        const retired = computeChanges(validatePacket(first), validatePacket(last)).changes;
        if (retired.length !== 2 || retired.some(row => row.category === "changed")) return false;
      }
      const wrong = structuredClone(raw);
      wrong[8] = "0.0.0";
      return rejected(wrong);
    }""", [assurance.comparison(data), VALID, INVALID, COLLISIONS]))


def risk_assessments(v):
    v.visit("registry")
    v.tab("Risk")
    for field, value, ids in (
            ("rating", "Critical", ["DOC-04", "OUT-41", "STATE-21"]),
            ("scenario", "High", ["SMB-10", "SMB-20"]),
            ("alternative", "High", ["SMB-03", "SMB-07"]),
            ("ratingBasis", "proposed-rating", ["DOC-01", "DOC-02", "DOC-03", "DOC-04"]),
            ("retained", "Medium", ["SMB-04", "SMB-05", "SMB-16"]),
            ("retained", "High", ["SMB-07", "SMB-09", "SMB-11", "SMB-19", "LIB-41",
                                  "BUILD-11", "BUILD-21", "BUILD-41", "BUILD-51"]),
            ("projectionBasis", "unaccepted", ["SMB-09", "SMB-11"])):
        v.choose(field, value)
        expect(v.get("#results .entry")).to_have_count(len(ids))
        verify(set(v.get("#results .entry").all_text_contents()) == {"RISK-" + key for key in ids})
        if field == "projectionBasis":
            expect(v.get(".col-projection").last).to_contain_text("Остаточный риск не принят")
            v.capture("risks")
        v.reset()
    v.choose("projection", "Medium")
    for key in ("RISK-DOC-03", "RISK-SMB-06"):
        expect(v.at(key)).to_be_visible()
    v.record("RISK-SMB-07")
    expect(v.get("#summary")).to_contain_text("Предварительная оценка")
    expect(v.get("#summary")).to_contain_text("Сохранённый уровень")
    verify(v.evaluate("""() => {
      const raw = JSON.parse(byId("comparison").textContent);
      const original = validatePacket(raw);
      const risk = original.index.get("RISK-SMB-09");
      if (risk.projection !== "High" || risk.retained !== "High" || !risk.provisional ||
          risk.projectionBasis !== "unaccepted") return false;
      const edit = (field, value) => {
        const copy = structuredClone(raw);
        copy[7].find(row => row[0] === risk.id)[packetFields.indexOf(field)] = value;
        return validatePacket(copy);
      };
      for (const [field, value] of [["scenario","High"],["provisional",false],["projection",""],
        ["retained","Critical!"],["projectionBasis","accepted"],["ratingBasis","initial-rating"]]) {
        try { edit(field, value); return false; } catch {}
      }
      const changes = computeChanges(original, edit("retained","Medium")).changes;
      return changes.length === 1 && changes[0].fields.join() === "retained" && !changes[0].regression;
    }"""))


def comparison_observations(v):
    """The selected snapshot, including its missing results, owns the expanded cells."""
    verdicts = {
        "RESULT-SD-CSV-04.status": "Наблюдение без вердикта",
        "SD-CSV-04.B-01": "Наблюдение без вердикта",
        "SD-CSV-04.1": "Наблюдение без вердикта",
        "REVIEW-SD-CSV-04": None,
        "SD-CSV-04.C-01": "Нет данных о запуске",
        "SD-CSV-04.3": "Пройдена",
        "RESULT-SD-OPS-05.outputs": "Не пройдена",
        "RESULT-SD-DOC-04.scope-check": None,
        "SD-DOC-04.B-03": "Нет данных о запуске",
        "SD-SMB-02.B-05": "Наблюдение без вердикта",
        "SD-STATE-05.B-03": "Не пройдена",
        "RESULT-SD-CSV-04.ops-10-verification": "Пройдена",
        "RESULT-SD-CSV-04.ops-10-integration": "Пройдена"
    }
    data = v.evaluate("JSON.parse(byId('comparison').textContent)")
    for fields in data[7]:
        if fields[0] in verdicts:
            fields[3] = "Одна правка · " + fields[3]
    block = json.dumps(data, ensure_ascii=False).replace("<", r"\u003c")
    content = '<script type="application/json" id="comparison">' + block + '</script>'
    picker = v.get("#compare-file")
    picker.set_input_files(file_contents(content.encode()))
    for key, verdict in verdicts.items():
        old = v.get("#differences details.old-row").filter(has=v.get("summary").get_by_text(key, exact=True))
        old.locator("summary").click()
        field = old.locator("dt").get_by_text("Итог", exact=True)
        if verdict:
            expect(field.locator("xpath=following-sibling::dd[1]")).to_have_text(verdict)
        else:
            expect(field).to_have_count(0)
    picker.set_input_files(v.file)
    expect(v.get("#differences")).to_contain_text("Все изменения · 0")
    verify(v.evaluate("""() => {
      if (rows.some(row => outcome(row) !== outcome(present.index.get(row.id)))) return false;
      const source = JSON.parse(byId('comparison').textContent);
      const get = id => source[7].find(row => row[0] === id);
      const local = "RESULT-SD-CSV-04.ops-10-verification", integrated = "RESULT-SD-CSV-04.ops-10-integration";
      const a = present.index.get(local), b = present.index.get(integrated);
      if (a.evidenceAt || a.baseline !== "d8f5b29e" ||
          latestObservations([a, b])[0] !== b || latestObservations([b, a]).length !== 1) return false;
      // Changing only the integration date must not leave the earlier run
      // labelled as the latest result when a later local run also exists.
      for (const [date, valid] of [["2026-12-15", false], ["2026-12-21", true]]) {
        const moved = structuredClone(source);
        for (const item of moved[7]) {
          if (item[0] === integrated) item[20] = date;
          if (item[31].length === 1 && item[31][0] === integrated) item[37] = date;
        }
        try {
          const packet = validatePacket(moved);
          if (!valid || packet.index.get("SD-CSV-04.3").resultDate !== date) return false;
        } catch { if (valid) return false; }
      }
      const withoutOrder = structuredClone(source);
      for (const [id, value] of [[local, "a".repeat(64)], ["SD-CSV-04.3", "invalid"]]) {
        const bad = structuredClone(source);
        bad[7].find(row => row[0] === id)[packetFields.indexOf("implementationMap")] = value;
        try { validatePacket(bad); return false; } catch {}
      }
      const post = withoutOrder[7].find(row => row[0] === integrated);
      post[16] = post[16].filter(([type]) => type !== "integrates");
      try { validatePacket(withoutOrder); return false; } catch {}
      const decision = present.index.get("REVIEW-SD-OPS-04");
      if (decision.baseline !== "398bdba1" || decision.decisionBaseline !== "440b1d51" ||
          decision.decisionDate !== "2026-12-14") return false;
      const joint = "RESULT-SD-SMB-02.residual";
      const observed = packetFields.indexOf("observedPairs");
      const correlated = structuredClone(source);
      const details = correlated[7].find(row => row[0] === joint)[observed];
      const one = details.find(pair => pair[1] === "SD-SMB-02.1");
      const five = details.find(pair => pair[1] === "SD-SMB-02.5");
      if (one[0] !== "SD-SMB-02.B-03" || five[0] !== "SD-SMB-02.B-04") return false;
      [one[0], five[0]] = [five[0], one[0]];
      const reassigned = validatePacket(correlated);
      const changed = computeChanges(present, reassigned).changes.find(change => change.before.id === joint);
      if (changed.fields.join() !== "observedPairs" || changed.regression) return false;
      const delta = document.createElement('div');
      diffTable([changed], present, reassigned, delta, 1);
      if (!delta.textContent.includes("SD-SMB-02.B-03 → SD-SMB-02.1") ||
          !delta.textContent.includes("SD-SMB-02.B-04 → SD-SMB-02.1")) return false;
      for (const invalid of [[one[0], one[1]], [one[0], ""], [one[0], "SD-SMB-02.8"], [one[0], 4], null]) {
        details.push(invalid);
        try { validatePacket(correlated); return false; } catch {}
        details.pop();
      }
      const check = "SD-OPS-05.B-02", clause = "SD-OPS-05.2", proof = "RESULT-SD-OPS-05.outputs";
      const unknown = "Нет данных о запуске", partial = "Наблюдение без вердикта";
      get(check)[16] = get(check)[16].filter(([type]) => type !== "observation");
      try { validatePacket(structuredClone(source)); return false; } catch {}
      get(proof)[16] = get(proof)[16].filter(([type, id]) => type !== "observed clause" || id !== clause);
      try { validatePacket(structuredClone(source)); return false; } catch {}
      get(proof)[observed] = get(proof)[observed].filter(([key]) => key !== check);
      const missing = validatePacket(source);
      for (const [left, right, old, next] of [[missing, present, unknown, partial], [present, missing, partial, unknown]]) {
        const {changes} = computeChanges(left, right);
        for (const id of [check, clause]) {
          const change = changes.find(item => item.before.id === id);
          if (!change || change.regression || !change.fields.includes("outcome")) return false;
          const box = document.createElement("div");
          diffTable([change], left, right, box, 1);
          if (![...box.querySelectorAll("tbody tr")].some(row =>
              row.cells[3].textContent === old && row.cells[4].textContent === next)) return false;
        }
      }
      return true;
    }"""))


def compare_pages(v):
    v.visit("analytics/compare")
    picker = v.get("#compare-file")
    result = v.get("#differences")
    picker.set_input_files(v.file)
    expect(result).to_contain_text("Все изменения · 0")
    comparison_dates(v)
    comparison_origins(v)
    compare_identifiers(v)
    if not v.narrow:
        comparison_observations(v)
        compare_basis(v)
    if v.private:
        compare_supplements(v)
    verify(v.evaluate("""() => {
      const source = JSON.parse(byId('comparison').textContent);
      const key = 'SD-CSV-04.B-03';
      for (const [field, value] of [[11,'FAIL'],[14,'other'],[19,'1'.repeat(40)],
        [20,'2026-02-29'],[29,'current'],[31,[]],[32,'other'],[37,'2026-12-01']]) {
        const data = structuredClone(source);
        data[7].find(row => row[0] === key)[field] = value;
        try { validatePacket(data); return false; } catch {}
      }
      const changed = structuredClone(source);
      const entry = changed[7].find(row => row[0] === key);
      entry[2].push('ÉTAPE', 'a'.repeat(120));
      for (const title of ['x'.repeat(768), '🟢'.repeat(384)]) {
        entry[3] = title;
        if (!validatePacket(changed).names.has('étape')) return false;
        entry[3] += 'x';
        try { validatePacket(changed); return false; } catch {}
      }
      return true;
    }"""))
    verify(v.evaluate("""() => {
      const data = JSON.parse(byId('comparison').textContent);
      for (const fields of data[7].reverse()) {
        fields[2].reverse();
        fields[16].reverse();
        fields[24].reverse();
      }
      return computeChanges(present, validatePacket(data)).changes.length === 0;
    }"""))
    v.get("#target").select_option("loaded")
    expect(v.get("#base")).to_have_value("current")
    picker.set_input_files(file_contents(b"\xff"))
    expect(v.get("#content p[role=status]")).to_contain_text("недоступно")
    expect(result).to_be_empty()
    verify(v.evaluate("imported === null && byId('compare-file').value === ''"))
    # Simulate a delayed callback even when the previous reader was aborted.
    verify(v.evaluate("""() => {
      const Reader = window.FileReader;
      const inputs = [];
      const ok = new TextEncoder().encode(document.documentElement.outerHTML);
      let success = 0, failure = 0;
      const done = () => success++;
      const failed = () => failure++;
      try {
        window.FileReader = class {
          readAsArrayBuffer(file) { inputs.push(this); this.result = file.result; }
          abort() { this.onabort(); }
        };
        const file = {size: ok.byteLength, result: ok.buffer};
        loadComparison(file, done, failed);
        loadComparison({size:fileLimit+1}, done, failed);
        inputs[0].onload();
        if (success || failure !== 1 || imported || inputs.length !== 1) return false;
        loadComparison(file, done, failed);
        inputs[1].onload();
        return success === 1 && failure === 1 && imported?.index.size === rows.length;
      } finally {
        clearImported();
        window.FileReader = Reader;
      }
    }"""))
    picker.set_input_files(v.file)
    expect(result).to_contain_text("Все изменения · 0")
    v.get("#content button").filter(has_text="Очистить сравнение").click()
    expect(result).to_be_empty()


def deleted_selections(v):
    """A live history entry survives deletion. A missing key alone grants no view."""
    page, get = v.page, v.get
    paths = ["menu", "other", "drawer", "missed", "changed", "denied", "visible", "pageshow"]
    for path in paths:
        v.visit("registry")
        v.tab("Asset")
        get("#search").fill("SMB")
        filtered = path in {"other", "missed", "pageshow"}
        if filtered:
            v.choose("module", "adapters/adapter-transport-smb")
        get("#density").click()
        if v.narrow:
            get("#sort-select").select_option("id")
        else:
            get("th.col-id button").click()
        before = get("#results .entry").all_text_contents()
        if filtered:
            verify(0 < len(before) < 17)
        else:
            verify(len(before) == 17 and "ASSET-SMB-01" in before)
        get("#save summary").click()
        get("#save input").fill("X")
        get("#save button").click()
        expect(get("#save [role=status]")).to_contain_text("Сохранено")
        page.keyboard.press("Escape")
        saved = page.url
        verify("saved=" in saved)
        if path == "drawer":
            v.at("ASSET-SMB-01").press("Enter")
            expect(get("#heading")).to_be_focused()
        elif path not in {"visible", "pageshow"}:
            if v.narrow:
                get("#menu").click()
            get('[data-page="home"]').click()
            expect(get("h1").first).to_have_text("Обзор безопасности")
        if path == "menu":
            if v.narrow:
                get("#menu").click()
            get("#pins button").click()
        elif path in {"other", "drawer", "visible"}:
            other = v.context.new_page()
            try:
                other.set_default_timeout(5000)
                other.goto(v.url)
                if v.narrow:
                    other.locator("#menu").click()
                other.locator("#pins button").click()
                expect(get("#pins button")).to_have_count(0)
            finally:
                other.close()
        elif path == "changed":
            v.evaluate("""localStorage.setItem(localStorage.key(0), JSON.stringify(['Y', 'kind=Risk']))""")
        elif path == "denied":
            v.evaluate("""() => {
              window.savedDescriptor = Object.getOwnPropertyDescriptor(window, 'localStorage');
              Object.defineProperty(window, 'localStorage', {get: () => {throw Error('denied')}});
            }""")
        else:
            # Simulate another tab whose storage event never arrived.
            v.evaluate("localStorage.removeItem(localStorage.key(0))")
            if path == "pageshow":
                v.evaluate("dispatchEvent(new PageTransitionEvent('pageshow', {persisted:true}))")
        if path == "drawer":
            verify("saved=" not in get("#back").get_attribute("href"))
            page.keyboard.press("Escape")
            expect(v.at("ASSET-SMB-01")).to_be_focused()
        elif path not in {"visible", "pageshow"}:
            page.go_back()
        expect(get("#search")).to_have_value("SMB")
        expect(get("#density")).to_have_attribute("aria-pressed", "true")
        expect(get("th.col-id")).to_have_attribute("aria-sort", "ascending")
        verify(get("#results .entry").all_text_contents() == before)
        if filtered:
            expect(get("#chips")).to_contain_text("adapter-transport-smb")
            verify(("adapter-transport-smb" in page.url) != v.private)
        if path == "denied":
            v.evaluate("Object.defineProperty(window, 'localStorage', window.savedDescriptor)")
        if path in {"denied", "changed"}:
            verify(v.evaluate("localStorage.length") == 1)
            v.evaluate("localStorage.removeItem(localStorage.key(0))")
        verify(v.evaluate("""() => {
          const text = location.hash + JSON.stringify(history.state);
          return !localStorage.length && !text.includes('saved=') &&
            (restricted ? location.hash.includes('local=') && !text.includes('SMB') : location.hash.includes('q=SMB'));
        }"""))
        if path == "menu":
            page.go_forward()
            expect(get("h1").first).to_have_text("Обзор безопасности")
            page.go_back()
            expect(get("#search")).to_have_value("SMB")
        page.reload()
        if v.private:
            expect(get("h1").first).to_have_text("Адрес недоступен")
        else:
            expect(get("#search")).to_have_value("SMB")
            verify(get("#results .entry").all_text_contents() == before)
            if filtered:
                expect(get("#chips")).to_contain_text("adapter-transport-smb")
        page.goto(saved)
        expect(get("h1").first).to_have_text("Адрес недоступен")


def focus_origin(v):
    """A row, a header link and the same row again are distinct focus targets."""
    page, get = v.page, v.get
    v.visit("registry")
    v.tab("Asset")
    count = get('a[aria-label^="ASSET-SMB-01 · Риски"]').first
    count.press("Enter")
    risk = v.at("RISK-SMB-01")
    origin = get("#content .note a").filter(has_text="ASSET-SMB-01").first
    for target, selected in ((risk, True), (origin, False), (risk, True)):
        target.focus()
        position = v.evaluate("scrollY")
        target.press("Enter")
        expect(get("#heading")).to_be_focused()
        get("#back").focus()
        page.keyboard.press("Shift+Tab")
        verify(v.evaluate("""() => document.activeElement !== byId("back") &&
          byId("detail").contains(document.activeElement)"""))
        page.keyboard.press("Tab")
        expect(get("#back")).to_be_focused()
        page.keyboard.press("Escape")
        expect(get("#detail")).to_be_hidden()
        expect(target).to_be_focused()
        expect(get(".current-row")).to_have_count(int(selected))
        verify(abs(position - v.evaluate("scrollY")) < 3)
    page.go_back()
    expect(count).to_be_focused()


def storage(v):
    v.visit("registry")
    field = v.get("#search")
    # Suppress the notification in the second tab to keep its in-memory copy stale.
    # A subsequent save must still leave the first tab's deletion intact.
    field.fill("VIEW_SAMPLE_X")
    v.get("#save summary").click()
    v.get("#save input").fill("X")
    v.get("#save button").click()
    v.page.keyboard.press("Escape")
    second = v.context.new_page()
    second.set_default_timeout(5000)
    second.add_init_script("addEventListener('storage', e => e.stopImmediatePropagation(), true)")
    try:
        second.goto(v.url + "#registry")
        expect(second.locator("#pins a")).to_have_text("X")
        if v.narrow:
            v.get("#menu").click()
        v.get("#pins button").click()
        if v.narrow:
            v.get("#menu").click()
        second.locator("#search").fill("VIEW_SAMPLE_Y")
        second.locator("#save summary").click()
        second.locator("#save input").fill("Y")
        second.locator("#save button").click()
        second.reload()
        expect(second.locator("#pins a")).to_have_text("Y")
        expect(second.locator("#search")).to_have_value("VIEW_SAMPLE_Y")
        verify(second.evaluate("localStorage.length === 1 && !JSON.stringify(localStorage).includes('VIEW_SAMPLE_X')"))
        if v.narrow:
            second.locator("#menu").click()
        second.locator("#pins button").click()
        expect(v.get("#pins a")).to_have_count(0)
    finally:
        second.close()
    # Pasted tabs must round-trip without disabling other saved lists.
    field.fill("ONE\tTWO")
    v.get("#save summary").click()
    v.get("#save input").fill("Тест\tтабуляции")
    v.get("#save button").click()
    expect(v.get("#save [role=status]")).to_contain_text("Сохранено")
    v.evaluate("localStorage.setItem(storageKey + 'e'.repeat(32), '{')")
    v.page.reload()
    expect(field).to_have_value("ONE TWO")
    if v.narrow:
        v.get("#menu").click()
    expect(v.get("#pins a")).to_have_text("Тест табуляции")
    expect(v.get("#pins small")).to_contain_text("Повреждённая запись")
    v.get("#pins .pin").filter(has_text="Повреждённая запись").locator("button").click()
    verify(v.evaluate("localStorage.length === 1"))
    v.get("#pins button").click()
    verify(v.evaluate("localStorage.length === 0"))
    if v.narrow:
        v.get("#menu").click()
    field.fill("CLOSED_VIEW_SAMPLE_91")
    if v.private:
        verify(v.evaluate("""() => !location.hash.includes("CLOSED_VIEW_SAMPLE_91")
          && !JSON.stringify(history.state).includes("CLOSED_VIEW_SAMPLE_91")
          && !location.hash.includes(snapshot.revision) && !localStorage.length"""))
    # An explicit browser denial must not prevent read-only navigation.
    v.page.add_init_script("""Object.defineProperty(window,'localStorage',{get:()=>{throw Error('denied')}});""")
    v.page.goto(v.url)
    v.page.reload()
    v.get("#content .primary").click()
    v.get("#save summary").click()
    expect(v.get("#save button")).to_be_disabled()
    v.page.keyboard.press("Escape")
    field.fill("К04.2")
    expect(v.get(".entry").first).to_have_text("К04.2")


def appearance(v):
    v.visit("registry")
    v.tab("Requirement")
    for dark in (True, False):
        v.get("#theme").click()
        verify(v.evaluate("document.documentElement.dataset.theme") == ("dark" if dark else "light"))
        if dark:
            v.capture("night")
        # Computed sRGB foreground/background ratios for rendered text.
        verify(v.evaluate("""() => {
          function luminance(rgb) {
            const values = rgb.match(/\\d+/g).slice(0,3).map(Number).map(n => n / 255);
            const [r,g,b] = values.map(v => v <= 0.04045 ? v / 12.92 : ((v+0.055)/1.055)**2.4);
            return .2126*r + .7152*g + .0722*b;
          }
          function contrast(node) {
            const a = luminance(getComputedStyle(node).color);
            let surface = node;
            while (getComputedStyle(surface).backgroundColor === "rgba(0, 0, 0, 0)") surface = surface.parentElement;
            const b = luminance(getComputedStyle(surface).backgroundColor);
            return (Math.max(a,b)+.05) / (Math.min(a,b)+.05);
          }
          const targets = [...document.querySelectorAll('.tab[aria-pressed=true], #content .note, #content .entry, .badge')];
          for (const token of ['PASS','FAIL','High','Draft','open','UNKNOWN']) {
            const sample = tag(token);
            byId('main').append(sample);
            targets.push(sample);
          }
          return targets.every(node => contrast(node) >= 4.5);
        }"""))


def shared_case(browser, folder):
    """A later pass for B cannot hide a failure for A in other views of one case."""
    from test_browser import example
    import portal

    portal.deliver(folder / "shared", portal.render(example(True, shared_failure=True)))
    v = Visit(browser, folder / "shared/index.html", 1440, "public", None)
    v.get('[data-metric="observed"]').click()
    expect(v.at("REQ-IDLE")).to_have_count(0)
    expect(v.at("REQ-SHARED-A")).to_have_count(1)
    expect(v.at("REQ-SHARED-B")).to_have_count(1)
    for key, status, other in (("A", "FAIL", "B"), ("B", "PASS", "A")):
        clause = "REQ-SHARED-" + key
        expected = "Пройдена" if status == "PASS" else "Не пройдена"
        v.visit(clause)
        link = v.get("#connections a.relation").filter(has_text="CASE-SHARED")
        expect(link).to_contain_text(expected)
        v.visit("CASE-SHARED")
        expect(v.at(clause, "#connections")).to_contain_text(expected)
        v.get('#connections .relation-group[data-kind="Requirement"] .see-all').click()
        v.choose("outcome", status)
        expect(v.get("#results .entry")).to_have_text(clause)
        expect(v.get("#results .col-outcome").last).to_contain_text(expected)
        expect(v.get("#results .col-proof a")).to_have_attribute("href", "#RESULT-SHARED-" + key + "/evidence")
        v.visit("RESULT-SHARED-" + key)
        expect(v.at("CASE-SHARED", "#connections")).to_contain_text(expected)
        v.visit("analytics/matrix")
        line = v.get("tbody tr").filter(has_text=clause)
        expect(line).to_contain_text(expected)
        expect(line).not_to_contain_text("RESULT-SHARED-" + other)
        v.visit("checks")
        v.get("#checks-mode").select_option("plan")
        v.get("#checks-query").fill(clause)
        v.get("#checks-result").select_option(status)
        expect(v.get("tbody tr")).to_have_count(1)
        expect(v.get("tbody")).to_contain_text(expected)
        expect(v.get("tbody")).to_contain_text("RESULT-SHARED-" + key)
        expect(v.get("tbody")).not_to_contain_text("RESULT-SHARED-" + other)
        v.get("#checks-result").select_option("FAIL" if status == "PASS" else "PASS")
        expect(v.get("tbody")).to_have_count(0)
    v.finish()


def exercise_examples(browser, folder):
    shared_case(browser, folder)
    v = Visit(browser, folder / "target/index.html", 1440, "public", None)
    for alias in ("STRASSE", "ς", "étape", "л-004", "ё-42", "е-42"):
        target = "REQ-NA" if alias == "е-42" else "FIND-DEMO"
        v.visit(alias)
        expect(v.get("#permalink")).to_have_text(target)
        v.visit("registry")
        v.get("#search").fill(alias)
        expect(v.get(".entry").first).to_have_text(target)
    v.get("#reset").click()
    v.tab("Asset")
    first = v.at("ASSET-A").locator("xpath=../..")
    expect(first.locator(".col-threats a")).to_have_text("2")
    expect(first.locator(".col-risks a")).to_have_text("1")
    first.locator(".col-risks a").click()
    expect(v.get("#results .entry")).to_have_text("RISK-ACCEPTED")
    verify(v.evaluate("""() => {
      const assets = related(lookup('RISK-MISSING'), 'Asset');
      return assets.length === 1 && assets[0].id === 'ASSET-B' &&
        traceLines().filter(line => line.risk?.id === 'RISK-ACCEPTED').length === 2;
    }"""))
    v.visit("analytics/matrix")
    for key, other in (("A", "B"), ("B", "A")):
        line = v.get(".analytics-table tbody tr").filter(has_text="REQ-SHARED-" + key)
        expect(line).to_contain_text("Пройдена")
        expect(line).to_contain_text("RESULT-SHARED-" + key)
        expect(line).not_to_contain_text("RESULT-SHARED-" + other)
    verify(v.evaluate("""() => {
      const reasons = id => gaps.get(lookup(id));
      return reasons('REQ-EX').size === 0 && !lookup('REQ-EX').confirmed &&
        !reasons('REQ-IDLE').has('plan') && reasons('REQ-IDLE').has('proof') &&
        reasons('REQ-MISSING').has('plan') && !reasons('REQ-NA').size &&
        reasons('RISK-MISSING').has('treatment') && reasons('RISK-MISSING').has('riskClause') &&
        !reasons('RISK-ACCEPTED').size &&
        reasons('FIND-DEMO').has('unresolved') && reasons('THR-NEW').has('risk') &&
        reasons('ASSET-EMPTY').has('threat') && reasons('RESULT-EXPIRY').has('stale') &&
        outcome(lookup('REQ-NEW')) === 'FAIL' && lookup('REQ-NEW').resultConfirmation === 'current';
    }"""))
    v.visit("checks")
    for token, label in (("PASS", "Пройдена"), ("FAIL", "Не пройдена"), ("ERROR", "Ошибка выполнения"),
                         ("NOT_RUN", "Не выполнялась")):
        v.get("#checks-result").select_option(token)
        expect(v.get("tbody")).to_contain_text(label)
    v.visit("analytics/compare")
    picker = v.get("#compare-file")
    picker.set_input_files(folder / "base/index.html")
    for key in ("threat", "finding", "requirement", "closed", "removed", "renamed", "regression"):
        count = "0" if key in ("removed", "finding") else "1"
        expect(v.get(f'#differences button[value="{key}"] strong')).to_have_text(count)
    expect(v.get("#differences")).to_contain_text("Изменились состав")
    verify(v.evaluate("""() => {
      const finding = imported.index.get("FIND-DEMO");
      if (finding.priority !== "P2" || finding.proposedPriority !== "P1") return false;
      const smaller = JSON.parse(byId('comparison').textContent);
      smaller[7] = smaller[7].filter(line => !['THR-NEW', 'REQ-EXTRA', 'CASE-NEW', 'RESULT-NEW'].includes(line[0]));
      smaller[6] = smaller[7].length;
      const same = validatePacket(smaller);
      const report = computeChanges(imported, same);
      if (!report.sameDenominator || !compareCoverage(imported, same, true).textContent.includes('п. п.')) return false;
      const shared = structuredClone(smaller);
      const clauseA = shared[7].find(row => row[0] === 'REQ-SHARED-A');
      clauseA[11] = 'FAIL';
      clauseA[17] = false;
      shared[7].find(row => row[0] === 'RESULT-SHARED-A')[11] = 'FAIL';
      const rerun = computeChanges(imported, validatePacket(shared)).changes.find(item =>
        item.before?.id === 'CASE-SHARED');
      if (!rerun?.regression || rerun.worse.length !== 1 || rerun.worse[0].right.checkedRequirement !== 'REQ-SHARED-A'
          || rerun.after.outcome !== 'PASS') return false;
      const earlier = structuredClone(smaller);
      earlier[7].splice(2, 1);
      earlier[6]--;
      earlier[7][1][16] = [];
      for (const row of earlier[7].slice(0, 2)) {
        row[11] = 'UNKNOWN'; row[17] = false; row[31] = [];
        for (const key of [19,29,32,37]) row[key] = '';
      }
      if (!computeChanges(validatePacket(earlier), same).sameDenominator) return false;
      function regressions(data) {
        return computeChanges(imported, validatePacket(data)).changes.filter(change => change.regression).length;
      }
      if (regressions(smaller) !== 1) return false;
      const newer = structuredClone(smaller);
      newer[7][0][37] = newer[7][1][37] = newer[7][2][20] = '2026-04-03';
      if (regressions(newer)) return false;
      newer[7][0][20] = newer[7][1][20] = '2026-04-01';
      newer[7][0][37] = newer[7][1][37] = newer[7][2][20] = '';
      if (regressions(newer)) return false;
      for (const [index, field, value] of [[0,18,'c'.repeat(64)],[1,18,'d'.repeat(64)],[1,9,'excluded']]) {
        const other = structuredClone(smaller);
        other[7][index][field] = value;
        if (regressions(other) || computeChanges(imported, validatePacket(other)).sameDenominator) return false;
      }
      const stale = structuredClone(smaller);
      stale[7][0][29] = stale[7][1][29] = stale[7][2][12] = 'stale';
      stale[7][0][19] = stale[7][1][19] = stale[7][2][13] = 'a'.repeat(40);
      return regressions(stale) === 0;
    }"""))
    v.get('#differences button[value="renamed"]').click()
    expect(v.get("#differences tbody")).to_contain_text("REQ-OLD")
    expect(v.get("#differences tbody")).to_contain_text("REQ-NEW")
    v.get('#differences button[value="regression"]').click()
    expect(v.get("#differences tbody")).to_contain_text("CASE-READ")
    expect(v.get("#differences tbody")).to_contain_text("Пройдена")
    expect(v.get("#differences tbody")).to_contain_text("Не пройдена")
    v.get("#base").select_option("current")
    expect(v.get('#differences button[value="regression"] strong')).to_have_text("0")
    expect(v.get('#differences button[value="renamed"] strong')).to_have_text("1")
    packet = v.evaluate("JSON.parse(document.getElementById('comparison').textContent)")

    def block(payload):
        return b'<script type="application/json" id="comparison">' + payload + b'</script>'

    def rejects(raw):
        picker.set_input_files(file_contents(raw))
        expect(v.get("#content p[role=status]")).to_contain_text("недоступно")
        expect(v.get("#differences")).to_be_empty()

    base_file = (folder / "base/index.html").read_bytes()
    raw_base, = re.findall(rb'<script type="application/json" id="comparison">(.*?)</script>', base_file, re.S)
    mixed = json.loads(raw_base)
    next(entry for entry in mixed[7] if entry[0] == "FIND-DEMO")[34] = "P3"
    rejects(block(json.dumps(mixed).encode()))
    for index, value in [(20, "0000-02-01"), (35, "2026-02-29"), (36, "2026-02-28")]:
        dated = json.loads(raw_base)
        next(entry for entry in dated[7] if entry[0] == "FIND-DEMO")[index] = value
        rejects(block(json.dumps(dated).encode()))
    for index, status in [(2, "Design Gate · FAIL"), (2, "Design Gate · NOT VERIFIED"),
                          (2, "Review"), (1, "Check method")]:
        impossible = json.loads(raw_base)
        impossible[7][index][4] = status
        rejects(block(json.dumps(impossible).encode()))
    excluded = json.loads(raw_base)
    excluded[7][1][9] = "excluded"
    rejects(block(json.dumps(excluded).encode()))
    different_plan = json.loads(raw_base)
    different_plan[7][1][14] = "Another scope"
    rejects(block(json.dumps(different_plan).encode()))

    for raw in (b"{}", block(b'{"id":"a","\\u0069d":"b"}'), block(b"[" * 8 + b"]" * 8),
                block(b"[]") * 2, block(b"\xff"), block(b"[" + b"0," * 400000 + b"0]")):
        rejects(raw)
    legacy = deepcopy(packet)
    legacy.pop()
    for entry in legacy[7]:
        del entry[39:]
    rejects(block(json.dumps(legacy).encode()))
    legacy[1] = 3
    rejects(block(json.dumps(legacy).encode()))
    expect(v.get("#content p[role=status]")).to_contain_text("пересобрать")
    for entry in legacy[7]:
        entry.pop()
    legacy[1] = 2
    rejects(block(json.dumps(legacy).encode()))
    expect(v.get("#content p[role=status]")).to_contain_text("пересобрать")
    for entry in legacy[7]:
        entry.pop()
    legacy[1] = 1
    rejects(block(json.dumps(legacy).encode()))
    expect(v.get("#content p[role=status]")).to_contain_text("пересобрать")
    for position, value in [(0, "foreign"), (1, 1), (1, 2), (1, 3), (1, 5), (2, "private"), (3, "aa"),
                            (4, "0" * 40), (5, "2026-02-31"), (6, 1)]:
        altered = deepcopy(packet)
        altered[position] = value
        rejects(block(json.dumps(altered).encode()))
    for index, position, value in [
        (0, 2, ["rEq-NeW"]), (0, 2, ["REQ-IDLE"]), (0, 16, [["planned case", "BROKEN", "project"]]),
        (0, 17, True), (0, 3, "a" * 769), (0, 15, "docs/../other.md"), (0, 16, []),
        (0, 21, "recorded"), (0, 22, "a" * 40), (0, 23, "P1"), (0, 34, "P3"),
        (0, 37, "2026-04-01"), (1, 37, ""), (2, 37, "2026-04-02"),
        (0, 1, "Finding"), (1, 0, "REQ-NEW"), (1, 2, ["REQ-OLD"]), (1, 11, "PASS"),
    ]:
        altered = deepcopy(packet)
        altered[7][index][position] = value
        rejects(block(json.dumps(altered).encode()))
    # Two attempts on the same day do not have a unique latest verdict.
    # The file becomes consistent only after both subjects show that ambiguity.
    tied = deepcopy(packet)
    clause, case, observation = tied[7][:3]
    additional = deepcopy(observation)
    additional[0], additional[11] = "RESULT-TIE", "PASS"
    case[16].append(["observation", additional[0], "project"])
    tied[7].append(additional)
    tied[6] += 1
    rejects(block(json.dumps(tied).encode()))
    for row in (clause, case):
        row[11], row[29], row[32], row[37] = "UNKNOWN", "", "", ""
        row[31].append(additional[0])
    rejects(block(json.dumps(tied).encode()))
    for row in (clause, case):
        row[19] = ""
    picker.set_input_files(file_contents(block(json.dumps(tied).encode())))
    expect(v.get('#differences button[value="regression"] strong')).to_have_text("0")
    # A single old identity cannot be inherited by two new records.
    split = deepcopy(packet)
    split[7][0][2], split[7][3][2] = [], ["REQ-OLD"]
    rejects(block(json.dumps(split).encode()))
    malicious = deepcopy(packet)
    malicious[7][0][3] = "<img src=outside onerror=alert(1)>"
    picker.set_input_files(file_contents(block(json.dumps(malicious).encode())))
    expect(v.get("#differences")).to_contain_text("<img src=outside")
    expect(v.get("img")).to_have_count(0)
    v.finish()
    print("Synthetic examples PASS")

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("index", type=Path)
    parser.add_argument("--audience", choices=["public", "private"], required=True)
    parser.add_argument("--screenshots", type=Path)
    parser.add_argument("--examples", type=Path, help="New directory for two synthetic teaching pages")
    args = parser.parse_args()
    if args.screenshots:
        if args.audience != "public":
            parser.error("Screenshots require a public page")
        args.screenshots.mkdir(mode=0o700)
    if args.examples:
        if args.audience != "public":
            parser.error("Use a separate public test run for synthetic examples")
        from test_browser import examples
        examples(args.examples)
    try:
        with sync_playwright() as pw:
            browser = pw.chromium.launch(args=["--disable-background-networking", "--disable-sync"])
            for width in (1440, 360):
                visit = Visit(browser, args.index, width, args.audience, args.screenshots)
                for check in (dashboard, search_and_filters, save_and_restore, sources_and_history,
                              scoped_search, experiment_search, experiment_filters, context_links,
                              deviation_scope, finding_links, document_findings, reports,
                              risk_assessments, compare_pages, deleted_selections, focus_origin, storage, appearance):
                    print(f"{width} {check.__name__}", flush=True)
                    check(visit)
                visit.finish()
                print(f"Chromium {browser.version} {args.audience} {width} PASS")
            if args.examples:
                exercise_examples(browser, args.examples)
            browser.close()
    except Exception:
        if args.audience == "private":
            sys.exit("Owner page check failed")
        raise


if __name__ == "__main__":
    main()
