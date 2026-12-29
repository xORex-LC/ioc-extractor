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


def reports(v):
    page, get = v.page, v.get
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
    get("#analysis-module").select_option(label="adapter-store-jdbc")
    common = matrix.filter(has_text="SD-CSV-04.C-01")
    expect(common.filter(has_text="SD-CSV-04.1")).to_have_count(0)
    expect(common.filter(has_text="SD-CSV-04.3").first).to_be_visible()
    verify(v.evaluate("""() => {
      const observed = metrics.get('observed').items;
      return observed.includes(lookup('SD-OPS-05.1')) &&
        !observed.includes(lookup('SD-OPS-05.2')) && !observed.includes(lookup('SD-OPS-05.3'));
    }"""))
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
    get("#checks-result").select_option("FAIL")
    expect(get(".analytics-table")).to_contain_text("Не пройдена")
    expect(get(".analytics-table")).to_contain_text("База · 440b1d51")
    expect(get(".analytics-table")).not_to_contain_text("Свидетельство · 440b1d51")
    v.capture("checks")
    get("#checks-result").select_option("UNKNOWN")
    get("#checks-mode").select_option("plan")
    expect(get(".analytics-table")).to_contain_text("Нет данных о запуске")
    get("#checks-result").select_option("PASS")
    successful = get(".analytics-table tbody tr").filter(has_text="SD-CSV-04.B-03")
    expect(successful).to_contain_text("Пройдена")
    expect(successful).to_contain_text("Другая ревизия")
    get("#checks-result").select_option("UNKNOWN")
    get("#theme").click()
    get("#checks-query").fill("SD-DOC-04.B-03")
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


def compare_pages(v):
    v.visit("analytics/compare")
    picker = v.get("#compare-file")
    result = v.get("#differences")
    picker.set_input_files(v.file)
    expect(result).to_contain_text("Все изменения · 0")
    comparison_dates(v)
    comparison_origins(v)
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


def exercise_examples(browser, folder):
    v = Visit(browser, folder / "target/index.html", 1440, "public", None)
    v.get("#content .primary").click()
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
    for entry in legacy[7]:
        entry.pop()
    rejects(block(json.dumps(legacy).encode()))
    legacy[1] = 2
    rejects(block(json.dumps(legacy).encode()))
    expect(v.get("#content p[role=status]")).to_contain_text("пересобрать")
    for entry in legacy[7]:
        entry.pop()
    legacy[1] = 1
    rejects(block(json.dumps(legacy).encode()))
    expect(v.get("#content p[role=status]")).to_contain_text("пересобрать")
    for position, value in [(0, "foreign"), (1, 1), (1, 2), (1, 4), (2, "private"), (3, "aa"),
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
        altered[-1][index][position] = value
        rejects(block(json.dumps(altered).encode()))
    # Two attempts on the same day do not have a unique latest verdict.
    # The file becomes consistent only after both subjects show that ambiguity.
    tied = deepcopy(packet)
    clause, case, observation = tied[-1][:3]
    additional = deepcopy(observation)
    additional[0], additional[11] = "RESULT-TIE", "PASS"
    case[16].append(["observation", additional[0], "project"])
    tied[-1].append(additional)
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
    split[-1][0][2], split[-1][3][2] = [], ["REQ-OLD"]
    rejects(block(json.dumps(split).encode()))
    malicious = deepcopy(packet)
    malicious[-1][0][3] = "<img src=outside onerror=alert(1)>"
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
                for check in (dashboard, search_and_filters, save_and_restore, sources_and_history, reports,
                              compare_pages, storage, appearance):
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
