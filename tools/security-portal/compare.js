// A second file is an untrusted, local comparison input only. Read a single
// bounded data block as text. Never create an HTML document or follow a path.
const fileLimit = 32 * 1024 * 1024;
const dataLimit = 8 * 1024 * 1024;
const packetFields = [
  "id", "kind", "aliases", "title", "status", "priority", "severity", "rating", "projection", "applicability",
  "implementation", "outcome", "confirmation", "evidenceAt", "scope", "source", "edges", "confirmed",
  "definition", "resultVersion", "date", "ownerConfirmation", "ownerVersion", "proposedPriority",
  "requiredChecks", "checkedCase", "checkedRequirement", "expires", "hasEvidence", "resultConfirmation", "provisional",
  "latest", "resultScope", "checkedRule", "ownerProposedPriority", "eventDate", "ownerEventDate", "resultDate",
  "baseline"
];
const statuses = new Map(Object.entries({
  Asset: ["Objective"], Objective: ["Objective"], Threat: ["Scenario"], Module: ["Module map"],
  Boundary: ["STRIDE"], Risk: ["Risk assessment"], Rule: ["Edition 1 · in force"], Overview: ["Reference"],
  Case: ["Check method", "Planned check"], Operation: ["Accepted", "Draft"], Decision: ["Agreed"],
  Requirement: ["Accepted", "Draft", "Agreed", "Partially agreed", "G01 agreed"],
  Evidence: ["Review", "Case review", "Integration verification", "Design Gate · FAIL", "Design Gate · NOT VERIFIED"],
  Finding: ["open", "qualification", "partial", "deferred", "closed", "out-of-scope"]
}));
const levels = ["", "High", "Medium", "Low", "Critical"];
function dateField(value) {
  return typeof value === "string" && /^\d{4}-\d\d-\d\d$/.test(value) && !value.startsWith("0000") &&
    Number.isFinite(Date.parse(value)) && new Date(value).toISOString().slice(0, 10) === value;
}
function stringField(value, max) {
  return typeof value === "string" && value.length <= max &&
    !/[\u0000-\u001f\u007f\u202a-\u202e\u2066-\u2069\ud800-\udfff]/u.test(value);
}
function sha(value) {
  return typeof value === "string" && /^[a-f0-9]{40}$/.test(value);
}
function safePacket(text) {
  demand(text.length <= dataLimit && new TextEncoder().encode(text).length <= dataLimit);
  // There can be no duplicate object keys. No objects are permitted at any
  // depth, including before JSON.parse could discard a repeated name.
  let quote = false, depth = 0, tokens = 0;
  for (let i = 0; i < text.length; i++) {
    const ch = text[i];
    if (quote && ch === "\\") i++;
    else if (ch === '"') quote = !quote;
    else if (!quote) {
      demand(ch !== "{" && ch !== "}");
      if (ch === "[") demand(++depth <= 5);
      if (ch === "]") demand(--depth >= 0);
      if (ch === "," || ch === "[") demand(++tokens <= 350000);
    }
  }
  demand(!quote && depth === 0);
  return JSON.parse(text);
}
function parsePacket(text) {
  const marker = '<script type="application/json" ' + 'id="comparison">';
  const start = text.indexOf(marker);
  demand(start !== -1 && text.lastIndexOf(marker) === start);
  const from = start + marker.length;
  const to = text.indexOf("</" + "script>", from);
  demand(to >= from && to - from <= dataLimit);
  return validatePacket(safePacket(text.slice(from, to)));
}

function validateEntry(row, project) {
  for (const key of packetFields) {
    if (!["aliases", "edges", "requiredChecks", "latest", "confirmed", "hasEvidence", "provisional"].includes(key)) {
      demand(stringField(row[key], 768));
    }
  }
  demand(statuses.get(row.kind)?.includes(row.status) && row.title.trim() &&
    Array.isArray(row.aliases) && row.aliases.length <= 48 &&
    Array.isArray(row.edges) && row.edges.length <= 1024);
  demand(/^[a-f0-9]{64}$/.test(row.definition) && (!row.date || dateField(row.date)));
  demand(!row.resultDate || dateField(row.resultDate));
  demand(levels.includes(row.severity) && levels.includes(row.rating) && levels.includes(row.projection));
  demand((row.kind === "Risk" || !(row.rating || row.projection)) && (!row.severity || row.kind === "Finding"));
  demand(row.kind === "Requirement" ? levels.includes(row.priority) : /^(?:P[0-3])?$/.test(row.priority));
  for (const proposal of [row.proposedPriority, row.ownerProposedPriority]) {
    demand(proposal === "" || (row.kind === "Finding" && /^P[0-3]$/.test(proposal)));
  }
  demand(["PASS", "FAIL", "ERROR", "UNKNOWN", "NOT_RUN"].includes(row.outcome));
  demand(confirmations.has(row.confirmation) && (!row.ownerConfirmation || confirmations.has(row.ownerConfirmation)));
  demand(!row.baseline || (["Operation", "Requirement", "Evidence"].includes(row.kind) &&
    /^[0-9a-f]{8,40}$/.test(row.baseline)));
  demand(!row.evidenceAt || (["Evidence", "Finding"].includes(row.kind) && sha(row.evidenceAt)));
  demand((!row.ownerVersion || sha(row.ownerVersion)) && (!row.resultVersion || sha(row.resultVersion)));
  for (const [label, revision] of [[row.confirmation, row.evidenceAt], [row.ownerConfirmation, row.ownerVersion]]) {
    if (label === "current") demand(revision === project);
    if (label === "stale") demand(revision && revision !== project);
  }
  demand(/^(?:docs|registry\/records)\/[-\w./А-Яа-яЁё]+\.md$/.test(row.source) &&
    row.source.split("/").every(part => part && part !== "." && part !== ".."));
  demand(restricted || row.source.startsWith("docs/"));
  // Registry v1 supplies event history only, never a separate record date.
  if (row.source.startsWith("registry/")) demand(!row.date);
  for (const date of [row.eventDate, row.ownerEventDate]) {
    demand(!date || (row.kind === "Finding" && dateField(date)));
  }
  if (row.ownerVersion || row.ownerConfirmation || row.ownerProposedPriority || row.ownerEventDate) {
    demand(restricted && row.kind === "Finding" && row.source.startsWith("docs/") && row.ownerConfirmation);
  }
  demand(typeof row.confirmed === "boolean" && typeof row.hasEvidence === "boolean" &&
    typeof row.provisional === "boolean" && (!row.provisional || row.kind === "Risk"));
  demand(Array.isArray(row.requiredChecks) && row.requiredChecks.length <= 512 &&
    row.requiredChecks.every(key => stringField(key, 120)) &&
    unique(row.requiredChecks).length === row.requiredChecks.length);
  demand((!row.expires || dateField(row.expires)) && (!row.resultConfirmation || confirmations.has(row.resultConfirmation)));
  const subject = row.checkedCase || row.checkedRequirement || row.checkedRule;
  if (row.kind === "Evidence") {
    if (subject || row.outcome !== "UNKNOWN") {
      demand(subject && row.scope.trim() && ["Case review", "Integration verification"].includes(row.status));
    }
  } else demand(!subject);
  demand(Array.isArray(row.latest) && row.latest.length <= 1024 && row.latest.every(id => stringField(id, 120)));
  if (!["Case", "Rule", "Requirement"].includes(row.kind)) {
    demand(!row.latest.length && !row.resultConfirmation && !row.resultScope && !row.resultDate && !row.resultVersion);
    if (row.kind !== "Evidence") demand(row.outcome === "UNKNOWN");
  }
  if (row.kind === "Requirement") {
    demand(["unknown", "applicable", "excluded"].includes(row.applicability));
    demand(["unknown", "implemented", "partial", "missing"].includes(row.implementation));
  } else {
    demand(!row.requiredChecks.length && !row.confirmed && !row.implementation && ["", "General rules", "Technology-specific rules",
      "Out of scope", "excluded"].includes(row.applicability));
  }
}

// Reconcile the projected coverage bit with the evidence in this exact
// packet. This checks internal consistency, not the file's authenticity.
function checkCoverage(index, project, date) {
  const links = new Map(), attempts = new Map(), runs = new Map();
  function record(key, item) {
    if (!attempts.has(key)) attempts.set(key, []);
    attempts.get(key).push(item);
  }
  for (const item of index.values()) {
    links.set(item.id, new Set(item.edges.map(([type, target]) => type + ":" + target)));
  }
  for (const item of index.values()) {
    if (item.expires) demand((item.expires < date) === (item.confirmation === "expired"));
    else demand(item.confirmation !== "expired");
    const check = item.checkedCase, subject = item.checkedRequirement, rule = item.checkedRule;
    if (subject) {
      demand(index.get(subject)?.kind === "Requirement" && links.get(item.id).has("checked clause:" + subject));
      record(subject, item);
    }
    if (rule) {
      demand(index.get(rule)?.kind === "Rule" && links.get(item.id).has("rule result:" + rule));
      record(rule, item);
    }
    if (!check) continue;
    demand(index.get(check)?.status === "Planned check" && links.get(check).has("observation:" + item.id));
    demand(!index.get(check).scope || index.get(check).scope === item.scope);
    if (subject) demand(links.get(subject).has("planned case:" + check));
    if (!runs.has(check)) runs.set(check, new Map());
    const subjects = runs.get(check);
    if (!subjects.has(subject)) subjects.set(subject, []);
    subjects.get(subject).push(item);
    record(check, item);
  }
  for (const subjects of runs.values()) {
    for (const [subject, series] of subjects) subjects.set(subject, latestObservations(series));
  }
  // Match the generator's ambiguity rule. An undated member of a series
  // precludes a latest verdict. A sole undated observation can still be read.
  for (const row of index.values()) {
    if (!["Case", "Rule", "Requirement"].includes(row.kind)) continue;
    const items = attempts.get(row.id) ?? [];
    const latest = latestObservations(items);
    const names = new Set(latest.map(item => item.id));
    demand(row.latest.length === names.size && row.latest.every(key => names.delete(key)));
    if (latest.length !== 1) {
      demand(row.outcome === "UNKNOWN" && !row.resultScope && !row.resultConfirmation &&
        !row.resultDate && !row.resultVersion);
      continue;
    }
    const proof = latest[0];
    demand(proof.scope && row.outcome === proof.outcome && row.resultDate === proof.date &&
      row.resultVersion === proof.evidenceAt && row.resultScope === proof.scope &&
      row.resultConfirmation === proof.confirmation);
  }
  for (const row of index.values()) {
    if (row.kind !== "Requirement") continue;
    const checks = row.requiredChecks;
    demand(checks.every(id => index.get(id)?.status === "Planned check" && links.get(row.id).has("planned case:" + id)));
    const positive = row.applicability === "applicable" && row.implementation === "implemented" &&
      ["Accepted", "Agreed"].includes(row.status) && Boolean(row.scope) && checks.length > 0 &&
      checks.every(id => {
        const latest = runs.get(id)?.get(row.id) ?? [];
        if (latest.length !== 1) return false;
        const [proof] = latest;
        return !["excluded", "Out of scope"].includes(index.get(id).applicability) &&
          proof.date && proof.date <= date && proof.outcome === "PASS" && proof.scope === row.scope &&
          proof.hasEvidence && proof.confirmation === "current" && proof.evidenceAt === project &&
          (!proof.expires || proof.expires >= date);
      });
    demand(row.confirmed === positive);
  }
  return runs;
}

function validatePacket(data) {
  demand(Array.isArray(data) && data.length === 8);
  const [family, version, audience, project, revision, date, count, entries] = data;
  const expected = snapshot.example ? "ioc.portal.example" : "ioc.portal.compare";
  demand(family === expected && version === 3 && audience === snapshot.audience &&
    sha(project) && sha(revision) && (restricted || project === revision) && dateField(date) &&
    Array.isArray(entries) && count === entries.length && count > 0 && count <= 8000);
  const names = new Map(), index = new Map();
  let total = 0;
  for (const entry of entries) {
    demand(Array.isArray(entry) && entry.length === packetFields.length);
    const row = Object.fromEntries(packetFields.map((key, i) => [key, entry[i]]));
    validateEntry(row, project);
    total += row.edges.length;
    demand(total <= 45000);
    for (const id of [row.id, ...row.aliases]) {
      demand(stringField(id, 120) && /^[\p{L}\p{N}_][\p{L}\p{N}_.-]*$/u.test(id) &&
        !names.has(id.toLowerCase()));
      names.set(id.toLowerCase(), row);
    }
    index.set(row.id, row);
  }
  for (const row of index.values()) {
    const seen = new Set();
    for (const edge of row.edges) {
      demand(Array.isArray(edge) && edge.length === 3);
      const [type, to, origin] = edge;
      demand(stringField(type, 128) && (relationsRU.has(type) ||
        (type.startsWith("via ") && index.get(type.slice(4))?.kind === "Requirement")) &&
        index.has(to) && to !== row.id && ["project", "registry", "project+registry"].includes(origin) &&
        (restricted || origin === "project"));
      const id = type + ":" + to;
      demand(!seen.has(id));
      seen.add(id);
    }
  }
  const runs = checkCoverage(index, project, date);
  return {project, revision, date, names, index, runs};
}
function pairRows(first, second) {
  const paired = new Map(), used = new Set();
  for (const row of first.index.values()) {
    const targets = unique([row.id, ...row.aliases].map(id => second.names.get(id.toLowerCase())).filter(Boolean));
    demand(targets.length <= 1);
    if (targets.length) {
      const match = targets[0];
      demand(match.kind === row.kind && !used.has(match));
      paired.set(row, match);
      used.add(match);
    }
  }
  return {paired, used};
}

const diffLabels = new Map([...columnLabels, ...Object.entries({
  aliases: "Прежние ID", scope: "Область проверки", confirmed: "Подтверждено", edges: "Связи",
  evidenceAt: "Версия свидетельства", definition: "Определение и область · SHA-256",
  resultVersion: "Ревизия результата", baseline: "Базовая версия в тексте", ownerConfirmation: "Подтверждение досье",
  ownerVersion: "Версия досье", proposedPriority: "Приоритет · предложение источника",
  ownerProposedPriority: "Приоритет · предложение досье", item: "Запись",
  date: "Дата записи", resultDate: "Дата результата",
  eventDate: "Последнее событие источника", ownerEventDate: "Последнее событие досье",
  requiredChecks: "Обязательные случаи", checkedCase: "Проверенный случай", checkedRequirement: "Проверенный пункт",
  expires: "Срок действия", hasEvidence: "Есть свидетельство", resultConfirmation: "Основание результата",
  provisional: "Предварительная оценка", latest: "Последние свидетельства",
  resultScope: "Область результата", checkedRule: "Проверенное правило"
})]);
function mappedEdges(row, translate) {
  return row.edges.map(([kind, to, origin]) => {
    const relation = kind.startsWith("via ") ? "via " + translate(kind.slice(4)) : kind;
    return relation + " → " + translate(to) + " · " + origin;
  }).sort();
}
function sameDefinition(first, second) {
  return second && first.definition === second.definition && first.scope === second.scope &&
    first.applicability === second.applicability && first.status === second.status;
}
function regressions(old, next, base, target, paired) {
  const results = [];
  if (old.kind !== "Case" || !sameDefinition(old, next) ||
      ["excluded", "Out of scope"].includes(old.applicability)) return results;
  function datedRun(proof, packet) {
    return proof?.date && proof.date <= packet.date && proof.hasEvidence && proof.confirmation === "current";
  }
  // A later run of a shared case on another clause cannot overwrite this pair.
  for (const [subject, series] of base.runs.get(old.id) ?? []) {
    const name = subject ? paired.get(base.index.get(subject))?.id : "";
    const other = target.runs.get(next.id)?.get(name);
    if (series.length !== 1 || other?.length !== 1) continue;
    const [left] = series, [right] = other;
    if (left.outcome !== "PASS" || right.outcome !== "FAIL" || left.scope !== right.scope ||
        !datedRun(left, base) || !datedRun(right, target)) continue;
    const comparable = ["checkedRequirement", "checkedRule"].every(key => {
      if (!left[key] || !right[key]) return left[key] === right[key];
      const first = base.index.get(left[key]);
      const second = target.index.get(right[key]);
      return paired.get(first) === second && sameDefinition(first, second) &&
        !["excluded", "Out of scope"].includes(first.applicability);
    });
    if (comparable) results.push({left, right});
  }
  return results;
}
function computeChanges(base, target) {
  const {paired, used} = pairRows(base, target);
  const changes = [];
  let sameDenominator = true;
  const translate = key => paired.get(base.index.get(key))?.id ?? key;
  for (const before of base.index.values()) {
    const after = paired.get(before);
    if (!after) {
      changes.push({before, category: "removed", fields: ["item"]});
      if (applies(before)) sameDenominator = false;
      continue;
    }
    const fields = packetFields.filter(key => {
      if (key === "edges") return JSON.stringify(mappedEdges(before, translate)) !==
        JSON.stringify(mappedEdges(after, key => key));
      if (["aliases", "requiredChecks", "latest"].includes(key)) {
        const values = key === "aliases" ? before[key] : before[key].map(translate);
        return JSON.stringify([...values].sort()) !== JSON.stringify([...after[key]].sort());
      }
      return before[key] !== after[key];
    });
    const sameChecks = !fields.includes("requiredChecks") && before.requiredChecks.every(key => {
      const check = base.index.get(key);
      const next = paired.get(check);
      if (!sameDefinition(check, next)) return false;
      const oldRun = base.runs.get(key)?.get(before.id);
      const newRun = target.runs.get(next.id)?.get(after.id);
      if (!oldRun || !newRun) return true;
      return oldRun.length === 1 && newRun.length === 1 && oldRun[0].scope === newRun[0].scope;
    });
    if (applies(before) !== applies(after) || (applies(before) &&
      (!sameDefinition(before, after) || !sameChecks))) {
      sameDenominator = false;
    }
    const worse = regressions(before, after, base, target, paired);
    if (!fields.length && !worse.length) continue;
    const closed = before.kind === "Finding" && before.status !== "closed" && after.status === "closed";
    changes.push({before, after, fields, regression: worse.length > 0, worse, closed, category: "changed"});
  }
  for (const after of target.index.values()) {
    if (!used.has(after)) {
      if (applies(after)) sameDenominator = false;
      changes.push({after, category: "added", fields: ["item"]});
    }
  }
  return {changes, sameDenominator};
}

function diffValue(row, field) {
  if (!row) return "Отсутствует";
  if (field === "item") return row.id + " · " + row.title;
  if (field === "edges") return mappedEdges(row, key => key).join("\n") || "0";
  if (Array.isArray(row[field])) return row[field].join(", ") || "Нет";
  if (typeof row[field] === "boolean") return row[field] ? "Да" : "Нет";
  return display(row[field], field === "ownerConfirmation" ? "confirmation" : field);
}

function projectionLink(row, source) {
  if (!row) return element("span", "Отсутствует", "muted");
  if (source === present) return recordLink(lookup(row.id));
  const box = element("details", "", "old-row");
  const button = element("summary", row.id);
  const fields = element("dl");
  showFields(fields, [["Название", row.title], ["Статус", display(row.status)],
    ["Итог", display(row.outcome)], ["Область", row.scope], ["Дата записи", row.date],
    ...(row.baseline ? [["Базовая версия в тексте", row.baseline]] : []),
    ...(row.evidenceAt ? [["Версия свидетельства", row.evidenceAt]] : []),
    ...(row.latest.length ? [["Дата результата", row.resultDate], ["Ревизия результата", row.resultVersion],
      ["Область результата", row.resultScope]] : []),
    ["Источник", row.source],
    ...(row.eventDate ? [["Последнее событие источника", row.eventDate]] : []),
    ...(row.ownerEventDate ? [["Последнее событие досье", row.ownerEventDate]] : []),
    ["Связи", diffValue(row, "edges")]]);
  box.append(button, fields);
  return box;
}

function diffTable(items, base, target, container, amount) {
  const {box, add} = simpleTable(["Базовый снимок", "Целевой снимок", "Поле", "Было", "Стало"], "Различия снимков");
  let offset = 0;
  const more = action("Следующие изменения", () => page(40));
  function page(size) {
    for (const change of items.slice(offset, offset + size)) {
      const {before, after, fields} = change;
      for (const {left, right} of change.worse ?? []) {
        function outcomeCell(proof, packet) {
          const box = element("div", "", "column-list");
          box.append(tag(proof.outcome), projectionLink(proof, packet), element("small", proof.scope));
          if (proof.checkedRequirement) box.append(projectionLink(packet.index.get(proof.checkedRequirement), packet));
          return box;
        }
        add(projectionLink(before, base), projectionLink(after, target),
          element("strong", "Регрессия", "badge danger"), outcomeCell(left, base), outcomeCell(right, target));
      }
      for (const key of fields) {
        if (change.regression && key === "outcome" && before.outcome === "PASS" && after.outcome === "FAIL") continue;
        const title = element("div", "", "column-list");
        title.append(projectionLink(after, target));
        add(projectionLink(before, base), title, diffLabels.get(key) ?? key,
          element("div", diffValue(before, key), "change"), element("div", diffValue(after, key), "change"));
      }
    }
    offset += size;
    frame.changeCount = offset;
    more.hidden = offset >= items.length;
  }
  container.append(box, more);
  page(amount);
}
function compareCoverage(base, target, comparableSet) {
  const box = element("div", "", "panel box");
  box.append(element("h2", "Подтверждено среди применимых"));
  function show(name, data) {
    const clauses = [...data.index.values()].filter(row => row.kind === "Requirement" && applies(row));
    const done = clauses.filter(row => row.confirmed).length;
    const line = element("div", "", "bar-chart");
    const bar = element("progress");
    bar.max = clauses.length || 1;
    bar.value = done;
    bar.setAttribute("aria-label", name);
    line.append(element("strong", name), bar, element("span", clauses.length ? ratio(done, clauses.length) : "0 из 0 · нет данных"));
    box.append(line);
    return clauses.length ? done * 100 / clauses.length : null;
  }
  const first = show("Базовый", base);
  const second = show("Целевой", target);
  if (!comparableSet) box.append(element("p", "Изменились состав или определение применимых пунктов, их область или обязательные проверки. Доли не сопоставляются."));
  else if (first !== null && second !== null) {
    const delta = (second - first).toLocaleString("ru", {maximumFractionDigits: 1, signDisplay: "exceptZero"});
    box.append(element("p", "Изменение покрытия · " + delta + " п. п."));
  }
  return box;
}

const comparisonFilters = new Map([
  ["all", ["Все изменения", () => true]],
  ["threat", ["Добавлено угроз", d => d.category === "added" && d.after.kind === "Threat"]],
  ["requirement", ["Добавлено требований", d => d.category === "added" && d.after.kind === "Requirement"]],
  ["finding", ["Новых находок", d => d.category === "added" && d.after.kind === "Finding"]],
  ["closed", ["Закрыто находок", d => d.closed]],
  ["regression", ["Регрессии", d => d.regression]],
  ["renamed", ["Переименованы", d => d.category === "changed" && d.before.id !== d.after.id]],
  ["removed", ["Удалены", d => d.category === "removed"]]
]);

let present, imported, reader, sequence = 0;
let reversed = false, changeFilter = "all";
function clearImported() {
  sequence++;
  reader?.abort();
  reader = null;
  imported = null;
  reversed = false;
  changeFilter = "all";
}
function loadComparison(file, done, failed) {
  clearImported();
  const ticket = sequence;
  if (!file) return;
  if (file.size < 1 || file.size > fileLimit) return failed();
  const input = new FileReader();
  reader = input;
  function reset() {
    if (ticket !== sequence) return;
    clearImported();
    failed();
  }
  input.onerror = input.onabort = reset;
  input.onload = () => {
    if (ticket !== sequence) return;
    try {
      demand(input.result.byteLength === file.size);
      const text = new TextDecoder("utf-8", {fatal: true}).decode(input.result);
      const candidate = parsePacket(text);
      if (!present) present = validatePacket(safePacket(byId("comparison").textContent));
      pairRows(present, candidate);
      imported = candidate;
      reader = null;
      done();
    } catch {
      reset();
    }
  };
  try { input.readAsArrayBuffer(file); } catch { reset(); }
}

function comparisonResults(output) {
  const options = [["loaded", "Выбранный файл · " + imported.date], ["current", "Открытый снимок · " + present.date]];
  const first = selectControl("base", "Базовый снимок", options, null);
  const last = selectControl("target", "Целевой снимок", options, null);
  const selection = element("div", "", "controls");
  selection.append(first.label, last.label);
  const details = element("dl", "", "versions");
  const panel = element("div");
  function draw() {
    const [base, target] = reversed ? [present, imported] : [imported, present];
    first.field.value = reversed ? "current" : "loaded";
    last.field.value = reversed ? "loaded" : "current";
    const versionLabel = data => data.date + " · " + data.project + (restricted ? " · " + data.revision : "");
    showFields(details, [["Базовый", versionLabel(base)], ["Целевой", versionLabel(target)]]);
    const {changes, sameDenominator} = computeChanges(base, target);
    const counter = element("div", "", "quick-metrics");
    const diff = element("div");
    panel.replaceChildren(counter, compareCoverage(base, target, sameDenominator),
      element("p", "Регрессия — переход успешного случая в неуспешный при совпадении определения, области и предмета проверки. " +
        "Учитываются датированные свидетельства на соответствующих ревизиях. Ошибки выполнения и пропуски показаны отдельно.", "note"), diff);
    function show(key, amount = 40) {
      changeFilter = key;
      for (const button of counter.children) button.setAttribute("aria-pressed", String(key === button.value));
      const items = changes.filter(comparisonFilters.get(key)[1]);
      diff.replaceChildren(element("h2", comparisonFilters.get(key)[0] + " · " + items.length));
      if (items.length) diffTable(items, base, target, diff, amount);
      else diff.append(element("p", "Подходящих изменений нет.", "empty"));
    }
    for (const [key, [title, condition]] of comparisonFilters) {
      const button = action(title, () => show(key), "metric");
      button.value = key;
      button.append(element("strong", changes.filter(condition).length));
      counter.append(button);
    }
    show(changeFilter, frame.changeCount ?? 40);
  }
  first.field.onchange = () => { reversed = first.field.value === "current"; draw(); };
  last.field.onchange = () => { reversed = last.field.value === "loaded"; draw(); };
  output.replaceChildren(selection, details, panel);
  draw();
}

function renderComparison(parent) {
  const help = element("section", "", "box panel");
  help.append(element("p", "Выберите локальный HTML такой же аудитории с форматом сравнения 3, до 32 МиБ. " +
    "Для прежней версии пересоберите снимок с поддержкой сравнения. Браузер читает только данные и никуда их не отправляет."),
    element("p", "Данные второго файла не подтверждены. Сверьте происхождение и ревизии. Он доступен в памяти до очистки или перезагрузки.", "note"));
  const file = element("input");
  file.id = "compare-file";
  file.type = "file";
  file.accept = ".html";
  file.setAttribute("aria-label", "Другой снимок");
  const status = element("p", "", "note");
  status.setAttribute("role", "status");
  const output = element("div");
  output.id = "differences";
  const controls = element("div", "", "controls");
  function reset() {
    clearImported();
    frame.changeCount = 40;
    output.replaceChildren();
    file.value = "";
    status.textContent = "";
  }
  file.oncancel = reset;
  file.onchange = () => {
    const next = file.files[0];
    reset();
    if (!next) return;
    status.textContent = "Проверка формата…";
    loadComparison(next, () => {
      status.textContent = "Формат проверен. Подлинность файла требует отдельной проверки.";
      comparisonResults(output);
    }, () => {
      output.replaceChildren();
      status.textContent = "Сравнение недоступно. Проверьте размер, аудиторию, формат, идентификаторы и связи. " +
        "Страницу с прежним форматом нужно пересобрать.";
    });
  };
  controls.append(file, action("Очистить сравнение", reset));
  help.append(controls, status);
  parent.append(help, output);
  if (imported) comparisonResults(output);
}
