// Drill-downs use the same sets as the dashboard, including the denominator.
function heading(title, link) {
  const box = element("div", "", "bar");
  box.append(element("h2", title));
  if (link) box.append(link);
  return box;
}

function tile(key) {
  const item = metrics.get(key);
  const a = metricLink(key, "", "metric " + item.color);
  const label = element("span", item.title);
  label.append(element("span", " ↗", "arrow"));
  const unknown = ["applies", "implemented", "confirmed", "unproven"].includes(key) &&
    metrics.get("unknown").items.length === group("Requirement").length;
  a.append(label, element("strong", unknown ? "Нет данных" : item.items.length, unknown ? "unrated" : ""));
  a.dataset.metric = key;
  a.title = item.hint;
  return a;
}
function metricStrip(keys) {
  const section = element("div", "", "metrics");
  for (const key of keys) section.append(tile(key));
  return section;
}
function ratio(count, total) {
  return total ? count + " из " + total + " · " +
    (count * 100 / total).toLocaleString("ru", {maximumFractionDigits: 1}) + " %" : "Нет знаменателя";
}
function coveragePanel() {
  const panel = element("section", "", "box panel");
  panel.append(heading("Подтверждение требований", metricLink("total", "Все требования ↗")));
  const total = metrics.get("applies").items.length;
  const count = metrics.get("confirmed").items.length;
  panel.append(element("p", total ? ratio(count, total) + " применимых требований подтверждены."
    : "Долю подтверждённых рассчитать нельзя. В источниках нет перечня применимых пунктов.", "note"));
  const grid = element("div", "", "metric-list");
  for (const key of ["total", "unknown", "applies", "implemented", "confirmed", "unproven", "observed"]) {
    grid.append(tile(key));
  }
  const policy = element("details", "", "explain");
  policy.append(element("summary", "Как считаются показатели"),
    element("p", "Знаменатель — все явно применимые пункты, включая исключения. Для зачёта требуются согласованный пункт, " +
      "отметка реализации, полный перечень обязательных случаев и их последние однозначные успешные проверки в той же области. " +
      "Нужны датированные свидетельства на ревизии проекта с действующим сроком. Ручная проверка учитывается на тех же условиях."),
    element("p", "Черновики, условное согласование и исключение сами по себе не подтверждают реализацию. " +
      "Одна запись учитывается один раз. Наличие наблюдения показывает связь с материалами проверки при любом результате."),
    element("p", "Оценки риска относятся к исходным условиям, в том числе предварительным. Критичность есть у " +
      group("Finding").filter(item => item.severity).length + " из " + group("Finding").length +
      " находок. Нет общей отметки принятия риска. Нулевая выборка означает отсутствие подходящих записей в снимке."));
  panel.append(grid, policy);
  return panel;
}
function recentPanel() {
  const panel = element("section", "", "box panel");
  panel.append(heading("Последние события", metricLink("recent", "Все даты ↗")),
    element("p", "По дате события или записи у источника. Изменения между версиями видны в сравнении.", "note"));
  const items = sortedRows(metrics.get("recent").items, metricSelection("recent"));
  for (const item of items.slice(0, 5)) {
    const link = recordLink(item, "", "news");
    const what = element("span");
    what.append(element("code", item.id));
    for (const source of activity.get(item).sources) {
      const text = activityTitle(item, source);
      const label = element("span", text);
      label.title = text;
      what.append(label);
    }
    link.append(element("time", recentDate(item)), what);
    panel.append(link);
  }
  if (!items.length) panel.append(element("p", "В этом снимке нет датированных записей.", "note"));
  panel.append(jump("Сравнить два снимка →", "#analytics/compare"));
  return panel;
}

function moduleBars(limit) {
  const panel = element("section", "", "box panel");
  panel.append(heading("Наблюдения по модулям", limit ? jump("Все модули ↗", "#analytics/coverage") : null),
    element("p", "Доля пунктов с отдельным наблюдением среди связанных по карте реализации. Итоги проверок могут различаться.", "note"));
  const modules = group("Module").map(row => ({row, ...coverage(row)}))
    .sort((a, b) => b.total - a.total || collator.compare(a.row.title, b.row.title));
  for (const {row, count, total} of modules.slice(0, limit)) {
    const line = element("div", "", "bar-chart");
    const filters = new Map([["module", row.modules]]);
    const meter = element("progress");
    meter.max = total || 1;
    meter.value = count;
    meter.setAttribute("aria-label", row.title + " · " + (total ? ratio(count, total) : "Нет пунктов"));
    line.append(recordLink(row, row.title), meter);
    if (!total) line.append(element("span", "Нет пунктов", "muted"));
    else {
      const pair = element("span");
      pair.append(linkTo("Requirement", String(count), {metric: "observed", filters}), " из ",
        linkTo("Requirement", String(total), {filters}));
      line.append(pair);
    }
    panel.append(line);
  }
  return panel;
}

function renderHome() {
  const parent = byId("content");
  const intro = element("div", "", "bar");
  const start = element("div");
  start.append(element("h1", "Обзор безопасности"), element("p",
    snapshot.date + " · " + rows.length + " записей · Все области снимка", "note"));
  intro.append(start, linkTo("", "Открыть реестр →", {}, "primary"));
  const priorities = metricStrip(["critical", "urgent", "failed", "old"]);
  const other = element("div", "", "quick-metrics");
  for (const key of ["high", "severe", "design", "deviations"]) other.append(tile(key));
  const split = element("div", "", "split");
  split.append(coveragePanel(), recentPanel());
  parent.replaceChildren(intro, heading("Требуют внимания", jump("Пробелы покрытия ↗", "#analytics/gaps")),
    priorities, other, split, moduleBars(5));
}

function simpleTable(labels, title) {
  const box = element("div", "", "box table-wrap");
  const table = element("table", "", "records analytics-table");
  table.setAttribute("aria-label", title);
  const header = table.createTHead().insertRow();
  for (const label of labels) {
    const th = element("th", label);
    th.scope = "col";
    header.append(th);
  }
  const body = table.createTBody();
  box.append(table);
  function add(...values) {
    const line = body.insertRow();
    values.forEach((value, i) => {
      const cell = line.insertCell();
      cell.dataset.label = labels[i];
      cell.append(value || element("span", "Нет данных", "muted"));
    });
  }
  return {box, add, table};
}

function selectControl(id, title, items, all = "Все") {
  const label = element("label", title, "select");
  const field = element("select");
  field.id = id;
  if (all) field.add(new Option(all, ""));
  for (const [value, text] of items) field.add(new Option(text, value));
  label.append(field);
  return {label, field};
}

function linksFor(items, missing, view = "") {
  const uniqueItems = unique(items);
  if (!uniqueItems.length) return element("span", missing, "muted");
  const box = element("div", "", "column-list");
  for (const item of uniqueItems.slice(0, 2)) box.append(recordLink(item, item.id, "", view));
  if (uniqueItems.length > 2) {
    const extra = element("details");
    extra.append(element("summary", "Ещё " + (uniqueItems.length - 2)));
    for (const item of uniqueItems.slice(2)) extra.append(recordLink(item, item.id, "", view));
    box.append(extra);
  }
  return box;
}
function optional(items) {
  return items.length ? items : [null];
}
function traceLines() {
  const lines = [];
  const used = new Set();
  function add(threat, risk, clause) {
    const rules = clause ? direct(clause, "Rule", ["basis"]) : [];
    const assets = threat ? matrixAssets(threat, risk) : [];
    for (const check of optional(clause ? plans(clause) : [])) {
      const evidence = check ? caseObservations(check, clause) : [];
      const subjects = [threat, risk, clause, ...rules, check, ...evidence, ...assets].filter(Boolean);
      subjects.forEach(item => used.add(item));
      lines.push({threat, risk, clause, rules, check, evidence, subjects});
    }
  }
  function expand(threat, risk) {
    const clauses = risk ? direct(risk, "Requirement", ["requirement", "matrix"]) : [];
    for (const clause of optional(clauses)) add(threat, risk, clause);
  }
  for (const threat of group("Threat")) {
    for (const risk of optional(direct(threat, "Risk", ["matrix"]))) expand(threat, risk);
  }
  for (const risk of group("Risk")) if (!used.has(risk)) expand(null, risk);
  for (const clause of group("Requirement")) if (!used.has(clause)) add(null, null, clause);
  return lines;
}
function matrixRow(add, line) {
  const {threat, risk, clause, rules, check, evidence} = line;
  const clauseCell = element("div", "", "column-list");
  if (clause) {
    clauseCell.append(recordLink(clause));
    if (risk && !direct(risk, "Requirement", ["requirement"]).includes(clause)) {
      clauseCell.append(element("small", "Только матрица"));
    }
  } else clauseCell.append("Нет ссылки");
  const checkCell = element("div", "", "column-list");
  if (!check) checkCell.append(clause?.method === "manual" ? "Вручную" : "Нет плана");
  else {
    checkCell.append(recordLink(check));
    const latest = latestObservations(evidence.filter(item =>
      item.checkedCase === check.id && item.checkedRequirement === clause.id));
    const scoped = latest.length === 1 ? latest[0] : null;
    checkCell.append(tag(scoped ? outcome(scoped) : "UNKNOWN"));
    if (scoped) checkCell.append(element("small", scoped.scope), badge(scoped));
    if (latest.length > 1) checkCell.append(element("small", "Последний итог неоднозначен"));
  }
  const threatCell = element("div", "", "column-list");
  if (threat) {
    threatCell.append(recordLink(threat));
    const unmapped = matrixAssets(threat, risk).filter(asset => gaps.get(asset).has("assetModule"));
    if (unmapped.length) threatCell.append(element("small", "Нет пути к модулю"), linksFor(unmapped));
  }
  add(threat && threatCell, risk && recordLink(risk), clauseCell,
    linksFor(rules, clause?.method === "manual" ? "Вручную" : "Нет ссылки"),
    checkCell, linksFor(evidence, "Нет наблюдения", "evidence"));
}
function gapRow(add, row, type) {
  const reasons = element("div", "", "column-list");
  for (const [key, text] of gaps.get(row)) {
    if (!type || type === key) reasons.append(element("span", text));
  }
  add(recordLink(row), section(row), row.title, reasons, recordLink(row, "Сверить", "", "source"));
}

function analyticsPanel(parent, matrix) {
  const items = matrix ? traceLines() : metrics.get("deviations").items;
  const panel = element("div", "", "controls filters box");
  const modules = choices(matrix ? "Requirement" : "", "module");
  const mod = selectControl("analysis-module", "Модуль", modules.map((value, i) =>
    [String(i), fieldLabel(value, "module")]), "Все модули");
  const available = matrix ? [...gapNames].filter(([key]) =>
    items.some(line => line.subjects.some(row => gaps.get(row).has(key)))) : gapNames;
  const type = selectControl("analysis-gap", "Тип пробела", available, matrix ? "Все цепочки" : "Все пробелы");
  const body = element("div");
  const heading = element("h2");
  heading.setAttribute("role", "status");
  panel.append(mod.label, type.label, action("Сбросить условия", () => {
    mod.field.value = "";
    type.field.value = "";
    draw();
  }, "plain"));
  const help = element("p", matrix
    ? "Одна строка на путь к конкретному случаю. Итог относится к этому случаю. Ссылка правила указывает его основание."
    : "Отсутствие связи в этих источниках не доказывает отсутствие контроля. Планы и ссылки на обзоры не считаются запусками.",
    "note");
  if (matrix) help.append(" Модуль берётся из карты текущего пункта. В фильтре только пробелы этих цепочек. ",
    jump("Все пробелы ↗", "#analytics/gaps"));
  parent.append(help, panel, heading, body);
  function draw() {
    const module = mod.field.value && modules[mod.field.value];
    const typeId = type.field.value;
    const matches = items.filter(item => {
      const subjects = matrix ? item.subjects : [item];
      const mapped = matrix ? item.clause?.modules : subjectModules.get(item);
      return (!module || mapped?.includes(module)) &&
        (!typeId || subjects.some(row => gaps.get(row).has(typeId)));
    });
    heading.textContent = (matrix ? "Цепочек · " : "Записей · ") + matches.length + " из " + items.length;
    body.replaceChildren();
    if (matches.length) {
      const labels = matrix ? ["Угроза", "Риск", "Требование", "Правило", "Проверка", "Свидетельство"] :
        ["ID", "Раздел", "Название", "Причина", "Источник"];
      const {box, add} = simpleTable(labels, matrix ? "Матрица трассируемости" : "Пробелы покрытия");
      for (const item of matches) {
        if (matrix) matrixRow(add, item);
        else gapRow(add, item, typeId);
      }
      body.append(box);
    } else body.append(element("p", "Подходящих записей в снимке нет.", "empty"));
    rememberControls();
  }
  mod.field.onchange = draw;
  type.field.onchange = draw;
  restoreControls(panel);
  draw();
  const exceptions = metrics.get("exceptions").items;
  const note = element("p", "Основание и срок действующих исключений приводятся в карточках. " +
    "Исключение снимает только указанный пробел и не означает успешную проверку. ", "note");
  if (exceptions.length) note.append(metricLink("exceptions", "Решения в снимке · " + exceptions.length));
  else note.append("Нет структурированных решений для расчёта. ");
  if (lookup("EXCEPTIONS")) note.append(recordLink(lookup("EXCEPTIONS"), "Реестр исключений", "", "source"));
  parent.append(note);
}

const analyticsSections = new Map([
  ["matrix", "Матрица трассируемости"], ["gaps", "Пробелы покрытия"],
  ["coverage", "Покрытие"], ["compare", "Сравнение снимков"]
]);
function renderAnalytics(section) {
  const parent = byId("content");
  const tabs = element("nav", "", "tabs");
  tabs.setAttribute("aria-label", "Виды аналитики");
  for (const [key, name] of analyticsSections) {
    const link = jump(name, "#analytics/" + key, "tab");
    if (section === key) link.setAttribute("aria-current", "page");
    tabs.append(link);
  }
  parent.replaceChildren(element("h1", "Аналитика"), tabs);
  if (section === "coverage") parent.append(coveragePanel(), moduleBars());
  else if (section === "compare") renderComparison(parent);
  else analyticsPanel(parent, section === "matrix");
}

function checkedSubjects(item) {
  const cases = direct(item, "Case", ["observation"]);
  const clauses = item.checkedRequirement ? [lookup(item.checkedRequirement)] :
    unique(cases.flatMap(test => direct(test, "Requirement", ["planned case"])));
  const rules = item.checkedRule ? [lookup(item.checkedRule)] :
    unique(clauses.flatMap(clause => direct(clause, "Rule", ["basis"])));
  return {cases, clauses, rules};
}
function checksTable(items, mode) {
  const planned = mode === "plan";
  const {box, add} = simpleTable(planned
    ? ["Случай", "Способ или план", "Требование", "Правило", "Итог", "Наблюдения"]
    : ["Дата и версия", "Свидетельство", "Требование", "Правило", "Итог", "Находки"], "Результаты проверок");
  for (const item of items) {
    if (planned) {
      const rules = direct(item, "Rule");
      add(recordLink(item), item.title, linksFor(direct(item, "Requirement"), "Нет ссылки"),
        linksFor(rules, item.method === "manual" ? "Вручную" : "Нет ссылки"),
        resultWithBasis(item), linksFor(direct(item, "Evidence", ["observation"]), "Нет", "evidence"));
      continue;
    }
    const {cases, clauses, rules} = checkedSubjects(item);
    const date = element("div", item.date || "Нет даты", "column-list");
    date.append(versionText(vsVersion(item)));
    const evidence = element("div", "", "column-list");
    evidence.append(recordLink(item, item.title, "", "evidence"));
    if (cases.length) evidence.append(linksFor(cases));
    const result = element("div", "", "column-list");
    result.append(mode === "reviews" ? tag(item.status) : tag(outcome(item)));
    if (item.scope) result.append(element("small", item.scope));
    result.append(badge(item));
    const linked = direct(item, "Finding", ["verification result", "review observation"]);
    const findings = element("div", "", "column-list");
    if (linked.length) findings.append(linksFor(linked));
    for (const [relation, label] of [["mentions", "Только упомянуты"], ["assessment", "Исходная оценка"]]) {
      const refs = direct(item, "Finding", [relation]);
      if (refs.length) findings.append(element("small", label), linksFor(refs));
    }
    if (!findings.childElementCount) findings.append(element("span", "Нет ссылки", "muted"));
    add(date, evidence, linksFor(clauses, "Нет пункта"), linksFor(rules, "Нет ссылки"), result, findings);
  }
  return box;
}

function renderChecks() {
  const parent = byId("content");
  const bar = element("div", "", "bar");
  bar.append(element("h1", "Результаты проверок"), jump("Сравнить версии и регрессии →", "#analytics/compare"));
  const filters = element("div", "", "filters box controls");
  const mode = selectControl("checks-mode", "Уровень", [
    ["observations", "Наблюдения и запуски"], ["plan", "Все случаи и методы"], ["reviews", "Обзоры и решения по проекту"]
  ], null);
  const result = selectControl("checks-result", "Итог", ["PASS", "FAIL", "ERROR", "NOT_RUN", "UNKNOWN", "OBSERVED"]
    .map(key => [key, display(key)]), "Все итоги");
  const query = element("input");
  query.type = "search";
  query.autocomplete = "off";
  query.id = "checks-query";
  query.placeholder = "Случай, правило, требование или версия";
  query.setAttribute("aria-label", query.placeholder);
  const body = element("div");
  function draw() {
    const plan = mode.field.value === "plan";
    const reviews = mode.field.value === "reviews";
    result.label.hidden = reviews;
    const source = plan ? group("Case") : group("Evidence").filter(row =>
      Boolean(row.outcome || row.status === "Case review") !== reviews);
    const needle = normalize(query.value.trim());
    const filtered = source.filter(row => {
      if (!reviews && result.field.value && outcome(row) !== result.field.value) return false;
      if (!needle) return true;
      const related = plan ? [] : Object.values(checkedSubjects(row)).flat();
      return searchIndex.get(row).includes(needle) ||
        [...related.map(r => r.id), ...edgesOf(row).map(edge => edge.target)].some(id => normalize(id).includes(needle));
    });
    filtered.sort((a, b) => collator.compare(b.date ?? "", a.date ?? ""));
    const title = element("h2", "Найдено " + filtered.length + " из " + source.length);
    title.setAttribute("role", "status");
    body.replaceChildren(title, filtered.length ? checksTable(filtered, mode.field.value) :
      element("p", "Нет записей с такими условиями.", "empty"));
    rememberControls();
  }
  mode.field.onchange = result.field.onchange = query.oninput = draw;
  filters.append(query, mode.label, result.label, action("Сбросить все условия", () => {
    query.value = result.field.value = "";
    mode.field.value = "observations";
    draw();
  }, "plain"));
  parent.replaceChildren(bar, element("p", "История в пределах снимка. Указаны связанные пункты и правила. " +
    "Итог относится к области наблюдения. Отсутствие сведений о запуске и явно невыполненная проверка различаются.", "note"), filters, body);
  restoreControls(filters);
  draw();
}
