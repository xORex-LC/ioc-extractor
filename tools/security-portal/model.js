"use strict";

// Only the generated snapshot participates in search, totals and navigation.
const byId = id => document.getElementById(id);
const snapshot = JSON.parse(byId("data").textContent);
const {rows, documents} = snapshot;
const restricted = snapshot.audience === "private";
const edition = snapshot.edition;
const kinds = new Map(Object.entries({
  Module: "Модули", Asset: "Активы", Threat: "Угрозы", Risk: "Риски",
  Requirement: "Требования", Rule: "Правила", Case: "Проверочные случаи",
  Evidence: "Свидетельства", Finding: "Находки", Objective: "Цели", Boundary: "Границы доверия",
  Operation: "Операции", Decision: "Решения", Overview: "Документы"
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
  related: "связь", duplicate: "дубликат", assessment: "исходная оценка",
  mentions: "упоминание в наблюдении", "checked clause": "проверенный пункт",
  "verification result": "результат проверки", "rule result": "проверенное правило",
  "completion criterion": "критерий закрытия", "review clause": "пункт из наблюдения",
  "review observation": "наблюдение по находке"
}));
const confirmations = new Map(Object.entries({
  expired: "Срок истёк", current: "Ревизия совпадает", stale: "Другая ревизия", draft: "Проект",
  reference: "Справочная запись", recorded: "Сверить основание", unknown: "Нет подтверждения", "not-applicable": "Неприменимо"
}));

const labels = new Map(Object.entries({
  ...Object.fromEntries(confirmations), ...Object.fromEntries(kinds),
  Critical: "Критический", High: "Высокий", Medium: "Средний", Low: "Низкий",
  Draft: "Проект", Accepted: "Принято", Agreed: "Согласовано", "Partially agreed": "Согласовано частично",
  "G01 agreed": "Согласовано только G01", "General rules": "Общие правила",
  "Technology-specific rules": "Для отдельных технологий", "Edition 1 · in force": "Редакция 1 действует",
  "Planned check": "Запланировано", "Check method": "Способ проверки", "Module map": "Карта модулей",
  Reference: "Справочная запись", "Risk assessment": "Оценка риска", Scenario: "Сценарий",
  Objective: "Цель защиты", "Case review": "Наблюдение", Review: "Обзор проверки",
  "Integration verification": "После интеграции", "Design Gate · FAIL": "Проект не прошёл проверку",
  "Design Gate · NOT VERIFIED": "Проект не проверен полностью",
  open: "Открыта", closed: "Закрыта", deferred: "Отложена", partial: "Частично устранена",
  qualification: "На оценке", "out-of-scope": "Вне области", "Out of scope": "Вне области",
  applicable: "Применимо", excluded: "Неприменимо", implemented: "Реализовано", missing: "Не реализовано",
  PASS: "Пройдена", FAIL: "Не пройдена", ERROR: "Ошибка выполнения",
  NOT_RUN: "Не выполнялась", UNKNOWN: "Нет данных о запуске", OBSERVED: "Без общего вердикта",
  manual: "Ручная проверка", automatic: "Автоматическая проверка", "See source": "См. источник"
}));
const colors = new Map([
  ["danger", ["Critical", "FAIL", "ERROR", "Design Gate · FAIL", "P0"]],
  ["high", ["High", "stale", "expired", "P1", "missing"]],
  ["attention", ["Medium", "Draft", "partial", "Partially agreed", "Design Gate · NOT VERIFIED"]],
  ["success", ["PASS"]],
  ["info", ["open", "qualification", "Agreed", "Accepted", "current", "Planned check", "implemented"]]
].flatMap(([color, keys]) => keys.map(key => [key, color])));
const collator = new Intl.Collator("ru", {numeric: true, sensitivity: "base"});
const unique = items => [...new Set(items)];
const display = (value, field) => {
  if (!value) return "Нет данных";
  if (field === "implementation" && value === "partial") return "Частично";
  if (value === "unknown" && !["confirmation", "resultConfirmation"].includes(field)) return "Не определено";
  return labels.get(value) ?? value;
};
function element(tag, text = "", className = "") {
  const part = document.createElement(tag);
  part.textContent = text;
  if (className) part.className = className;
  return part;
}

function action(text, handler, className = "secondary") {
  const button = element("button", text, className);
  button.type = "button";
  button.onclick = handler;
  return button;
}

function jump(text, href, className = "") {
  const link = element("a", text, className);
  link.href = href;
  return link;
}

function tag(value, field) {
  const badge = element("span", display(value, field), "badge " + (colors.get(value) ?? "neutral"));
  if (value) badge.title = value;
  return badge;
}

function badge(row) {
  const primary = tag(row.confirmation, "confirmation");
  if (!row.dossier) return primary;
  const pair = element("span", "", "pair");
  const secondary = tag(row.dossier.confirmation, "confirmation");
  secondary.prepend("Досье · ");
  pair.append(primary, secondary);
  return pair;
}

function section(row) {
  return kinds.get(row.kind);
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


const addresses = new Map();
const closures = new Map();
const positions = new Map();
const groups = new Map([...kinds.keys()].map(kind => [kind, []]));
const group = kind => kind ? groups.get(kind) : rows;
for (const [position, row] of rows.entries()) {
  groups.get(row.kind).push(row);
  positions.set(row, position);
  for (const id of [row.id, ...(row.aliases ?? [])]) addresses.set(id.toLowerCase(), row);
  for (const id of row.resolvedFindings ?? []) closures.set(id.toLowerCase(), row);
}
const lookup = id => addresses.get(id.toLowerCase());
const edgesOf = row => [row.links, row.incoming].flat();
function direct(row, kind, relations = []) {
  return unique(edgesOf(row).filter(edge => !relations.length || relations.includes(edge.kind))
    .map(edge => lookup(edge.target)).filter(item => item.kind === kind));
}

function origin(row, edge) {
  if (!row.dossier) return row.source.startsWith("registry/") ? "Досье" : "Проект";
  const owns = basis => basis.links.some(link => link.target === edge.target && link.kind === edge.kind);
  return [owns(row.publicBasis) && "Проект", owns(row.dossier) && "Досье"].filter(Boolean).join(" и ");
}

// Group by typed destination and retain every direction and source for that pair.
const groupsByRow = new Map(rows.map(row => [row, new Map()]));
function relate(row, item, reason) {
  const kindsOfRow = groupsByRow.get(row);
  if (!kindsOfRow.has(item.kind)) kindsOfRow.set(item.kind, new Map());
  const group = kindsOfRow.get(item.kind);
  if (!group.has(item)) group.set(item, new Set());
  group.get(item).add(reason);
}
function bridge(row, item, reason) {
  relate(row, item, reason);
  relate(item, row, reason);
}
function related(row, kind) {
  return [...(groupsByRow.get(row).get(kind)?.keys() ?? [])];
}
for (const row of rows) {
  for (const edge of row.links) {
    const item = lookup(edge.target);
    const label = edge.kind.startsWith("via ") ? "через пункт " + edge.kind.slice(4)
      : relationsRU.get(edge.kind) ?? edge.kind;
    const source = origin(row, edge) + " · " + label;
    relate(row, item, "→ " + source);
    relate(item, row, "← " + source);
  }
}

// Explicit, bounded paths. Never cross an entire operation to assign its
// findings, tests or implementation to every clause.
function matrixAssets(threat, risk) {
  if (!risk) return direct(threat, "Asset", ["matrix"]);
  return threat.riskAssets[risk.id].map(lookup);
}
function riskClauses(risk) {
  return direct(risk, "Requirement", ["requirement", "matrix"]);
}
for (const threat of group("Threat")) {
  for (const risk of direct(threat, "Risk", ["matrix"])) {
    for (const asset of matrixAssets(threat, risk)) {
      bridge(asset, risk, "Через " + threat.id);
      for (const clause of riskClauses(risk)) {
        bridge(asset, clause, "Через " + threat.id + " → " + risk.id);
        bridge(threat, clause, "Через " + risk.id);
        const modules = direct(clause, "Module", ["implementation map"]);
        const via = direct(clause, "Operation", ["clause"]);
        const context = modules.length ? [] : via.flatMap(op => direct(op, "Module", ["implementation map"]));
        for (const mod of [...modules, ...context]) {
          const note = modules.length ? "Карта пункта " + clause.id : "Контекст операции " + via[0].id;
          bridge(asset, mod, note + " · " + risk.id);
          bridge(threat, mod, note + " · " + risk.id);
          bridge(risk, mod, note);
        }
      }
    }
  }
}
for (const finding of group("Finding")) {
  for (const risk of direct(finding, "Risk", ["matrix reference"])) {
    for (const asset of related(risk, "Asset")) bridge(finding, asset, "Через матрицу · " + risk.id);
    for (const clause of riskClauses(risk)) {
      bridge(finding, clause, "Контекст риска " + risk.id);
    }
  }
}

const subjectModules = new Map(rows.map(row => [row, unique([...(row.modules ?? []),
  ...related(row, "Module").flatMap(mod => mod.modules)])]));
for (const kind of ["Case", "Rule", "Evidence"]) {
  for (const row of group(kind)) {
    const clauses = direct(row, "Requirement", ["basis", "planned case", "checked clause"]);
    subjectModules.set(row, unique([...subjectModules.get(row), ...clauses.flatMap(item => subjectModules.get(item))]));
  }
}

function outcome(row) {
  if (row.outcome) return row.outcome;
  return row.kind === "Evidence" && row.status === "Case review" ? "OBSERVED" : "UNKNOWN";
}
function resultWithBasis(row) {
  const verdict = tag(outcome(row));
  const state = row.kind === "Evidence" ? row.confirmation : row.resultConfirmation;
  if (!state || !row.outcome) return verdict;
  const group = element("div", "", "column-list");
  group.append(verdict, tag(state, "confirmation"));
  return group;
}
function plans(row) {
  return direct(row, "Case", ["planned case"]);
}
function hasPlan(row) {
  return row.method === "manual" || plans(row).length > 0;
}
function applies(row) {
  return row.applicability === "applicable";
}
function implemented(row) {
  return applies(row) && row.implementation === "implemented";
}
function expired(row) {
  return [row.confirmation, row.dossier?.confirmation].some(s => s === "expired" || s === "stale");
}
function exceptionFor(row, category) {
  return row.exception?.active && row.exception.gap === category;
}
function latestObservations(items) {
  if (items.length <= 1 || items.some(item => !item.date)) return items;
  const stamp = items.reduce((day, item) => item.date > day ? item.date : day, "");
  return items.filter(item => item.date === stamp);
}
function caseObservations(check, clause) {
  return direct(check, "Evidence", ["observation"]).filter(item =>
    (!item.checkedCase || item.checkedCase === check.id) &&
    (!item.checkedRequirement || item.checkedRequirement === clause.id));
}
function observations(row) {
  return unique(plans(row).flatMap(check => caseObservations(check, row)));
}

const gapNames = new Map(Object.entries({
  threat: "Активы без угроз", assetModule: "Активы без пути к модулю",
  risk: "Угрозы без оценки риска", treatment: "Риски без требуемых мер",
  riskClause: "Риски без связи с требованием",
  implementation: "Нет сведений о полной реализации", proof: "Недостаточно подтверждения",
  plan: "Нет способа проверки", execution: "Нет результата проверки правила",
  stale: "Другая ревизия или истёкший срок", clause: "Находки без требования",
  unresolved: "Ссылки за пределами снимка", applicability: "Не определена применимость"
}));
const gaps = new Map();
function inspect(row) {
  const reasons = new Map();
  function add(code, text) {
    if (!exceptionFor(row, code)) reasons.set(code, text);
  }
  if (row.kind === "Asset" && !related(row, "Threat").length) add("threat", "В матрице нет угрозы актива.");
  if (row.kind === "Asset" && !related(row, "Module").length) {
    add("assetModule", "Нет пути к модулю через карту реализации пункта или его операции.");
  }
  if (row.kind === "Threat" && !related(row, "Risk").length) add("risk", "Угроза без связанного риска.");
  if (row.kind === "Risk" && row.treatmentRequired && !row.accepted && !row.treatment) {
    add("treatment", "Назначение мер обязательно, сведения о них отсутствуют.");
  }
  if (row.kind === "Risk" && !row.accepted && !riskClauses(row).length) {
    add("riskClause", "Нет прямой ссылки на пункт требования. Сверьте условия и меры в источнике.");
  }
  if (row.kind === "Requirement") {
    if (row.applicability === "unknown") add("applicability", "Нет решения о применимости пункта.");
    if (applies(row) && !implemented(row)) add("implementation", "Реализация · " + display(row.implementation, "implementation"));
    if (implemented(row) && !row.confirmed) add("proof", "Нет полного набора успешных обязательных проверок этой версии.");
    if (row.applicability !== "excluded" && !hasPlan(row)) add("plan", "Не указан ни случай, ни ручной способ проверки.");
  }
  if (row.kind === "Rule" && !["excluded", "Out of scope"].includes(row.applicability)
      && ["UNKNOWN", "NOT_RUN"].includes(outcome(row))) {
    add("execution", row.outcome === "NOT_RUN" ? "Явно указано отсутствие запуска." :
      "Способ проверки описан. Отдельный результат для правила не указан.");
  }
  if (expired(row)) add("stale", [row, row.dossier].filter(item => item && ["expired", "stale"].includes(item.confirmation))
    .map(item => (item === row ? "Основание" : "Досье") + " · " + display(item.confirmation)).join(" / "));
  if (row.kind === "Finding" && row.status !== "out-of-scope"
      && !related(row, "Requirement").length) {
    add("clause", "Не найдено ни прямой связи с пунктом, ни перехода к нему через связанный риск.");
  }
  const missing = unique([...(row.unresolved ?? []), ...(row.dossier?.unresolved ?? [])]);
  if (missing.length) add("unresolved", "Пункты вне снимка · " + missing.join(", "));
  return reasons;
}
for (const row of rows) gaps.set(row, inspect(row));

const metrics = new Map();
function measure(key, kind, title, predicate, hint, color = "") {
  metrics.set(key, {key, kind, title, items: group(kind).filter(predicate), hint, color});
}
measure("critical", "Risk", "Критические оценки", row => row.rating === "Critical",
  "Первая текущая оценка в реестре. Условные прогнозы исключены.", "danger");
measure("high", "Risk", "Высокие оценки", row => row.rating === "High",
  "Исходная оценка. Факт принятия и состояние обработки требуют сверки.", "high");
measure("urgent", "Finding", "Находки P0", row => row.priority === "P0" && row.status !== "closed",
  "Назначенный приоритет открытой работы. Предложенный приоритет не учитывается.", "high");
measure("severe", "Finding", "Критические находки", row => row.severity === "Critical",
  "Среди записей с опубликованной оценкой критичности.", "danger");
measure("failed", "Evidence", "Неуспешные проверки", row => row.outcome === "FAIL",
  "Явный неуспешный результат в границах наблюдения. Решение по проекту считается отдельно.", "danger");
measure("old", "", "Устаревшие основания", expired, "У записи или её досье указана другая ревизия либо истёк срок.", "attention");
measure("total", "Requirement", "Всего требований", () => true, "Включая проекты.");
measure("applies", "Requirement", "Применимы", applies, "Есть явное решение о применимости.");
measure("unknown", "Requirement", "Применимость неизвестна", row => row.applicability === "unknown",
  "Источник не даёт решения о применимости пункта.", "attention");
measure("implemented", "Requirement", "Реализованы", implemented, "Среди применимых.");
measure("confirmed", "Requirement", "Подтверждены", row => row.confirmed, "Среди реализованных и применимых.", "success");
measure("unproven", "Requirement", "Без подтверждения", row => implemented(row) && !row.confirmed,
  "Среди реализованных и применимых.", "attention");
measure("observed", "Requirement", "Есть наблюдения", row => observations(row).length > 0,
  "Хотя бы один запланированный случай имеет отдельное наблюдение. Это не доля успешных проверок.");
measure("design", "Evidence", "Отклонены на проверке проекта", row => row.status === "Design Gate · FAIL",
  "Рекомендации по проекту, отдельно от результатов выполнения.");
measure("deviations", "", "Записи с пробелами", row => gaps.get(row).size > 0,
  "Уникальные записи по всем причинам.");
measure("exceptions", "", "Действующие исключения", row => row.exception?.active,
  "Только подтверждённые решения, относящиеся к этому пункту и области.");
function recentActivity(row) {
  const primary = row.publicBasis ?? row;
  const sources = [{record: primary, title: row.title, label: row.source.startsWith("registry/") ? "Досье" : "Проект"}];
  if (row.dossier) sources.push({record: row.dossier, title: row.dossier.title, label: "Досье"});
  for (const source of sources) {
    source.date = [source.record.date, source.record.eventDate].filter(v => /^\d{4}-\d\d-\d\d$/.test(v)).sort().at(-1);
  }
  const date = sources.map(item => item.date).filter(Boolean).sort().at(-1);
  return {date, sources: sources.filter(item => date && item.date === date)};
}
const activity = new Map(rows.map(row => [row, recentActivity(row)]));
const recentDate = row => activity.get(row).date;
function activityTitle(row, source) {
  return (row.dossier ? source.label + " · " : "") + source.title;
}
measure("recent", "", "Датированные записи", row => recentDate(row), "Дата события в источнике. Для изменений между версиями выберите два снимка.");

const fieldLabels = new Map(Object.entries({
  module: "Модуль", status: "Статус", priority: "Приоритет", severity: "Критичность",
  area: "Область", library: "Библиотека", operation: "Операция", confirmation: "Подтверждение",
  applicability: "Применимость", implementation: "Реализация", rating: "Оценка риска",
  projection: "Прогноз", stride: "Категория STRIDE", outcome: "Итог проверки",
  resultConfirmation: "Актуальность результата", gap: "Тип пробела"
}));
function values(row, field) {
  if (field === "status" && ["Objective", "Asset", "Module", "Boundary", "Overview", "Risk", "Threat"].includes(row.kind)) return [];
  const many = {module: subjectModules.get(row), library: row.libraries, operation: row.operations,
    gap: [...gaps.get(row).keys()], confirmation: [row.confirmation, row.dossier?.confirmation]};
  if (field === "outcome") return ["Evidence", "Requirement", "Case", "Rule"].includes(row.kind) ? [outcome(row)] : [];
  return unique((many[field] ?? [row[field]]).filter(Boolean));
}
function fieldLabel(value, field) {
  if (field === "gap") return gapNames.get(value);
  if (field === "module") return value.split("/").at(-1);
  return display(value, field);
}
const domains = new Map();
function choices(kind, key) {
  if (!domains.has(kind + key)) {
    const set = unique(group(kind).flatMap(row => values(row, key)));
    set.sort((a, b) => collator.compare(fieldLabel(a, key), fieldLabel(b, key)));
    domains.set(kind + key, set);
  }
  return domains.get(kind + key);
}

function searchable(row) {
  const history = [...(row.publicBasis?.history ?? []), ...(row.history ?? [])].flatMap(event => Object.values(event));
  const terms = [...fieldLabels.keys()].flatMap(key => values(row, key).flatMap(v => [v, fieldLabel(v, key)]));
  return normalize([
    row.id, ...(row.aliases ?? []), row.title, row.body, row.evidence, row.evidenceAt, row.decision,
    row.observation, row.publishedHistory, ...Object.values(row.publicBasis ?? {}), ...Object.values(row.dossier ?? {}),
    row.date, row.baseline, row.profile, row.owner, row.proposedPriority, row.source, row.anchor, row.searchText,
    row.scope, row.resultScope, row.resultDate, row.resultVersion, row.implementationNote, row.treatmentNote, ...(row.triggers ?? []),
    ...(row.resolvedFindings ?? []), ...history, section(row), ...terms
  ].filter(v => typeof v === "string").join("\n"));
}
const searchIndex = new Map(rows.map(row => [row, searchable(row)]));
