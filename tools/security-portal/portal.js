// Application navigation. A link remains usable when copied or opened alone.
function route(row, view = "") {
  const identity = restricted ? "record/" + edition + "/" + positions.get(row) : encodeURIComponent(row.id);
  return "#" + identity + (view ? "/" + view : "");
}

function recordLink(row, title = row.id, className = "", view = "") {
  const link = jump(title, route(row, view), className);
  link.title = row.id + " · " + row.title;
  link.dataset.record = positions.get(row);
  return link;
}

function meaningful(row, origin) {
  const pair = relatedResult(row, origin);
  if (pair) return relatedVerdict(pair);
  if (row.kind === "Risk") return riskColumn(row, "rating");
  if (["Asset", "Objective", "Module", "Threat", "Boundary", "Overview"].includes(row.kind)) {
    return element("small", row.stride || row.area || section(row));
  }
  return row.outcome ? resultWithBasis(row) : tag(row.status);
}

function drawGraph(row, kind = "", offset = 0) {
  const graph = byId("graph");
  const groups = groupsByRow.get(row);
  const items = kind ? related(row, kind) : [...groups.values()].flatMap(bucket => [...bucket.keys()]);
  const controls = element("div", "", "controls");
  const select = selectControl("graph-kind", "Связи", [...groups.keys()].map(key => [key, kinds.get(key)]), "Все типы");
  select.field.value = kind;
  select.field.dataset.offset = offset;
  select.field.onchange = () => {
    drawGraph(row, select.field.value);
    byId("graph-kind").focus();
  };
  const page = (step, key) => {
    drawGraph(row, kind, offset + step);
    const button = byId(key);
    (button.disabled ? byId("graph-kind") : button).focus();
  };
  const prev = action("←", () => page(-6, "graph-prev"));
  const next = action("→", () => page(6, "graph-next"));
  prev.id = "graph-prev";
  next.id = "graph-next";
  prev.setAttribute("aria-label", "Предыдущие связи");
  next.setAttribute("aria-label", "Следующие связи");
  prev.disabled = !offset;
  next.disabled = offset + 6 >= items.length;
  controls.append(select.label, prev, element("span", (offset + 1) + "–" +
    Math.min(items.length, offset + 6) + " из " + items.length), next);
  const map = element("div", "", "graph-map");
  map.append(element("strong", row.id, "center"));
  const svg = document.createElementNS("http://www.w3.org/2000/svg", "svg");
  svg.setAttribute("aria-hidden", "true");
  svg.setAttribute("viewBox", "0 0 300 300");
  svg.setAttribute("preserveAspectRatio", "none");
  const points = [[50, 50], [250, 50], [50, 250], [250, 250], [50, 150], [250, 150]];
  const pageItems = items.slice(offset, offset + 6);
  const sparse = pageItems.length <= 2;
  map.classList.toggle("sparse", sparse);
  for (const [i, item] of pageItems.entries()) {
    const index = sparse ? 4 + i : i;
    const [x, y] = points[index];
    const edge = document.createElementNS(svg.namespaceURI, "line");
    for (const [k, v] of Object.entries({x1: 150, y1: 150, x2: x, y2: y})) edge.setAttribute(k, v);
    svg.append(edge);
    const link = recordLink(item, item.id, "node node-" + index);
    link.prepend(element("small", section(item)));
    link.title += "\n" + [...groups.get(item.kind).get(item)].join("\n");
    map.append(link);
  }
  map.prepend(svg);
  graph.replaceChildren(controls, map,
    element("p", "Выберите узел, чтобы перейти к нему. Направление и основания связей приведены ниже.", "note"));
}

function renderRelations(row) {
  const container = byId("connections");
  const groups = groupsByRow.get(row);
  const graph = byId("graph");
  const toggle = byId("graph-toggle");
  graph.hidden = true;
  graph.replaceChildren();
  toggle.hidden = !groups.size;
  toggle.setAttribute("aria-expanded", "false");
  toggle.onclick = () => {
    graph.hidden = !graph.hidden;
    toggle.setAttribute("aria-expanded", String(!graph.hidden));
    if (!graph.hidden) drawGraph(row);
  };
  container.replaceChildren();
  if (!groups.size) container.append(element("p", "Нет указанных связей.", "note"));
  for (const [kind, bucket] of groups) {
    const details = element("details", "", "relation-group");
    details.dataset.kind = kind;
    details.open = bucket.size <= 4;
    details.append(element("summary", kinds.get(kind) + " · " + bucket.size));
    if (bucket.size > 1) details.append(linkTo(kind, "Все связанные записи ↗", {from: row}, "see-all"));
    for (const [target, reasons] of bucket) {
      const link = recordLink(target, "", "relation");
      const title = element("span", "", "bar");
      title.append(element("code", target.id), meaningful(target, row));
      link.append(title, element("span", target.title), element("small", [...reasons].join(" · ")));
      details.append(link);
    }
    container.append(details);
  }
}

function historyOf(row) {
  byId("published").hidden = !row.publishedHistory;
  byId("published-history").textContent = row.publishedHistory ?? "";
  const projectEvents = row.publicBasis?.history ?? [];
  byId("events").hidden = !row.history?.length && !projectEvents.length;
  byId("history-title").textContent = row.dossier && !projectEvents.length ? "История досье" : "История";
  const list = byId("history");
  list.replaceChildren();
  for (const [i, event] of [...projectEvents, ...(row.history ?? [])].entries()) {
    const item = element("li");
    const fields = element("dl");
    const entries = Object.entries(event).map(([name, value]) =>
      [name, typeof value === "string" ? value : JSON.stringify(value)]);
    if (projectEvents.length) entries.unshift(["Источник", i < projectEvents.length ? "Проект" : "Досье"]);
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


function evidence(row) {
  function provenance(item) {
    const fields = [["Источник", item.source + (item.anchor ? "#" + item.anchor : "")],
      [item.dateFromHistory ? "Дата по истории" : "Дата записи", item.date], ["Профиль", item.profile]];
    if (item.eventDate && item.eventDate !== item.date) fields.push(["Последнее событие", item.eventDate]);
    if (item.baseline) fields.push(["Базовая версия в тексте", item.baseline]);
    return [...fields, ["Ревизия проверки", item.evidenceAt], ["Ревизия проекта", snapshot.project]];
  }
  const primary = row.publicBasis ?? row;
  showFields(byId("proof-meta"), provenance(primary));
  const notes = new Map([
    ["expired", "Истёк указанный срок действия свидетельства."],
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
  byId("document-title").textContent = {translation: "Перевод", source: "Первоисточник", supplement: "Досье", inventory: "Исходная оценка"}[view];
  byId("path").textContent = path;
  const raw = byId("raw");
  const text = documents[path];
  // Render the literal source, including Markdown links. Never interpret it as HTML.
  const anchor = row.anchor && ['id="' + row.anchor + '"', "id='" + row.anchor + "'"]
    .find(value => text.includes(value));
  const local = row.kind === "Module" ? row.title :
    row.kind === "Case" && row.status === "Planned check" ? row.id.split(".").at(-1) : row.id;
  const table = view === "inventory" || row.kind === "Module" ? "| [" + local + "](" : "| " + local + " |";
  let positionInTable = text.indexOf(table, anchor ? text.indexOf(anchor) : 0);
  if (view === "inventory" && positionInTable < 0) positionInTable = text.indexOf("| " + local + " |");
  const heading = view === "translation" ? row.translationHeading : row.sourceHeading;
  const needle = positionInTable >= 0 ? local : anchor || heading || local;
  const position = positionInTable >= 0 ? text.indexOf(needle, positionInTable) : text.indexOf(needle);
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


function passageText(text) {
  return text.replace(/\[([^\]]+)\]\([^)]+\)/g, "$1").replaceAll("**", "").replace(/^\| |\s*\|$/g, "");
}

function addPassages(note, text) {
  const fragments = text.split("\n[…]\n").map(passageText);
  const excerpt = element("p", fragments.shift());
  for (const fragment of fragments) {
    const gap = element("span", " […] ", "muted");
    gap.title = "Пропуск в выдержке из протокола";
    excerpt.append(gap, fragment);
  }
  note.append(excerpt);
}

function showCaseNotes(summary, row) {
  for (const check of row.kind === "Requirement" ? plans(row) : [row]) {
    for (const material of check.caseMaterial ?? []) {
      if (row.kind === "Requirement" && !material.clauses.includes(row.id)) continue;
      const note = element("details", "", "explain");
      note.append(element("summary", display(material.mode) + " · " + check.id));
      addPassages(note, material.ru);
      if (material.referenceCase) note.append(recordLink(lookup(material.referenceCase)));
      if (material.reference) note.append(element("p", "Первичное наблюдение"),
        recordLink(lookup(material.reference), material.reference, "", "evidence"));
      const protocol = element("p");
      protocol.append(recordLink(lookup(material.sourceRecord ?? material.review), "Открыть протокол", "", "translation"));
      note.append(protocol);
      summary.push(["Контекст без итога", note]);
    }
  }
  const sources = row.kind === "Case" ? direct(row, "Evidence", ["observation"]) :
    row.kind === "Requirement" ? observations(row) : [row];
  for (const item of sources) {
    if (item.series && row === item) {
      const joint = element("details", "", "explain");
      joint.append(element("summary", "Общие итоги серии · " + Object.keys(item.caseNotes).join(" и ")),
        element("p", "Числа относятся ко всей выборке. Разбивки по отдельным случаям в протоколе нет."));
      addPassages(joint, item.series.ru);
      summary.push(["Распознавание и подготовка", joint]);
    }
    for (const [id, passage] of Object.entries(item.caseNotes ?? {})) {
      const check = lookup(id);
      if (row.kind === "Case" && row !== check) continue;
      if (row.kind === "Requirement" && !passage.clauses.includes(row.id)) continue;
      const note = element("details", "", "explain");
      note.append(element("summary", "Частичное наблюдение · " + id + (item.date ? " · " + item.date : "")),
        linksFor(passage.clauses.map(lookup), "Без привязки к пункту"));
      if (item.series) note.append(element("p",
        "Фрагменты по этому случаю. Итоги и последующая успешная поставка общие для всей серии."));
      addPassages(note, passage.ru);
      if (passage.reference) note.append(element("p", "Тот же опыт"),
        recordLink(lookup(passage.reference), passage.reference, "", "evidence"));
      if (passage.assessmentRu) {
        note.append(element("p", "Оценка в том же протоколе"));
        addPassages(note, passage.assessmentRu);
      }
      note.append(recordLink(row === item ? check : item, row === item ? check.title : item.id, "", row === item ? "" : "evidence"));
      const findings = partialFindings(passage, row.kind === "Requirement" ? row : null);
      if (findings.length) note.append(linksFor(findings));
      const label = findings.length ? "Отклонения · " + findings.length +
        (passage.deviationClause ? " · только " + passage.deviationClause : "") : "Без вердикта по случаю";
      summary.push([label, note]);
    }
  }
}

function record(row, view) {
  byId("heading").textContent = row.title;
  byId("trail").textContent = section(row) + " / " + row.id;
  byId("permalink").href = route(row, "card");
  byId("permalink").textContent = row.id;
  byId("aliases").textContent = row.aliases?.length ? "Прежние ID · " + row.aliases.join(", ") : "";
  const summary = [];
  if (row.kind === "Asset") {
    const objective = linksFor(related(row, "Objective"), "Нет связи");
    objective.title = row.status;
    summary.push(["Цель защиты", objective]);
  }
  else if (row.kind === "Risk") {
    summary.push(["Исходная оценка", tag(row.rating)]);
    if (row.ratingBasis) summary.push(["Основание оценки", display(row.ratingBasis)]);
    if (row.alternative) summary.push(["Иные условия", tag(row.alternative)]);
    if (row.scenario) summary.push(["Будущий сценарий", tag(row.scenario)]);
    summary.push(["Прогноз после мер", tag(row.projection)]);
    if (row.projectionBasis) summary.push(["Основание прогноза", display(row.projectionBasis)]);
    if (row.retained) summary.push(["Сохранённый уровень", tag(row.retained)]);
  } else if (row.kind === "Threat") summary.push(["Категория STRIDE", row.stride]);
  else if (!["Objective", "Boundary", "Module", "Overview"].includes(row.kind)) {
    summary.push([row.kind === "Requirement" ? "Согласование" : "Статус", tag(row.status)]);
  }
  if (row.priority) summary.push(["Приоритет", tag(row.priority)]);
  if (row.severity) summary.push(["Оценка на " + row.assessmentDate, tag(row.severity)]);
  if (row.resolvedFindings) summary.push(["Связанные закрытые находки", row.resolvedFindings.join(", ")]);
  if (row.applicability) summary.push(["Применимость", tag(row.applicability, "applicability")]);
  if (row.implementation) summary.push(["Реализация", tag(row.implementation, "implementation")]);
  if (resultSubject(row)) {
    summary.push(["Итог в области проверки", row.kind === "Case" ? resultWithBasis(row) : tag(outcome(row))]);
  }
  if (row.caseNotes && row.checkedRequirement) {
    summary.push(["Вердикт только по пункту", recordLink(lookup(row.checkedRequirement))]);
    if (row.checkedCase) summary.push(["Проверенный случай", recordLink(lookup(row.checkedCase))]);
  }
  showCaseNotes(summary, row);
  if (row.kind === "Requirement" || row.kind === "Case") {
    const reviews = unique((row.operations ?? []).flatMap(id => direct(lookup(id), "Evidence", ["review"])));
    if (reviews.length) summary.push(["Полные протоколы", linksFor(reviews, "", "translation")]);
  }
  if (row.latest) {
    summary.push(["Последние свидетельства", linksFor(row.latest.map(lookup), "Нет", "evidence")],
      ["Область результата", row.resultScope], ["Дата результата", row.resultDate],
      ["Ревизия результата", row.resultVersion],
      ["Актуальность результата", tag(row.resultConfirmation, "confirmation")]);
    if (row.kind === "Case") {
      const subjects = unique(row.latest.map(lookup).map(item => item.checkedRequirement).filter(Boolean));
      if (subjects.length) summary.push(["Пункт последней проверки", linksFor(subjects.map(lookup))]);
    }
  }
  if (row.confirmation !== "reference") summary.push(["Основание записи", badge(row)]);
  if (row.scope) summary.push([row.kind === "Evidence" ? "Область результата" : "Заявленная область", row.scope]);
  if (row.kind === "Requirement") summary.push(["Полное подтверждение", row.confirmed ? "Да" : "Нет"]);
  if (row.exception) {
    const exception = row.exception;
    summary.push(["Исключение", exception.active ? "Действует" : "Не действует"],
      ["Основание", exception.basis], ["Область", exception.scope], ["Срок", exception.until || "Без срока"]);
  }
  byId("summary").hidden = !summary.length;
  showFields(byId("summary"), summary);
  const actions = [["basic", ""], ["open", "evidence"], ["source", "source"], ["translation", "translation"],
    ["supplement", "supplement"], ["inventory", "inventory"]];
  for (const [key, target] of actions) {
    const link = byId(key);
    link.hidden = Boolean(target && target !== "evidence" && !row[target]);
    link.href = route(row, target);
    if (view === target) link.setAttribute("aria-current", "page");
    else link.removeAttribute("aria-current");
  }
  const facts = [
    ["Область", row.area], ["Модули источника", row.modules?.join(", ")],
    ["Библиотеки", row.libraries?.join(", ")], ["Операции", row.operations?.join(", ")],
    ["Условия", row.triggers?.join(", ")], ["Владелец", row.owner]
  ];
  if (row.cardStatus) facts.push(["Карточка целиком", tag(row.cardStatus)], ["Решения", row.decision]);
  if (row.baseline) facts.push(["Базовая версия в тексте", row.baseline]);
  if (row.decisionDate) facts.push(["Дата решения", row.decisionDate]);
  if (row.decisionBaseline) facts.push(["Версия решения", row.decisionBaseline]);
  if (row.assessmentBaseline) facts.push(["Версия оценки", row.assessmentBaseline]);
  const primary = row.publicBasis ?? row;
  if (primary.proposedPriority) {
    facts.push([row.dossier ? "Предложение проекта" : "Предложенный приоритет", primary.proposedPriority]);
  }
  if (row.dossier?.proposedPriority) facts.push(["Предложение досье", row.dossier.proposedPriority]);
  if (row.implementationNote) facts.push(["Карта реализации", row.implementationNote]);
  if (row.expires) facts.push(["Срок свидетельства", row.expires]);
  facts.push([primary.dateFromHistory ? "Дата по истории" : "Дата записи", row.date], ["Профиль", display(row.profile)],
    ["Источник", row.source + (row.anchor ? "#" + row.anchor : "")],
    ["Ревизия источника", row.source.startsWith("registry/") ? snapshot.revision : snapshot.project]);
  if (primary.eventDate && primary.eventDate !== row.date) facts.push(["Последнее событие источника", primary.eventDate]);
  if (row.supplement) facts.push(["Досье", row.supplement], ["Последнее событие досье", row.dossier.eventDate],
    ["Ревизия досье", snapshot.revision]);
  showFields(byId("facts"), facts);
  excerpt(byId("body"), row.dossier
    ? row.body + "\n\nДосье · " + row.dossier.title + "\n" + row.dossier.owner + "\n" + row.dossier.body
    : row.body);
  byId("body").scrollTop = 0;
  renderRelations(row);
  historyOf(row);
  byId("evidence").hidden = view !== "evidence";
  byId("document").hidden = !["translation", "supplement", "source", "inventory"].includes(view);
  if (view === "evidence") evidence(row);
  if (!byId("document").hidden) readDocument(row, view);
}

const frames = new Map();
const mobile = window.matchMedia("(max-width: 76rem)");
let frame;
function notice(message = "") {
  const box = byId("notice");
  box.hidden = !message;
  box.textContent = message;
}
function replaceAddress(address) {
  history.replaceState(frame.key, "", address);
  frame.address = address;
}
// A named selection can disappear while its list lives in another history
// entry. Preserve the list, but never restore a deleted key or persist a query.
function reconcileAddress() {
  const entry = frame.origin ?? frame;
  if (entry.page.name !== "registry") return;
  const state = entry.selection ?? entry.page.selection;
  const params = new URLSearchParams(entry.address.split("?")[1]);
  if ((params.has("saved") && savedViews.get(params.get("saved"))?.text !== encodeList(state)) ||
      (params.has("local") && volatileViews.get(params.get("local")) !== encodeList(state))) {
    entry.address = listHref(state);
  }
  if (entry === frame) {
    if (entry.address !== location.hash) replaceAddress(entry.address);
  } else byId("back").href = entry.address;
}
function syncSavedViews() {
  loadSaved();
  showPins();
  reconcileAddress();
}
function rememberControls() {
  const controls = byId("content").querySelectorAll("select[id], input[id]:not([type=file])");
  frame.controls = new Map([...controls].map(field => [field.id, field.value]));
}
function restoreControls(parent) {
  for (const field of parent.querySelectorAll("select, input")) {
    if (frame.controls?.has(field.id)) field.value = frame.controls.get(field.id);
  }
}

function destination(hash) {
  demand(hash.length <= 16500);
  if (!hash || hash === "#") return {name: "home"};
  if (hash === "#registry" || hash.startsWith("#registry?")) {
    return {name: "registry", selection: selectionAt(hash.slice(10))};
  }
  if (hash === "#checks") return {name: "checks"};
  if (hash === "#analytics" || hash.startsWith("#analytics/")) {
    const section = hash === "#analytics" ? "matrix" : hash.slice(11);
    demand(analyticsSections.has(section));
    return {name: "analytics", section};
  }
  const path = hash.slice(1).split("/");
  let row;
  if (restricted && path[0] === "record") {
    const [, version, position] = path.splice(0, 3);
    demand(version === edition && /^(0|[1-9]\d*)$/.test(position));
    row = rows[position];
  } else {
    const key = decodeURIComponent(path.shift());
    row = resolveRecord(key);
  }
  const view = path.shift() ?? "";
  demand(row && !path.length && ["", "card", "evidence", "source", "translation", "inventory", "supplement"].includes(view) &&
    (["", "card", "evidence"].includes(view) || row[view]));
  return {name: "record", row, view};
}
function menu(open) {
  byId("navigation").hidden = !open;
  byId("menu").setAttribute("aria-expanded", String(open));
}
const controlsSelector = "a, button, summary, select, input";
function controlKey(node) {
  // The ordinal alone changes when another menu, graph or table is redrawn.
  if (node.id) return node.id;
  return JSON.stringify([node.localName, node.dataset.record, node.getAttribute("href"),
    node.getAttribute("aria-label"), node.value, node.textContent]);
}
function rememberFocus(region, target) {
  if (!target || !region.contains(target) || !target.matches(controlsSelector)) return null;
  const key = controlKey(target);
  const peers = [...region.querySelectorAll(controlsSelector)].filter(node => controlKey(node) === key);
  return {key, index: peers.indexOf(target)};
}
function savePosition(target) {
  const {name, row} = frame.page;
  frame.y = scrollY;
  if (name === "registry") {
    frame.visible = visible;
    frame.left = byId("results")?.scrollLeft;
    frame.expanded = expanded;
    frame.selection = list;
  }
  const region = row ? byId("detail") : byId("content");
  frame.focus = rememberFocus(region, target);
  frame.open = [...region.querySelectorAll("details")].map(node => node.open);
  if (row) {
    frame.top = region.scrollTop;
    const graph = byId("graph-kind");
    frame.graph = graph && !byId("graph").hidden
      ? {kind: graph.value, offset: Number(graph.dataset.offset)} : null;
  }
  for (const previous of region.querySelectorAll(".current-row")) previous.classList.remove("current-row");
  const line = frame.focus && target.closest("tr[data-pos]");
  frame.pos = line?.dataset.pos;
  line?.classList.add("current-row");
}

function restorePosition() {
  const region = frame.page.row ? byId("detail") : byId("content");
  if (frame.graph) {
    byId("graph").hidden = false;
    byId("graph-toggle").setAttribute("aria-expanded", "true");
    drawGraph(frame.page.row, frame.graph.kind, frame.graph.offset);
  }
  [...region.querySelectorAll("details")].forEach((node, i) => {
    if (frame.open?.[i] !== undefined) node.open = frame.open[i];
  });
  let control = frame.focus && [...region.querySelectorAll(controlsSelector)]
    .filter(node => controlKey(node) === frame.focus.key)[frame.focus.index];
  if (frame.pos !== undefined) {
    const line = region.querySelector('tr[data-pos="' + frame.pos + '"]');
    line?.classList.add("current-row");
    if (!control || !line?.contains(control)) control = line?.querySelector(".entry");
  }
  if (!control?.getClientRects().length || control.disabled) control = byId(frame.page.row ? "heading" : "main");
  control.focus({preventScroll: true});
  if (byId("results")) byId("results").scrollLeft = frame.left ?? 0;
  if (frame.page.row) region.scrollTop = frame.top ?? 0;
  scrollTo(0, frame.y ?? 0);
}

function showRecord(page) {
  const {row, view} = page;
  const drawer = frame.drawer;
  const detail = byId("detail");
  const origin = frame.origin;
  // A related list can replace the content beneath a drawer. On Back,
  // reconstruct its actual source list before restoring the selected row.
  if (drawer && byId("content").dataset.frame !== origin.key) {
    const selected = frame;
    frame = origin;
    renderPage(true, false);
    frame = selected;
  }
  const back = byId("back");
  back.href = origin?.address ?? listHref(selection({kind: row.kind}));
  back.textContent = !origin ? "← " + section(row)
    : origin.page.name === "registry" ? "← К выборке" : "← Вернуться";
  back.onclick = event => {
    if (!origin || event.ctrlKey || event.metaKey || event.shiftKey) return;
    event.preventDefault();
    history.go(-frame.depth);
  };
  byId("close").onclick = () => back.click();
  byId("previous").hidden = frame.depth < 2;
  byId("previous").onclick = () => history.back();
  byId("standalone").href = route(row, "card");
  byId("standalone").hidden = !drawer;
  byId("close").hidden = !drawer;
  detail.className = drawer ? "drawer" : "wrap standalone";
  detail.setAttribute("role", drawer ? "dialog" : "main");
  if (drawer) detail.setAttribute("aria-modal", "true");
  else detail.removeAttribute("aria-modal");
  detail.hidden = false;
  byId("workspace").hidden = !drawer;
  byId("workspace").inert = drawer;
  byId("masthead").inert = drawer;
  byId("skip-main").inert = drawer;
  byId("shade").hidden = !drawer;
  document.body.classList.toggle("modal", drawer);
  record(row, view === "card" ? "" : view);
  detail.scrollTop = 0;
  if (!drawer) scrollTo(0, 0);
  byId("heading").focus({preventScroll: true});
}
function renderPage(isReturn, initial) {
  notice();
  const page = frame.page;
  if (mobile.matches) menu(false);
  const section = frame.drawer ? frame.origin.page : page;
  for (const link of byId("navigation").querySelectorAll("a")) {
    const active = link.dataset.page === section.name || (section.section && link.hash === "#analytics/" + section.section);
    if (active) link.setAttribute("aria-current", "page");
    else link.removeAttribute("aria-current");
  }
  if (page.name === "record") {
    if (restricted && location.hash !== route(page.row, page.view)) replaceAddress(route(page.row, page.view));
    showRecord(page);
  } else {
    byId("content").dataset.frame = frame.key;
    document.body.classList.remove("modal");
    byId("workspace").hidden = false;
    byId("workspace").inert = false;
    byId("masthead").inert = false;
    byId("skip-main").inert = false;
    byId("shade").hidden = true;
    byId("detail").hidden = true;
    if (page.name === "registry") {
      expanded = frame.expanded ?? false;
      renderRegistry(frame.selection ?? page.selection, frame.visible ?? pageSize);
    } else if (page.name === "analytics") renderAnalytics(page.section);
    else if (page.name === "checks") renderChecks();
    else if (page.name === "home") renderHome();
    else {
      byId("content").replaceChildren(element("h1", "Адрес недоступен"),
        element("p", "Проверьте версию снимка, запись или условия списка. Временная выборка действует только в исходной вкладке."),
        jump("Открыть реестр", "#registry"));
      if (restricted) replaceAddress("#unavailable");
    }
    scrollTo(0, 0);
    if (!initial) byId("main").focus({preventScroll: true});
  }
  if (isReturn) restorePosition();
}
function go(address, target = document.activeElement, mode = "new") {
  const initial = mode === "initial";
  const from = frame;
  if (from) savePosition(target);
  if (reader) clearImported();
  let next = mode === "back" && frames.get(history.state);
  const known = Boolean(next);
  if (!next) {
    let page;
    try { page = destination(address); } catch { page = {name: "invalid"}; }
    const key = viewKey();
    next = {key, page, address, depth: 0};
    if (page.name === "record" && from && mode === "new") {
      next.origin = from.origin ?? from;
      next.depth = from.depth + 1;
      next.drawer = page.view !== "card" && (from.page.name !== "record" || from.drawer);
    }
    if (frames.size >= 300) frames.delete(frames.keys().next().value);
    frames.set(key, next);
    if (mode === "new") history.pushState(key, "", address);
    else history.replaceState(key, "", address || "#");
  }
  frame = next;
  if (known) syncSavedViews();
  renderPage(known, initial);
}

function closeMenus(target) {
  for (const node of document.querySelectorAll(".popup[open], .snapshot[open]")) {
    if (!node.contains(target)) node.open = false;
  }
}
function init() {
  byId("audience").textContent = snapshot.example ? "Учебный пример" : restricted ? "Для владельца" : "Открытый снимок";
  byId("snapshot").textContent = snapshot.date + " · " + snapshot.project.slice(0, 8);
  const metadata = [["Проект", snapshot.project], ["Дата ревизии · UTC", snapshot.date],
    ["Записей", String(rows.length)], ["Документов", String(Object.keys(documents).length)]];
  if (restricted) metadata.push(["Реестр владельца", snapshot.revision]);
  showFields(byId("versions"), metadata);
  function theme(dark) {
    document.documentElement.dataset.theme = dark ? "dark" : "light";
    byId("theme").setAttribute("aria-pressed", String(dark));
  }
  theme(matchMedia("(prefers-color-scheme: dark)").matches);
  byId("theme").onclick = () => theme(document.documentElement.dataset.theme !== "dark");
  menu(!mobile.matches);
  mobile.addEventListener("change", () => menu(!mobile.matches));
  byId("menu").onclick = () => {
    if (byId("workspace").hidden) byId("back").click();
    else menu(byId("navigation").hidden);
  };
  byId("skip-main").onclick = event => {
    event.preventDefault();
    if (frame.page.row) byId("heading").focus();
    else byId("main").focus();
  };
  byId("shade").onclick = () => byId("back").click();
  document.addEventListener("click", event => {
    closeMenus(event.target);
    const link = event.target.closest("a");
    if (!link || event.defaultPrevented || event.button || event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return;
    const dest = link.getAttribute("href");
    if (!dest?.startsWith("#")) return;
    event.preventDefault();
    go(dest, link);
  });
  document.addEventListener("keydown", event => {
    if (frame.drawer && event.key === "Tab") {
      const controls = [...byId("detail").querySelectorAll("a[href],button:enabled,summary,select,[tabindex='0']")]
        .filter(item => item.getClientRects().length);
      const end = event.shiftKey ? controls[0] : controls.at(-1);
      if (end === document.activeElement) {
        event.preventDefault();
        (event.shiftKey ? controls.at(-1) : controls[0]).focus();
      }
    }
    if (event.key === "Escape") {
      const open = document.querySelector(".popup[open], .snapshot[open]");
      if (open) {
        open.open = false;
        open.querySelector("summary").focus();
      } else if (frame.page.row) byId("back").click();
      else if (mobile.matches) {
        menu(false);
        byId("menu").focus();
      }
    }
  });
  loadSaved();
  showPins();
  window.addEventListener("storage", event => {
    if (event.key === null || event.key.startsWith(storageKey)) syncSavedViews();
  });
  window.addEventListener("pageshow", event => {
    if (event.persisted) syncSavedViews();
  });
  history.scrollRestoration = "manual";
  window.addEventListener("popstate", () => go(location.hash, document.activeElement, "back"));
  go(location.hash, null, "initial");
}
init();
