"use strict";

const byId = id => document.getElementById(id);
const snapshot = JSON.parse(byId("data").textContent);
const {rows, documents} = snapshot;
const kinds = new Map(Object.entries({
  Overview: "Обзор", Asset: "Активы", Boundary: "Границы доверия", Case: "Проверочные случаи",
  Evidence: "Свидетельства", Finding: "Находки", Module: "Модули", Risk: "Риски",
  Requirement: "Требования", Rule: "Правила", Threat: "Угрозы", Objective: "Цели",
  Decision: "Решения", Operation: "Операции"
}));
const relationsRU = new Map(Object.entries({
  basis: "основание правила", boundary: "граница", catalog: "каталог", "check method": "способ проверки",
  clause: "пункт", "commit boundaries": "границы фиксации", "full review": "полный обзор",
  "implementation map": "карта реализации", "limited agreement": "согласованная часть",
  matrix: "матрица", "matrix reference": "упоминание в матрице", module: "модуль", objective: "цель",
  observation: "наблюдение", operation: "операция", "planned case": "план проверки",
  "plan reference": "ссылка из плана",
  "referenced by review": "упоминание в обзоре", requirement: "требование", review: "обзор",
  "review reference": "ссылка в обзоре", "review section": "раздел обзора", scope: "область",
  section: "раздел", verification: "проверка", publicId: "открытая запись",
  refines: "уточнение", partial: "частичное соответствие", depends: "зависимость",
  related: "связь", duplicate: "дубликат"
}));
const confirmations = new Map(Object.entries({
  current: "Ревизия совпадает", stale: "Другая ревизия", draft: "Проект",
  reference: "Справочная запись", recorded: "Сверить основание", unknown: "Нет подтверждения", "not-applicable": "Неприменимо"
}));
const filters = new Map(Object.entries({
  module: "modules", kind: "kind", status: "status", area: "area", library: "libraries",
  operation: "operations", priority: "priority", confirmation: "confirmation",
  applicability: "applicability"
}));
const addresses = new Map();
const pageSize = 100;
let matches = [];
let visible = 0;
let returnTo = null;

function element(tag, text = "", className = "") {
  const part = document.createElement(tag);
  part.textContent = text;
  part.className = className;
  return part;
}

function section(row) {
  return kinds.get(row.kind) ?? row.kind;
}

function confirmation(row) {
  return confirmations.get(row.confirmation) ?? confirmations.get("unknown");
}

function badge(row) {
  const primary = element("span", confirmation(row), "badge " + row.confirmation);
  if (!row.dossier) return primary;
  const pair = element("span", "", "pair");
  pair.append(primary, element("span", "Досье · " + confirmation(row.dossier), "badge " + row.dossier.confirmation));
  return pair;
}

function showFields(container, entries) {
  container.replaceChildren();
  for (const [label, value] of entries) {
    const field = element("div");
    const text = element("dd");
    text.append(value || "Нет данных");
    field.append(element("dt", label), text);
    container.append(field);
  }
}

function normalize(text) {
  return text.normalize("NFC").toLowerCase().replaceAll("ё", "е");
}

function values(row, field) {
  if (field === "confirmation" && row.dossier) return [row.confirmation, row.dossier.confirmation];
  const value = row[field];
  return Array.isArray(value) ? value : value ? [value] : [];
}

function configureFilters() {
  byId("extra").hidden = window.matchMedia("(max-width: 38rem)").matches;
  byId("toggle").onclick = () => {
    byId("extra").hidden = !byId("extra").hidden;
    updateToggle();
  };
  for (const [key, field] of filters) {
    const select = byId(key);
    const labels = key === "kind" ? kinds : key === "confirmation" ? confirmations : new Map();
    const available = new Set(rows.flatMap(row => values(row, field)));
    // Display the shorter module name only when it is unambiguous in this snapshot.
    const shortNames = [...available].map(value => value.split("/").at(-1));
    const label = value => {
      const name = value.split("/").at(-1);
      return key === "module" && shortNames.indexOf(name) === shortNames.lastIndexOf(name)
        ? name : labels.get(value) ?? value;
    };
    const options = [...available].sort((a, b) => label(a).localeCompare(label(b), "ru"));
    for (const value of options) select.add(new Option(label(value), value));
    select.disabled = !available.size;
    if (select.disabled) select.options[0].textContent = "Нет данных";
    select.addEventListener("change", filter);
  }
  for (const kind of ["Module", "Asset", "Threat", "Risk", "Requirement", "Rule", "Evidence", "Finding"]) {
    if (!rows.some(row => row.kind === kind)) continue;
    const button = element("button", kinds.get(kind));
    button.type = "button";
    button.value = kind;
    button.onclick = () => {
      byId("kind").value = byId("kind").value === kind ? "" : kind;
      filter();
      byId("count").focus();
    };
    byId("shortcuts").append(button);
  }
  byId("search").addEventListener("input", filter);
  byId("reset").onclick = () => {
    byId("search").value = "";
    for (const key of filters.keys()) byId(key).value = "";
    filter();
    byId("search").focus();
  };
  byId("skip").onclick = () => byId("count").focus();
  byId("more").onclick = () => {
    const previous = visible;
    appendPage();
    if (previous < visible) byId("results").children[previous + 1].focus();
  };
}

function updateToggle() {
  const active = [...byId("extra").querySelectorAll("select")].filter(select => select.value).length;
  const collapsed = byId("extra").hidden;
  byId("toggle").setAttribute("aria-expanded", String(!collapsed));
  byId("toggle").textContent = "Фильтры" + (active ? " (" + active + ")" : "") + (collapsed ? " ↓" : " ↑");
}

function searchable(row) {
  const history = (row.history ?? []).flatMap(event => Object.values(event));
  return normalize([
    row.id, ...(row.aliases ?? []), row.title, row.body, row.evidence, row.evidenceAt, row.decision,
    row.observation, row.publishedHistory, ...Object.values(row.publicBasis ?? {}), ...Object.values(row.dossier ?? {}),
    row.date, row.baseline, row.profile, row.owner, row.proposedPriority, row.source, row.anchor, row.searchText,
    ...(row.triggers ?? []), ...history, section(row), confirmation(row),
    ...[...filters.values()].flatMap(field => values(row, field))
  ].join("\n"));
}

// Keep filter text in this document's memory only, even when navigating between records.
const index = rows.map(row => ({row, text: searchable(row)}));

function filter() {
  updateToggle();
  const selected = [...filters].map(([key, field]) => [field, byId(key).value])
    .filter(([, value]) => value);
  const query = normalize(byId("search").value.trim());
  for (const button of byId("shortcuts").children) {
    button.setAttribute("aria-pressed", String(byId("kind").value === button.value));
  }
  const words = query.split(/\s+/);
  matches = index.filter(({row, text}) =>
    words.every(word => text.includes(word)) &&
    selected.every(([field, value]) => values(row, field).includes(value))
  ).map(entry => entry.row);
  if (query) {
    const exact = row => [row.id, ...(row.aliases ?? [])].some(id => normalize(id) === query);
    matches.sort((a, b) => Number(exact(b)) - Number(exact(a)));
  }
  visible = 0;
  byId("results").replaceChildren();
  if (!matches.length) {
    byId("results").append(element("p", "Совпадений нет. Измените запрос или сбросьте фильтры.", "empty"));
  } else {
    const labels = element("div", "", "row labels");
    labels.setAttribute("aria-hidden", "true");
    for (const label of ["Запись", "Раздел", "Статус", "Подтверждение"]) {
      labels.append(element("span", label));
    }
    byId("results").append(labels);
  }
  appendPage();
}

function route(row, view = "") {
  return "#" + encodeURIComponent(row.id) + (view && "/" + view);
}

function cell(label, value) {
  const cell = element("span", "", "cell");
  cell.append(element("small", label), value);
  return cell;
}

function result(row) {
  const link = element("a", "", "row");
  link.href = route(row);
  const name = element("span");
  const title = row.title.length > 150 ? row.title.slice(0, 149) + "…" : row.title;
  name.append(element("code", row.id), element("strong", title));
  link.append(name, element("span", section(row)), cell("Статус", row.status),
    cell("Подтверждение", badge(row)));
  link.onclick = () => { returnTo = link; };
  return link;
}

function appendPage() {
  const next = matches.slice(visible, visible + pageSize);
  for (const row of next) byId("results").append(result(row));
  visible += next.length;
  const more = visible < matches.length;
  byId("more").hidden = !more;
  byId("count").textContent = "Найдено " + matches.length + " из " + snapshot.count +
    (more ? " · Показано " + visible : "");
}

function relations(container, edges = []) {
  container.replaceChildren();
  if (!edges.length) container.append(element("p", "Нет указанных связей", "empty"));
  for (const edge of edges) {
    const target = addresses.get(edge.target);
    const link = element("a", "", "relation");
    link.href = route(target);
    const label = edge.kind.startsWith("via ")
      ? "через пункт " + edge.kind.slice(4) : relationsRU.get(edge.kind) ?? edge.kind;
    link.append(element("span", section(target) + " · " + label, "direction"),
      element("strong", target.id + " · " + target.title));
    container.append(link);
  }
}

function historyOf(row) {
  byId("published").hidden = !row.publishedHistory;
  byId("published-history").textContent = row.publishedHistory ?? "";
  byId("events").hidden = !row.history?.length;
  byId("history-title").textContent = row.dossier ? "История досье" : "История";
  const list = byId("history");
  list.replaceChildren();
  for (const event of row.history ?? []) {
    const item = element("li");
    const fields = element("dl");
    const entries = Object.entries(event).map(([name, value]) =>
      [name, typeof value === "string" ? value : JSON.stringify(value)]);
    showFields(fields, entries);
    item.append(fields);
    list.append(item);
  }
}

// Interpret only the layout of well-formed source tables. Every cell, title
// and paragraph remains text. The origin view retains the exact Markdown.
function excerpt(container, text) {
  container.replaceChildren();
  for (const paragraph of text.split(/\n{2,}/)) {
    const lines = paragraph.split("\n");
    const heading = lines.length === 1 && paragraph.match(/^#{1,6} (.+)$/);
    if (heading) {
      container.append(element("h3", heading[1]));
      continue;
    }
    if (lines.length > 2 && lines.every(line => line.startsWith("|") && line.endsWith("|"))) {
      const cells = lines.map(line => line.slice(1, -1).split("|").map(value => value.trim()));
      if (cells.every(row => row.length === cells[0].length) &&
          cells[1].every(value => /^:?-{3,}:?$/.test(value))) {
        const holder = element("div", "", "table-wrap");
        const table = element("table");
        const head = table.createTHead().insertRow();
        for (const label of cells[0]) {
          const field = element("th", label);
          field.scope = "col";
          head.append(field);
        }
        const body = table.createTBody();
        for (const values of cells.slice(2)) {
          const row = body.insertRow();
          for (const value of values) row.insertCell().textContent = value;
        }
        holder.append(table);
        container.append(holder);
        if (holder.scrollWidth > holder.clientWidth) {
          holder.tabIndex = 0;
          holder.setAttribute("role", "region");
          holder.setAttribute("aria-label", "Таблица с прокруткой · " + cells[0][0]);
        }
        continue;
      }
    }
    container.append(element("p", paragraph));
  }
}

function record(row, view) {
  byId("heading").textContent = row.title;
  byId("trail").textContent = section(row) + " / " + row.id;
  byId("permalink").href = route(row);
  byId("permalink").textContent = row.id;
  byId("aliases").textContent = row.aliases?.length ? "Прежние ID · " + row.aliases.join(", ") : "";
  showFields(byId("summary"), [
    ["Статус", row.status], ["Подтверждение", badge(row)], ["Применимость", row.applicability]
  ]);
  for (const [key, target] of [["open", "evidence"], ["source", "source"], ["translation", "translation"], ["supplement", "supplement"]]) {
    const link = byId(key);
    link.hidden = ["translation", "supplement"].includes(key) && !row[key];
    link.href = route(row, target);
    if (view === target) link.setAttribute("aria-current", "page");
    else link.removeAttribute("aria-current");
  }
  const facts = [
    ["Область", row.area], ["Модули", row.modules?.join(", ")], ["Библиотеки", row.libraries?.join(", ")],
    ["Операции", row.operations?.join(", ")], ["Условия", row.triggers?.join(", ")],
    ["Владелец", row.owner], ["Приоритет", row.priority]
  ];
  if (row.cardStatus) facts.push(["Карточка целиком", row.cardStatus], ["Решения", row.decision]);
  if (row.baseline) facts.push(["Базовая версия в тексте", row.baseline]);
  if (row.proposedPriority) facts.push(["Предложенный приоритет", row.proposedPriority]);
  facts.push(["Дата записи", row.date], ["Профиль", row.profile],
    ["Источник", row.source + (row.anchor ? "#" + row.anchor : "")],
    ["Ревизия источника", row.source.startsWith("registry/") ? snapshot.revision : snapshot.project]);
  if (row.supplement) facts.push(["Досье", row.supplement], ["Ревизия досье", snapshot.revision]);
  showFields(byId("facts"), facts);
  excerpt(byId("body"), row.dossier
    ? row.body + "\n\nДосье · " + row.dossier.title + "\n" + row.dossier.owner + "\n" + row.dossier.body
    : row.body);
  byId("body").scrollTop = 0;
  byId("body").tabIndex = byId("body").scrollHeight > byId("body").clientHeight ? 0 : -1;
  relations(byId("links"), row.links);
  relations(byId("incoming"), row.incoming);
  historyOf(row);
}

function evidence(row) {
  function provenance(item) {
    const fields = [["Источник", item.source + (item.anchor ? "#" + item.anchor : "")],
      ["Дата записи", item.date], ["Профиль", item.profile]];
    if (item.baseline) fields.push(["Базовая версия в тексте", item.baseline]);
    return [...fields, ["Ревизия проверки", item.evidenceAt], ["Ревизия проекта", snapshot.project]];
  }
  const primary = row.publicBasis ?? row;
  showFields(byId("proof-meta"), provenance(primary));
  const notes = new Map([
    ["current", "Ревизия совпадает. Сверьте результат и границы проверки в источнике."],
    ["stale", "Указанное основание относится к другой ревизии проекта."],
    ["draft", "Проект. У отдельных пунктов могут быть согласованные обязательства. Сверьте решения по каждому пункту."],
    ["not-applicable", "Для указанной области проверка неприменима."],
    ["reference", "Справочная запись описывает область. Перейдите к связанным требованиям и проверкам."],
    ["recorded", "Источник описывает проверку в своих границах. Сверьте версию и текущее состояние в карточке."],
    ["unknown", "Нет подтверждения для этой ревизии. Требуется проверка по источнику."]
  ]);
  excerpt(byId("proof"), [notes.get(row.confirmation), row.decision, primary.evidence,
    primary.observation].filter(Boolean).join("\n\n"));
  byId("dossier-proof").hidden = !row.dossier;
  if (row.dossier) {
    showFields(byId("dossier-meta"), provenance(row.dossier));
    byId("observation").textContent = notes.get(row.dossier.confirmation) + "\n\n" + row.dossier.observation;
  }
}

function readDocument(row, view) {
  const path = row[view];
  byId("document-title").textContent = {translation: "Перевод", source: "Первоисточник", supplement: "Досье"}[view];
  byId("path").textContent = path;
  const raw = byId("raw");
  const text = documents[path];
  // Render the literal source, including Markdown links. Never interpret it as HTML.
  const anchor = row.anchor && ['id="' + row.anchor + '"', "id='" + row.anchor + "'"]
    .find(value => text.includes(value));
  const local = row.kind === "Case" && row.status === "Planned check" ? row.id.split(".").at(-1) : row.id;
  const table = "| " + local + " |";
  const positionInTable = text.indexOf(table, anchor ? text.indexOf(anchor) : 0);
  const needle = positionInTable >= 0 ? local : anchor || local;
  const position = positionInTable >= 0 ? positionInTable + 2 : text.indexOf(needle);
  raw.textContent = "";
  if (position < 0) {
    raw.textContent = text;
    raw.scrollTop = 0;
  } else {
    const mark = element("mark", needle);
    raw.append(text.slice(0, position), mark, text.slice(position + needle.length));
    raw.scrollTop = mark.getBoundingClientRect().top - raw.getBoundingClientRect().top - 48;
  }
}

function destination() {
  const [encoded, view = "", ...rest] = location.hash.slice(1).split("/");
  let id;
  try {
    id = decodeURIComponent(encoded);
  } catch {
    return {};
  }
  const row = addresses.get(id);
  if (rest.length || !row || !["", "source", "translation", "supplement", "evidence"].includes(view) ||
      (["translation", "supplement"].includes(view) && !row[view])) return {};
  return {row, view};
}

function render(initial = false) {
  const detail = Boolean(location.hash);
  byId("catalog").hidden = detail;
  byId("detail").hidden = !detail;
  if (!detail) {
    if (!initial) (returnTo?.isConnected ? returnTo : byId("title")).focus();
    return;
  }
  const {row, view} = destination();
  const back = byId("back");
  back.href = view ? route(row) : "#";
  back.textContent = view ? "← К записи" : "← К списку";
  byId("record").hidden = !row;
  const heading = byId("heading");
  if (row) {
    record(row, view);
    byId("evidence").hidden = view !== "evidence";
    byId("document").hidden = !["source", "translation", "supplement"].includes(view);
    if (view === "evidence") evidence(row);
    if (!byId("document").hidden) readDocument(row, view);
  } else {
    byId("trail").textContent = "";
    heading.textContent = "Адрес не найден в этой сборке";
  }
  heading.focus({preventScroll: true});
  window.scrollTo(0, 0);
}

function start() {
  byId("audience").textContent = snapshot.audience === "public" ? "Открытая сборка" : "Сборка владельца";
  byId("snapshot").textContent = "Снимок " + snapshot.date + " · " + snapshot.project.slice(0, 10);
  const versions = [["Проект", snapshot.project], ["Записей", String(snapshot.count)]];
  if (snapshot.revision !== snapshot.project) versions.push(["Реестр", snapshot.revision]);
  showFields(byId("versions"), versions);
  for (const row of rows) {
    for (const id of [row.id, ...(row.aliases ?? [])]) addresses.set(id, row);
  }
  configureFilters();
  filter();
  window.addEventListener("hashchange", () => render());
  render(true);
}

start();
