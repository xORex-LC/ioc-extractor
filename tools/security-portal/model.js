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
  "summary of": "сводка того же опыта",
  "plan reference": "ссылка из плана", "review context": "материалы к случаю",
  "referenced by review": "упоминание в обзоре", requirement: "требование", review: "обзор",
  "review reference": "ссылка в обзоре", "review section": "раздел обзора", scope: "область",
  section: "раздел", verification: "проверка", publicId: "открытая запись",
  refines: "уточнение", partial: "частичное соответствие", depends: "зависимость",
  related: "связь", duplicate: "дубликат", assessment: "исходная оценка",
  mentions: "упоминание в наблюдении", "checked clause": "проверенный пункт",
  "verification result": "результат проверки", "rule result": "проверенное правило",
  "completion criterion": "критерий закрытия", "review clause": "пункт из наблюдения",
  "review observation": "наблюдение по находке", "observed clause": "наблюдаемый пункт",
  integrates: "после локальной проверки"
}));
const confirmations = new Map(Object.entries({
  expired: "Срок истёк", current: "Ревизия совпадает", stale: "Другая ревизия", draft: "Проект",
  reference: "Справочная запись", recorded: "Сверить основание", unknown: "Нет подтверждения", "not-applicable": "Неприменимо"
}));

const labels = new Map(Object.entries({
  ...Object.fromEntries(confirmations), ...Object.fromEntries(kinds),
  Critical: "Критический", High: "Высокий", Medium: "Средний", Low: "Низкий",
  "initial-rating": "Исходная оценка", "provisional-rating": "Предварительная оценка",
  "proposed-rating": "Предложенная оценка", "future-scenario": "Будущий сценарий",
  fixture: "Локальная проверка вне целевой среды", comparison: "Сравнение без проверки основного условия",
  summary: "Пересказ другого протокола",
  dependency: "Условие из другого случая",
  assertions: "Разбор тестов", host: "Условия на хосте", tabletop: "Разбор на бумаге",
  readout: "Срок и статус без проверки классификации и уведомления",
  control: "Контроль без повторного ввода истёкшей строки",
  configuration: "Проверка настроек", inspection: "Анализ исходников", advisory: "Сверка с бюллетенем",
  "Case analysis": "Разбор без исполнения случая",
  forecast: "Условный прогноз", unaccepted: "Остаточный риск не принят",
  Draft: "Проект", Accepted: "Принято", Agreed: "Согласовано", "Partially agreed": "Согласовано частично",
  "G01 agreed": "Согласовано только G01", "General rules": "Общие правила",
  "Technology-specific rules": "Для отдельных технологий", "Edition 1 · in force": "Редакция 1 действует",
  "Planned check": "Запланировано", "Check method": "Способ проверки", "Module map": "Карта модулей",
  Reference: "Справочная запись", "Risk assessment": "Оценка риска", Scenario: "Сценарий",
  Objective: "Цель защиты", "Case review": "Наблюдение", Review: "Обзор проверки",
  "Local verification": "Локальная проверка", "Integration verification": "После интеграции",
  "Design Gate · FAIL": "Проект не прошёл проверку",
  "Design Gate · NOT VERIFIED": "Проект не проверен полностью", "Design Gate · PASS": "Проект прошёл проверку",
  "Conditional design · FAIL": "Ожидаемый отказ при утверждении", "Joint design · FAIL": "Общий проект не прошёл проверку",
  "Joint design · NOT VERIFIED": "Общий проект не проверен полностью", "Joint design · PASS": "Общий проект прошёл проверку",
  "Activation · NOT VERIFIED": "Включение не проверено полностью", "Activation · FAIL": "Включение не прошло проверку",
  "Activation · PASS": "Включение прошло проверку",
  "Design Gate · PASS WITH EXCEPTIONS": "Проект прошёл проверку с исключениями",
  "Joint design · PASS WITH EXCEPTIONS": "Общий проект прошёл проверку с исключениями",
  "Activation · PASS WITH EXCEPTIONS": "Включение прошло проверку с исключениями",
  open: "Открыта", closed: "Закрыта", deferred: "Отложена", partial: "Частично устранена",
  qualification: "На оценке", "out-of-scope": "Вне области", "Out of scope": "Вне области",
  applicable: "Применимо", excluded: "Неприменимо", implemented: "Реализовано", missing: "Не реализовано",
  PASS: "Пройдена", FAIL: "Не пройдена", ERROR: "Ошибка выполнения",
  NOT_RUN: "Не выполнялась", UNKNOWN: "Нет данных о запуске", OBSERVED: "Наблюдение без вердикта",
  AMBIGUOUS: "Последний итог неоднозначен",
  manual: "Ручная проверка", automatic: "Автоматическая проверка", "See source": "См. источник"
}));
const colors = new Map([
  ["danger", ["Critical", "FAIL", "ERROR", "Design Gate · FAIL", "Joint design · FAIL", "Activation · FAIL", "P0"]],
  ["high", ["High", "stale", "expired", "P1", "missing"]],
  ["attention", ["Medium", "Draft", "partial", "Partially agreed", "Design Gate · NOT VERIFIED",
    "Design Gate · PASS WITH EXCEPTIONS", "Joint design · PASS WITH EXCEPTIONS", "Activation · PASS WITH EXCEPTIONS",
    "Conditional design · FAIL", "Joint design · NOT VERIFIED", "Activation · NOT VERIFIED"]],
  ["success", ["PASS", "Design Gate · PASS", "Joint design · PASS", "Activation · PASS"]],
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

// Use only the alphabet from this page's builder. An imported file may not
// supply a matching policy. Full Unicode folding includes one-to-many mappings.
const alphabet = snapshot.identifierRules;
const reserved = new Set(alphabet.reserved);
const folds = new Map(alphabet.folds);
const escapePoint = point => "\\u{" + point.toString(16) + "}";
const wordRanges = alphabet.ranges.map(([a, b]) =>
  escapePoint(a) + (a === b ? "" : "-" + escapePoint(b))).join("");
const addressPattern = new RegExp("^(?![.-])[" + wordRanges + ".-]+$", "u");
const foldPattern = new RegExp("[" + [...folds.keys()].map(c => escapePoint(c.codePointAt(0))).join("") + "]", "gu");
const foldText = text => text.replace(foldPattern, char => folds.get(char));
function idKey(text) {
  if (typeof text !== "string" || text.length > 120 || !addressPattern.test(text)) return null;
  const key = foldText(text);
  return reserved.has(key) ? null : key;
}
function normalize(text) {
  // Free-text search is more permissive than address resolution.
  return foldText(text.normalize("NFC")).replaceAll("ё", "е");
}


const addresses = new Map();
const closures = new Map();
const positions = new Map();
const groups = new Map([...kinds.keys()].map(kind => [kind, []]));
const group = kind => kind ? groups.get(kind) : rows;
for (const [position, row] of rows.entries()) {
  groups.get(row.kind).push(row);
  positions.set(row, position);
  for (const id of [row.id, ...(row.aliases ?? [])]) addresses.set(idKey(id), row);
  for (const id of row.resolvedFindings ?? []) closures.set(idKey(id), row);
}
const lookup = id => addresses.get(idKey(id));
const resolveRecord = id => lookup(id) ?? closures.get(idKey(id));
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

// A passage and a verdict can have different subjects. Never use navigation
// bridges to infer a successful check or to transfer a verdict between cases.
for (const clause of group("Requirement")) {
  for (const check of plans(clause)) {
    for (const item of caseObservations(check, clause)) {
      if (item.caseNotes?.[check.id]) bridge(clause, item, "Частичное наблюдение · " + check.id);
    }
  }
}

const subjectModules = new Map(rows.map(row => [row, unique([...(row.modules ?? []),
  ...related(row, "Module").flatMap(mod => mod.modules)])]));
for (const kind of ["Case", "Rule", "Evidence"]) {
  for (const row of group(kind)) {
    const clauses = direct(row, "Requirement", ["basis", "planned case", "checked clause", "observed clause"]);
    subjectModules.set(row, unique([...subjectModules.get(row), ...clauses.flatMap(item => subjectModules.get(item))]));
  }
}

function resultSubject(row) {
  return ["Requirement", "Case", "Rule"].includes(row.kind) ||
    row.kind === "Evidence" && ["Case review", "Local verification", "Integration verification"].includes(row.status);
}
function outcome(row) {
  if (!resultSubject(row)) return "not-applicable";
  if (row.outcome && row.outcome !== "UNKNOWN") return row.outcome;
  if (row.latest?.length > 1) return "AMBIGUOUS";
  if (row.kind === "Evidence" && row.status === "Case review") return "OBSERVED";
  // A comparison record belongs only to its own validated graph.
  if (row.edges) return row.hasObservation ? "OBSERVED" : "UNKNOWN";
  if (row.kind === "Requirement" && observations(row).length) return "OBSERVED";
  if (row.kind === "Case" && direct(row, "Evidence", ["observation"]).length) return "OBSERVED";
  return "UNKNOWN";
}
function resultWithBasis(row) {
  const verdict = tag(outcome(row));
  const state = row.kind === "Evidence" ? row.confirmation : row.resultConfirmation;
  if (!state || !row.outcome) return verdict;
  const group = element("div", "", "column-list");
  group.append(verdict, tag(state, "confirmation"));
  if (row.caseNotes && row.checkedRequirement) group.append(element("small", "Только " + row.checkedRequirement));
  if (row.kind === "Case" && row.latest?.length === 1 && direct(row, "Requirement", ["planned case"]).length > 1) {
    const subject = lookup(row.latest[0]).checkedRequirement;
    group.append(element("small", subject ? "Последний итог · " + subject : "Итог без привязки к пункту"));
  }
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
function integrates(after, before) {
  return after.status === "Integration verification" && before.status === "Local verification" &&
    after.checkedCase && after.checkedRequirement && after.source &&
    after.outcome === "PASS" && before.outcome === "PASS" && after.evidenceAt && before.baseline && !before.evidenceAt &&
    ["source", "scope", "checkedCase", "checkedRequirement", "checkedRule"].every(key => after[key] === before[key]) &&
    (after.edges ? after.edges.some(([type, id]) => type === "integrates" && id === before.id) :
      after.links.some(edge => edge.kind === "integrates" && edge.target === before.id));
}
function latestObservations(items) {
  if (items.length <= 1 || items.some(item => !item.date)) return items;
  const stamp = items.reduce((day, item) => item.date > day ? item.date : day, "");
  const sameDay = items.filter(item => item.date === stamp);
  if (sameDay.length === 2) {
    const [first, second] = sameDay;
    if (integrates(first, second)) return [first];
    if (integrates(second, first)) return [second];
  }
  return sameDay;
}
function observedSubjects(item, check) {
  const part = item.caseNotes?.[check.id];
  if (part) return part.clauses.map(lookup);
  if (item.checkedCase && item.checkedCase !== check.id) return [];
  if (item.checkedRequirement) return [lookup(item.checkedRequirement)];
  return direct(item, "Requirement", ["observed clause"]);
}
function partialFindings(note, clause) {
  if (note?.deviationClause && clause && note.deviationClause !== clause.id) return [];
  return (note?.deviations ?? []).map(lookup);
}
function caseObservations(check, clause) {
  return direct(check, "Evidence", ["observation"]).filter(item => observedSubjects(item, check).includes(clause));
}
function caseResult(check, clause, evidence) {
  const latest = latestObservations(evidence.filter(item =>
    item.checkedCase === check.id && item.checkedRequirement === clause?.id));
  const scoped = latest.length === 1 ? latest[0] : null;
  const value = latest.length > 1 ? "AMBIGUOUS" : scoped ? outcome(scoped) : evidence.length ? "OBSERVED" : "UNKNOWN";
  return {value, scoped};
}
// Split grouped evidence for display and filtering only. Preserve the single
// source ID, with a separate line for a verdict scoped to a clause alone.
function checkEntries(item, {requirement, finding} = {}) {
  const cases = direct(item, "Case", ["observation"]);
  const entries = [];
  if (item.caseNotes) {
    for (const check of cases) {
      const note = item.caseNotes[check.id];
      if (!note) continue;
      // One observation can cover several clauses while a recorded
      // deviation concerns just one. Scope it before deriving rules,
      // modules and the subjects shown on either side of the link.
      const clauses = finding && note.deviationClause && partialFindings(note).includes(finding)
        ? [lookup(note.deviationClause)] : observedSubjects(item, check);
      entries.push({item, cases: [check], clauses, value: "OBSERVED", partial: true});
    }
  }
  if (!item.caseNotes || item.outcome) {
    entries.push({item, cases: item.caseNotes ? cases.filter(check => check.id === item.checkedCase) : cases,
      value: outcome(item),
      clauses: item.checkedRequirement ? [lookup(item.checkedRequirement)] :
        unique(cases.flatMap(check => observedSubjects(item, check)))});
  }
  for (const entry of entries) {
    entry.rules = item.checkedRule && !entry.partial ? [lookup(item.checkedRule)] :
      unique(entry.clauses.flatMap(clause => direct(clause, "Rule", ["basis"])));
    entry.findings = findingGroups(entry);
    // A case can have a wider plan than the clauses exercised here.
    // Attribute modules only through those clauses, never the full plan.
    const basis = requirement ? entry.clauses.filter(row => row === requirement) : entry.clauses;
    entry.module = unique(basis.flatMap(row => subjectModules.get(row)));
    entry.operation = unique([...entry.cases, ...basis].flatMap(row => row.operations ?? []));
  }
  return entries;
}

// Use the very same finding links for the table and searches. A shared
// heading can name a deviation that applies to only one of its passages.
function findingGroups({item, cases, clauses, partial}) {
  const mentions = direct(item, "Finding", ["mentions"]);
  const assessment = direct(item, "Finding", ["assessment"]);
  const observations = direct(item, "Finding", ["review observation"]);
  const verdict = item.caseNotes ? observations.filter(row => row.id === item.scope) : observations;
  const passage = partial ? item.caseNotes[cases[0].id] : item.verdictText;
  const primary = partial ? partialFindings(passage) :
    [...verdict, ...direct(item, "Finding", ["verification result"])];
  if (partial && !item.checkedCase && clauses.some(row => row.id === item.checkedRequirement)) {
    primary.push(...verdict);
  }
  // Both the verdict and the partial observations have their own scope.
  // Whole-section links remain available in the evidence card.
  const mentionsHere = row => !passage || passage.findingReferences?.includes(row.id);
  return {primary: unique(primary), mentions: mentions.filter(mentionsHere),
    assessment: assessment.filter(mentionsHere)};
}

function passageTerms(entry) {
  const {item, cases, clauses, rules, partial} = entry;
  const findings = Object.values(entry.findings).flat();
  const note = partial ? item.caseNotes[cases[0].id] : null;
  const terms = note ? [note.en, note.ru, note.assessmentEn, note.assessmentRu, note.reference] :
    [item.scope, item.verdictText?.en, item.verdictText?.ru];
  const subject = item.title.split(" · ").slice(1).filter(part => !part.includes("FIND-")).join(" · ");
  return [item.id, item.date, item.baseline, subject, ...terms, ...entry.module, ...entry.operation,
    ...[...cases, ...clauses, ...rules, ...findings].map(row => row.id)];
}
// Resolve a full subject ID through its actual links. For example OPS-1
// cannot match OPS-10 by prefix, or C-01 by appearing in a B-03 caveat.
// A single observation can spell the case as B-03 in both translations.
function passageMatch(entry, words, exact, label) {
  const {item, value} = entry;
  if (item === exact || !words.length) return true;
  if (exact?.kind === "Finding") return Object.values(entry.findings).some(group => group.includes(exact));
  if (resultSubject(item)) {
    if (exact?.kind === "Case") return entry.cases.includes(exact);
    if (exact?.kind === "Requirement") return entry.clauses.includes(exact);
    if (exact?.kind === "Rule") return entry.rules.includes(exact);
  }
  const terms = [...passageTerms(entry), item.source, item.anchor, item.status, display(item.status),
    item.confirmation, display(item.confirmation, "confirmation"), value, display(value), section(item), label];
  if (!item.caseNotes) terms.push(searchIndex.get(item), ...edgesOf(item).map(edge => edge.target));
  const text = normalize(terms.filter(Boolean).join("\n"));
  return words.every(word => text.includes(word));
}
// A finding can be mentioned in one passage and absent from the verdict.
// Use the very same entries as the checks table, including on the way back.
function findingRelation(proof, finding, requirement) {
  const entries = checkEntries(proof, {requirement, finding}).filter(entry =>
    Object.values(entry.findings).some(group => group.includes(finding)));
  const directCheck = direct(proof, "Finding", ["verification result"]).includes(finding);
  const primary = entries.some(entry => entry.findings.primary.includes(finding));
  const assessment = entries.some(entry => entry.findings.assessment.includes(finding));
  const label = directCheck ? "Проверка находки" : primary ? "Наблюдение по находке" :
    assessment ? "Исходная оценка" : "Только упоминание";
  return passageResult(proof, entries, label);
}
function passageResult(proof, entries, label = "") {
  const subjects = unique(entries.flatMap(entry => [...entry.clauses, ...entry.cases])).map(row => row.id);
  const verdict = entries.find(entry => !entry.partial && proof.outcome);
  const results = unique(entries.map(entry => entry.value)).filter(value => value !== "not-applicable");
  return {entries, label, subjects, results, scoped: verdict?.item ?? null,
    value: verdict?.value ?? results[0] ?? "not-applicable"};
}
// Apply text and outcome to one observation before collapsing evidence IDs.
// Without a result filter an unscoped registry search still covers the full source.
function selectedPassages(row, state, words, exact) {
  if (row.kind !== "Evidence" || !resultSubject(row)) return null;
  const origin = state.from;
  const outcomes = state.filters.get("outcome");
  const finding = origin?.kind === "Finding" ? origin : exact?.kind === "Finding" ? exact : null;
  const isSubject = item => ["Case", "Requirement", "Rule"].includes(item?.kind);
  const subject = isSubject(exact);
  // A related list already has a subject, even when the user enters
  // ordinary words and leaves the outcome filter empty.
  const relatedSearch = isSubject(origin) && words.some(Boolean);
  const fields = row.caseNotes ? ["module", "operation"].filter(key => state.filters.has(key)) : [];
  if (!outcomes && !finding && !subject && !relatedSearch && !fields.length) return null;
  if (finding && !direct(row, "Finding").includes(finding)) return {entries: []};
  const requirement = [origin, exact].find(item => item?.kind === "Requirement");
  const relation = finding && findingRelation(row, finding, requirement);
  // Whole-document mentions are navigable in either direction. A subject
  // or observation filter always requires a passage satisfying it.
  if (relation && !outcomes && !fields.length && !subject && !isSubject(origin)) {
    if (finding === exact) return {...relation, finding, documentLink: true};
    if (!relation.entries.length && exact?.kind !== "Finding") return null;
  }
  const entries = relation?.entries ?? checkEntries(row, {requirement});
  const selected = entries.filter(entry => {
    if (outcomes && !outcomes.includes(entry.value)) return false;
    if (fields.some(key => !state.filters.get(key).some(value => entry[key].includes(value)))) return false;
    if (origin?.kind === "Case" && !entry.cases.includes(origin)) return false;
    if (origin?.kind === "Requirement" && !entry.clauses.includes(origin)) return false;
    if (origin?.kind === "Rule" && !entry.rules.includes(origin)) return false;
    return passageMatch(entry, words, exact, relation?.label);
  });
  return {...passageResult(row, selected, relation?.label), finding};
}
// The reverse link and the related-record table must use the same pair as
// the matrix. A different case may have supplied the record's latest result.
function relatedResult(row, origin) {
  if (!origin) return null;
  if ((row.kind === "Case" && origin.kind === "Requirement") ||
      (row.kind === "Requirement" && origin.kind === "Case")) {
    const [check, clause] = row.kind === "Case" ? [row, origin] : [origin, row];
    return caseResult(check, clause, caseObservations(check, clause));
  }
  const [proof, target] = row.kind === "Evidence" ? [row, origin] : [origin, row];
  if (proof.kind !== "Evidence" || !resultSubject(proof)) return null;
  if (row === proof && target.kind === "Finding") return findingRelation(proof, target);
  if ([proof.checkedCase, proof.checkedRequirement, proof.checkedRule].includes(target.id)) {
    return {value: outcome(proof), scoped: proof};
  }
  if ((target.kind === "Case" && direct(target, "Evidence", ["observation"]).includes(proof)) ||
      (target.kind === "Requirement" && observations(target).includes(proof))) {
    return {value: "OBSERVED", scoped: null};
  }
  return null;
}

function relatedVerdict(result) {
  if (result.results?.length === 0) return element("small", result.label + " · Вне проверяемого фрагмента");
  const value = result.scoped ? resultWithBasis(result.scoped) : tag(result.value);
  if (!result.entries) return value;
  const box = element("div", "", "column-list");
  if (result.label) box.append(element("small", result.label));
  box.append(value);
  if (!result.scoped && result.subjects.length && !result.label) {
    box.append(element("small", result.subjects.join(" · ")));
  }
  if (result.scoped?.checkedRequirement && !result.scoped.caseNotes) {
    box.append(element("small", "Итог по " + result.scoped.checkedRequirement));
  }
  for (const extra of result.results) {
    if (extra === result.value) continue;
    const cases = result.entries.filter(entry => entry.value === extra).flatMap(entry => entry.cases);
    box.append(tag(extra), element("small", cases.map(row => row.id).join(" · ")));
  }
  return box;
}
function observations(row) {
  return unique(plans(row).flatMap(check => caseObservations(check, row))).filter(item => item.outcome !== "NOT_RUN");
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
  "Первая оценка действующей схемы, включая предварительные значения. Сверьте условия в карточке.", "danger");
measure("high", "Risk", "Высокие оценки", row => row.rating === "High",
  "По первой оценке действующей схемы. Другие условия, будущие сценарии и прогнозы доступны в фильтрах.", "high");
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
  "Уникальные пункты с прямым наблюдением по случаю, включая частичные. Учитываются сопоставленные фрагменты протоколов. Полный текст доступен из карточки пункта.");
measure("design", "Evidence", "Отклонены на проверке проекта", row => row.status === "Design Gate · FAIL",
  "Один явный отказ Design Gate на операцию. Условные оценки, общие решения, включение и отдельные находки исключены.");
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
  ratingBasis: "Основание оценки", alternative: "Иные условия", scenario: "Будущий сценарий",
  projection: "Прогноз", projectionBasis: "Основание прогноза", retained: "Сохранённый уровень",
  stride: "Категория STRIDE", outcome: "Итог проверки",
  resultConfirmation: "Актуальность результата", gap: "Тип пробела"
}));
function values(row, field, origin, passage) {
  if (field === "status" && ["Objective", "Asset", "Module", "Boundary", "Overview", "Risk", "Threat"].includes(row.kind)) return [];
  if (row.caseNotes && passage?.entries.length && ["module", "operation"].includes(field)) {
    return unique(passage.entries.flatMap(entry => entry[field]));
  }
  const many = {module: subjectModules.get(row), library: row.libraries, operation: row.operations,
    gap: [...gaps.get(row).keys()], confirmation: [row.confirmation, row.dossier?.confirmation]};
  if (field === "outcome") {
    if (!resultSubject(row)) return [];
    const pair = relatedResult(row, origin);
    return pair?.results ?? [pair?.value ?? outcome(row)];
  }
  if (field === "resultConfirmation") {
    const pair = relatedResult(row, origin);
    if (pair) return pair.scoped ? [pair.scoped.confirmation] : [];
  }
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

function searchable(row, origin) {
  const history = [...(row.publicBasis?.history ?? []), ...(row.history ?? [])].flatMap(event => Object.values(event));
  const terms = [...fieldLabels.keys()].flatMap(key => values(row, key, origin).flatMap(v => [v, fieldLabel(v, key)]));
  const pair = relatedResult(row, origin);
  if (pair?.entries && row.caseNotes && pair.entries.length) {
    return normalize([row.id, row.title, row.source, row.anchor, pair.label, section(row), ...terms,
      ...pair.entries.flatMap(passageTerms)].filter(Boolean).join("\n"));
  }
  const proof = pair ? [pair.scoped?.scope, pair.scoped?.date, pair.scoped?.evidenceAt] :
    [row.resultScope, row.resultDate, row.resultVersion];
  return normalize([
    row.id, ...(row.aliases ?? []), row.title, row.body, row.evidence, row.evidenceAt, row.decision,
    row.observation, row.publishedHistory, ...Object.values(row.publicBasis ?? {}), ...Object.values(row.dossier ?? {}),
    row.date, row.baseline, row.profile, row.owner, row.proposedPriority, row.source, row.anchor, row.searchText,
    row.scope, ...proof, row.implementationNote, row.treatmentNote, ...(row.triggers ?? []),
    ...(row.caseMaterial ?? []).flatMap(m => [m.en, m.ru, display(m.mode), m.reference, m.referenceCase]),
    ...(row.resolvedFindings ?? []), ...history, section(row), ...terms
  ].filter(v => typeof v === "string").join("\n"));
}
const searchIndex = new Map(rows.map(row => [row, searchable(row)]));

function matchesRecord(row, origin, words, exact) {
  if (row === exact) return true;
  // A review is searchable even without a run or a result filter. Its
  // finding IDs must resolve to the links shown in the reviews table.
  if (exact?.kind === "Finding") {
    if (row.kind === "Evidence") return direct(row, "Finding").includes(exact);
    if (row.kind === "Finding" && origin?.kind === "Evidence") return false;
  }
  const text = origin ? searchable(row, origin) : searchIndex.get(row);
  return words.every(word => text.includes(word));
}
