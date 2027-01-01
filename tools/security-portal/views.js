// Each section chooses the fields that answer its own questions. ID and title
// stay visible even when the reader hides all other columns.
const columnLabels = new Map([...fieldLabels, ...Object.entries({
  id: "ID", title: "Название", kind: "Раздел", source: "Источник", date: "Дата", owner: "Владелец",
  threats: "Угрозы", risks: "Риски", clauses: "Требования", assets: "Активы", rules: "Правила",
  cases: "Случаи", evidence: "Свидетельства", findings: "Находки", objectives: "Цели",
  controls: "Обработка риска", coverage: "С наблюдением", checkDate: "Последняя проверка",
  method: "Способ проверки", profile: "Профиль", version: "Версия", proof: "Свидетельство"
})]);
const linkKinds = new Map(Object.entries({
  threats: "Threat", risks: "Risk", clauses: "Requirement", assets: "Asset", rules: "Rule",
  cases: "Case", evidence: "Evidence", findings: "Finding", objectives: "Objective"
}));
const tableColumns = new Map(Object.entries({
  "": ["kind", "status", "confirmation", "area", "priority", "module", "date", "source"],
  Asset: ["module", "threats", "risks", "clauses", "area", "owner", "objectives"],
  Objective: ["assets", "threats", "area", "owner"],
  Threat: ["stride", "assets", "risks", "clauses", "module", "area"],
  Risk: ["rating", "projection", "clauses", "controls", "threats", "findings", "assets", "owner", "module"],
  Requirement: ["priority", "applicability", "implementation", "outcome", "proof", "status", "cases", "rules", "module", "risks", "date"],
  Rule: ["area", "applicability", "clauses", "method", "checkDate", "outcome", "library", "date", "owner", "cases"],
  Case: ["status", "clauses", "outcome", "evidence", "rules", "operation", "checkDate"],
  Evidence: ["status", "date", "confirmation", "source", "outcome", "version", "cases", "findings"],
  Finding: ["severity", "status", "priority", "source", "clauses", "confirmation", "risks", "evidence", "date", "module", "owner"],
  Module: ["assets", "threats", "risks", "coverage", "clauses", "area", "library", "evidence"],
  Boundary: ["assets", "operation", "area", "source"],
  Decision: ["status", "operation", "clauses", "source"],
  Operation: ["status", "clauses", "module", "date", "evidence", "profile", "owner"],
  Overview: ["source", "area"]
}));
const presets = new Map([
  ["Requirement", 6], ["Finding", 5], ["Objective", 3], ["Boundary", 2], ["Overview", 1],
  ["", 3], ["Module", 5], ["Rule", 7]
]);
const headings = new Map(Object.entries({
  Asset: "Числа открывают связанные записи без повторов. Модули взяты из карты пункта. Косвенные связи отмечены отдельно.",
  Risk: "Сортировка и оценка риска учитывают первое значение для действующей схемы. Для иных условий, сценариев и прогноза есть отдельные фильтры. Сохранение уровня не означает принятия риска.",
  Requirement: "Решение по пункту, применимость, реализация и результат проверки учитываются отдельно.",
  Rule: "Действующая редакция правила не доказывает его выполнение. Критерий C6 описывает способ проверки.",
  Finding: "Критичность из исходной оценки и назначенный приоритет независимы. В число требований входит контекст связанных рисков.",
  Module: "Охват по матрице и картам реализации. Наблюдения считаются только по прямо связанным пунктам.",
  Case: "Планы, способы проверки и фактические наблюдения показаны раздельно.",
  Evidence: "Дата и версия относятся к своей области. Рекомендация по проекту не является запуском.",
  Threat: "Категории STRIDE из реестра угроз. Числа открывают связанные записи."
}));
const shared = new Map();
for (const [kind, fields] of [["Requirement", ["applicability", "implementation"]],
  ["Rule", ["checkDate", "outcome", "library"]]]) {
  const common = new Map();
  for (const field of fields) {
    const all = unique(group(kind).map(row => columnValue(row, field)));
    if (all.length === 1) common.set(field, all[0] || "Нет данных");
  }
  shared.set(kind, common);
}
function defaults(kind) {
  return tableColumns.get(kind).slice(0, presets.get(kind) ?? 4).filter(key => !shared.get(kind)?.has(key));
}
function selection(patch = {}) {
  const kind = patch.kind ?? "";
  return {kind, q: "", filters: new Map(), sort: "", descending: false, compact: false,
    columns: defaults(kind), metric: "", from: null, ...patch};
}
const pageSize = 75;
const volatileViews = new Map();
const savedViews = new Map();
const damagedViews = new Set();
const storageKey = "ioc-portal.views.v1." + edition + ".";
let list = selection();
let visible = pageSize;
let matches = [];
const displayedPassages = new Map();
let expanded = false;

function encodeList(state) {
  const p = new URLSearchParams();
  if (state.kind) p.set("kind", state.kind);
  if (state.metric) p.set("metric", state.metric);
  if (state.from) p.set("from", String(positions.get(state.from)));
  if (state.q) p.set("q", state.q);
  for (const [field, entries] of state.filters) for (const entry of entries) p.append(field, entry);
  if (state.sort) p.set("sort", state.sort);
  if (state.descending) p.set("desc", "1");
  if (state.compact) p.set("compact", "1");
  if (state.columns.join() !== defaults(state.kind).join()) p.set("columns", state.columns.join());
  return p.toString();
}
function demand(valid) {
  if (!valid) throw new Error("Invalid selection");
}
function permitted(kind, key) {
  const options = choices(kind, key);
  return options.length > 0 && (options.length > 1 || !["status", "confirmation"].includes(key));
}
function decodeList(text) {
  demand(typeof text === "string" && text.length <= 16000);
  const p = new URLSearchParams(text);
  const kind = p.get("kind") ?? "";
  demand(tableColumns.has(kind));
  const result = selection({kind});
  for (const field of new Set(p.keys())) {
    const items = p.getAll(field);
    if (fieldLabels.has(field)) {
      demand(permitted(kind, field) && unique(items).length === items.length &&
        items.every(item => choices(kind, field).includes(item)));
      result.filters.set(field, items);
      continue;
    }
    demand(items.length === 1);
    const value = items[0];
    switch (field) {
      case "kind": break;
      case "metric":
        demand(metrics.has(value) && metrics.get(value).kind === kind);
        result.metric = value;
        break;
      case "from":
        demand(kind && /^(0|[1-9]\d*)$/.test(value) && rows[value] && related(rows[value], kind).length);
        result.from = rows[value];
        break;
      case "q":
        demand(value.length <= 220 && !/[\u0000-\u001f]/.test(value));
        result.q = value;
        break;
      case "sort": result.sort = value; break;
      case "desc": case "compact":
        demand(value === "1");
        result[field === "compact" ? field : "descending"] = true;
        break;
      case "columns":
        result.columns = value ? value.split(",") : [];
        demand(result.columns.every(col => tableColumns.get(kind).includes(col)) &&
          unique(result.columns).length === result.columns.length && (kind || result.columns.includes("kind")));
        break;
      default: demand(false);
    }
  }
  demand((!result.sort || ["id", "title", ...result.columns].includes(result.sort)) &&
    (!result.descending || result.sort) && !(result.from && result.metric));
  return result;
}

function viewKey() {
  const entropy = crypto.getRandomValues(new Uint32Array(4));
  return [...entropy].map(value => value.toString(16).padStart(8, "0")).join("");
}
function listHref(state, name = "") {
  const text = encodeList(state);
  if (!text && !name) return "#registry";
  const prefix = "#registry?at=" + edition + "&";
  if (name) return prefix + "saved=" + name;
  if (!restricted || !(state.q || state.filters.size)) return prefix + text;
  const key = viewKey();
  // Neither history.state nor the generated fragment contains owner queries.
  if (volatileViews.size >= 300) volatileViews.delete(volatileViews.keys().next().value);
  volatileViews.set(key, text);
  return prefix + "local=" + key;
}
function selectionAt(query) {
  if (!query) return selection();
  demand(query.length <= 16384);
  const p = new URLSearchParams(query);
  demand(p.getAll("at").length === 1 && p.get("at") === edition);
  p.delete("at");
  if (p.has("saved") || p.has("local")) {
    demand(p.size === 1);
    if (p.has("saved")) {
      loadSaved();
      return decodeList(savedViews.get(p.get("saved"))?.text);
    }
    return decodeList(volatileViews.get(p.get("local")));
  }
  const state = decodeList(p.toString());
  demand(!restricted || !(state.q || state.filters.size));
  return state;
}
function linkTo(kind, text, patch = {}, style = "") {
  if (kind === "Evidence" && patch.from?.kind === "Finding" && !patch.columns) {
    patch = {...patch, columns: [...defaults(kind), "outcome"]};
  }
  return jump(text, listHref(selection({kind, ...patch})), style);
}
function metricSelection(key) {
  const metric = metrics.get(key);
  const state = selection({kind: metric.kind, metric: key});
  if (key === "recent") {
    state.columns = ["kind", "date", "status", "confirmation"];
    state.sort = "date";
    state.descending = true;
  }
  return state;
}
function metricLink(key, text, style = "") {
  return jump(text, listHref(metricSelection(key)), style);
}

let storageAvailable = true;
function readView(raw) {
  demand(typeof raw === "string" && raw.length <= 18000);
  const entry = JSON.parse(raw);
  demand(Array.isArray(entry) && entry.length === 2);
  const [name, text] = entry;
  demand(typeof name === "string" && name.trim() && name.length <= 60 &&
    !/[\u0000-\u001f]/.test(name));
  decodeList(text);
  return {name, text};
}
function loadSaved() {
  savedViews.clear();
  damagedViews.clear();
  try {
    const count = localStorage.length;
    demand(count <= 5000);
    for (let i = 0; i < count; i++) {
      const key = localStorage.key(i);
      if (!key?.startsWith(storageKey)) continue;
      const id = key.slice(storageKey.length);
      const raw = localStorage.getItem(key);
      if (raw === null) continue;
      if (!/^[a-f0-9]{32}$/.test(id)) continue;
      demand(savedViews.size + damagedViews.size < 40);
      try {
        savedViews.set(id, readView(raw));
      } catch {
        damagedViews.add(id);
      }
    }
    storageAvailable = true;
  } catch {
    savedViews.clear();
    damagedViews.clear();
    storageAvailable = false;
  }
}
// A stale tab may never write back a different tab's deleted selection.
// Each action changes exactly one independently named storage entry.
function persist(key, entry) {
  try {
    demand(storageAvailable);
    if (entry) {
      demand(localStorage.getItem(storageKey + key) === null);
      const raw = JSON.stringify([entry.name, entry.text]);
      readView(raw);
      localStorage.setItem(storageKey + key, raw);
    } else localStorage.removeItem(storageKey + key);
    return true;
  } catch {
    return false;
  }
}
function showPins() {
  const pins = byId("pins");
  pins.replaceChildren(element("span", "Мои представления"));
  pins.hidden = !savedViews.size && !damagedViews.size;
  for (const key of [...savedViews.keys(), ...damagedViews]) {
    const view = savedViews.get(key);
    const item = element("div", "", "pin");
    const title = view?.name ?? "Повреждённая запись · " + key.slice(0, 6);
    const link = view ? jump(title, listHref(decodeList(view.text), key)) : element("small", title);
    const remove = action("×", () => {
      if (!persist(key)) return notice("Не удалось удалить представление из хранилища.");
      syncSavedViews();
      notice("Представление удалено из этого профиля.");
    }, "icon");
    remove.setAttribute("aria-label", "Удалить представление " + title);
    item.append(link, remove);
    pins.append(item);
  }
}
function saveControl() {
  const box = disclosure("Представления", "save", "right");
  const name = element("input");
  name.maxLength = 60;
  name.autocomplete = "off";
  name.placeholder = "Название представления";
  name.setAttribute("aria-label", name.placeholder);
  const feedback = element("p");
  feedback.setAttribute("role", "status");
  const save = action("Сохранить в браузере", () => {
    loadSaved();
    const label = name.value.replace(/[\u0000-\u001f]/g, " ").trim();
    if (!label || [...savedViews.values()].some(entry => entry.name === label)) {
      feedback.textContent = "Введите уникальное название.";
      return;
    }
    if (savedViews.size + damagedViews.size >= 20) {
      feedback.textContent = "Уже сохранено 20 представлений. Удалите одно через меню.";
      return;
    }
    const key = viewKey();
    const text = encodeList(list);
    const entry = {name: label, text};
    if (text.length > 16000 || !persist(key, entry)) {
      feedback.textContent = "Не удалось сохранить. Ограничьте выборку или проверьте доступ к хранилищу.";
      return;
    }
    savedViews.set(key, entry);
    name.value = "";
    showPins();
    replaceAddress(listHref(list, key));
    feedback.textContent = "Сохранено в меню этого снимка.";
  }, "primary");
  box.lastChild.append(element("p", storageAvailable
    ? "Название, запрос, условия и таблица останутся в этом профиле браузера для данной версии. Удалить можно в боковом меню."
    : "Локальное хранилище недоступно или повреждено. Реестр работает без сохранения."),
    name, save, feedback);
  if (restricted) box.lastChild.prepend(element("strong", "Только в отдельном защищённом профиле владельца."));
  save.disabled = !storageAvailable;
  return box;
}

function disclosure(title, id, placement = "") {
  const box = element("details", "", "popup " + placement);
  box.id = id;
  box.append(element("summary", title), element("div", "", "options"));
  box.addEventListener("toggle", () => {
    if (!box.open) return;
    for (const other of document.querySelectorAll(".popup[open]")) if (other !== box) other.open = false;
    const rect = box.lastChild.getBoundingClientRect();
    if (rect.right > innerWidth - 8) box.classList.add("right");
    if (box.lastChild.getBoundingClientRect().left < 8) box.classList.add("align-screen");
  });
  return box;
}

function checkOption(value, label, checked, onChange) {
  const field = element("label");
  const input = element("input");
  input.type = "checkbox";
  input.checked = checked;
  input.value = value;
  input.onchange = () => onChange(input.checked);
  field.title = value;
  field.append(input, label);
  return field;
}

function refreshAddress() {
  const text = encodeList(list);
  if (text.length > 16000) {
    notice("Условий слишком много для адреса. Сократите выборку.");
    replaceAddress("#registry");
    return;
  }
  replaceAddress(listHref(list));
}

function chooser(key) {
  const options = choices(list.kind, key);
  const title = fieldLabels.get(key);
  const box = disclosure(title, key);
  const heading = box.firstChild;
  const panel = box.lastChild;
  function label() {
    const size = list.filters.get(key)?.length ?? 0;
    heading.textContent = title + (size ? " · " + size : "");
    heading.classList.toggle("selected", size > 0);
  }
  label();
  if (options.length > 10) {
    const query = element("input");
    query.type = "search";
    query.autocomplete = "off";
    query.placeholder = "Найти значение";
    query.setAttribute("aria-label", title + " · найти значение");
    query.oninput = () => {
      for (const line of panel.querySelectorAll("label")) {
        line.hidden = !normalize(line.textContent + " " + line.title).includes(normalize(query.value));
      }
    };
    panel.append(query);
  }
  for (const option of options) {
    const checked = list.filters.get(key)?.includes(option);
    panel.append(checkOption(option, fieldLabel(option, key), Boolean(checked), value => {
      const set = new Set(list.filters.get(key));
      if (value) set.add(option);
      else set.delete(option);
      if (set.size) list.filters.set(key, [...set]);
      else list.filters.delete(key);
      label();
      updateTable();
    }));
  }
  return box;
}

function columnControl() {
  const box = disclosure("Столбцы", "columns", "right");
  const options = tableColumns.get(list.kind);
  for (const key of options) {
    if (!list.kind && key === "kind") continue;
    box.lastChild.append(checkOption(key, columnLabels.get(key), list.columns.includes(key), on => {
      const selected = new Set(list.columns);
      if (on) selected.add(key);
      else selected.delete(key);
      if (!on && list.sort === key) {
        list.sort = "";
        list.descending = false;
      }
      list.columns = options.filter(key => selected.has(key));
      updateTable();
    }));
  }
  return box;
}

function changeKind(kind) {
  if (kind === list.kind && !list.metric && !list.from) return;
  const next = selection({kind, compact: list.compact, q: list.q});
  const dropped = [];
  if (list.metric) dropped.push(metrics.get(list.metric).title);
  if (list.from) dropped.push("Связи " + list.from.id);
  for (const [key, items] of list.filters) {
    const kept = [];
    for (const item of items) {
      if (permitted(kind, key) && choices(kind, key).includes(item)) kept.push(item);
      else dropped.push(fieldLabels.get(key) + " · " + fieldLabel(item, key));
    }
    if (kept.length) next.filters.set(key, kept);
  }
  if (list.sort && ["id", "title", ...next.columns].includes(list.sort)) {
    next.sort = list.sort;
    next.descending = list.descending;
  } else if (list.sort) dropped.push("Сортировка · " + columnLabels.get(list.sort));
  go(listHref(next));
  if (dropped.length) notice("Для этого раздела сняты условия — " + dropped.join(", ") + ".");
  byId("shortcuts").querySelector('[aria-pressed="true"]').focus({preventScroll: true});
}

function renderChips() {
  const chips = byId("chips");
  chips.replaceChildren();
  function chip(title, remove) {
    const button = action(title + " ×", () => {
      remove();
      renderRegistry(list);
      byId("search").focus({preventScroll: true});
      refreshAddress();
    }, "chip");
    button.setAttribute("aria-label", "Снять · " + title);
    chips.append(button);
  }
  if (list.metric) chip(metrics.get(list.metric).title, () => { list.metric = ""; });
  if (list.from) chip("Связи · " + list.from.id, () => { list.from = null; });
  if (list.q) chip("Поиск · " + list.q, () => { list.q = ""; });
  for (const [key, items] of list.filters) {
    for (const item of items) chip(fieldLabels.get(key) + " · " + fieldLabel(item, key), () => {
      if (items.length === 1) list.filters.delete(key);
      else list.filters.set(key, items.filter(value => value !== item));
    });
  }
  chips.hidden = !chips.childElementCount;
  const count = chips.childElementCount;
  const toggle = byId("toggle");
  toggle.textContent = (expanded ? "Скрыть фильтры" : "Все фильтры") + (count ? " · " + count : "");
  toggle.setAttribute("aria-expanded", String(expanded));
  byId("reset").disabled = !count;
}

function renderRegistry(state, amount = pageSize) {
  frame.selection = list = state;
  const parent = byId("content");
  const title = element("div", "", "bar");
  const skip = action("К найденным записям ↓", () => byId("count").focus(), "plain");
  skip.id = "skip";
  title.append(element("h1", "Реестр безопасности"), skip);
  const tabs = element("nav", "", "tabs");
  tabs.setAttribute("aria-label", "Тип записи");
  tabs.id = "shortcuts";
  for (const [kind, label] of [["", "Все разделы"], ...kinds]) {
    const size = group(kind).length;
    if (!size) continue;
    const button = action(kind === "Case" ? "Случаи" : label, () => changeKind(kind), "tab");
    button.value = kind;
    button.append(element("span", size));
    button.setAttribute("aria-pressed", String(list.kind === kind));
    tabs.append(button);
  }
  const allKinds = action("Все типы ↓", () => {
    const open = tabs.classList.toggle("show-tabs");
    allKinds.setAttribute("aria-expanded", String(open));
    allKinds.textContent = open ? "Свернуть ↑" : "Все типы ↓";
    if (open) tabs.querySelector(".tab").focus({preventScroll: true});
  }, "plain");
  allKinds.id = "show-tabs";
  allKinds.setAttribute("aria-expanded", "false");
  allKinds.setAttribute("aria-controls", tabs.id);
  tabs.append(allKinds);
  const filters = element("section", "", "box filters");
  filters.setAttribute("role", "search");
  filters.setAttribute("aria-label", "Поиск и фильтры");
  const fields = element("div", "", "controls");
  const search = element("input");
  search.id = "search";
  search.type = "search";
  search.maxLength = 220;
  search.autocomplete = "off";
  search.spellcheck = false;
  search.setAttribute("aria-label", "Поиск по записям и свидетельствам");
  search.setAttribute("aria-controls", "results");
  search.placeholder = "ID, прежний ID или текст";
  search.title = "Поиск по записям и свидетельствам";
  search.value = list.q;
  search.oninput = () => {
    if (/[\u0000-\u001f]/.test(search.value)) search.value = search.value.replace(/[\u0000-\u001f]/g, " ");
    list.q = search.value;
    updateTable();
  };
  fields.append(search);
  const extra = element("div", "", "controls extra");
  extra.id = "extra";
  extra.hidden = !expanded;
  const immediate = ["module", "status", "priority", "severity", "rating"];
  for (const key of fieldLabels.keys()) {
    if (permitted(list.kind, key)) (immediate.includes(key) ? fields : extra).append(chooser(key));
  }
  const toggle = action("", () => {
    expanded = !expanded;
    extra.hidden = !expanded;
    renderChips();
  });
  toggle.id = "toggle";
  toggle.setAttribute("aria-controls", "extra");
  const reset = action("Сбросить всё", () => {
    notice();
    renderRegistry({...list, q: "", filters: new Map(), metric: "", from: null});
    refreshAddress();
    byId("search").focus();
  }, "plain");
  reset.id = "reset";
  reset.title = "Сбросить поиск и все условия";
  fields.append(toggle, reset);
  const chips = element("div", "", "chips");
  chips.id = "chips";
  filters.append(fields, extra, chips);

  const tally = element("div", "", "bar tally");
  const count = element("h2");
  count.id = "count";
  count.tabIndex = -1;
  count.setAttribute("role", "status");
  count.setAttribute("aria-atomic", "true");
  const density = action(list.compact ? "Компактно" : "Стандарт", () => {
    list.compact = !list.compact;
    density.textContent = list.compact ? "Компактно" : "Стандарт";
    density.setAttribute("aria-pressed", String(list.compact));
    byId("results").classList.toggle("compact", list.compact);
    refreshAddress();
  });
  density.id = "density";
  density.setAttribute("aria-label", "Компактная плотность строк");
  density.setAttribute("aria-pressed", String(list.compact));
  density.title = "Изменить плотность строк";
  tally.append(count, density, columnControl(), saveControl());
  const results = element("div", "", "table-wrap box");
  results.id = "results";
  results.classList.toggle("compact", list.compact);
  const more = action("Показать ещё", () => {
    const before = visible;
    appendPage(visible + pageSize);
    byId("results").querySelectorAll(".entry")[before]?.focus();
  });
  more.id = "more";
  parent.replaceChildren(title, tabs, filters, tally);
  const note = headings.get(list.kind) ?? "";
  const scope = list.metric ? metrics.get(list.metric).hint : "";
  if (note || scope) parent.append(element("p", [scope, note].filter(Boolean).join(" "), "note"));
  const sharedNote = element("p", "", "note");
  sharedNote.id = "shared-note";
  parent.append(sharedNote);
  if (list.from) {
    const source = element("p", "Связанные записи · ", "note");
    source.append(recordLink(list.from));
    parent.append(source);
  }
  if (restricted) parent.append(element("p", "Запросы и фильтры доступны до перезагрузки. Чтобы открыть их снова, сохраните представление.", "note"));
  parent.append(results, more);
  updateTable(false, amount);
}

function candidates(state) {
  if (state.from) return related(state.from, state.kind);
  return state.metric ? metrics.get(state.metric).items : group(state.kind);
}
function sortedRows(source, state, passages = new Map()) {
  const term = state.q.trim();
  const exact = term && resolveRecord(term);
  const query = normalize(term);
  const words = query.split(/\s+/);
  const items = source.filter(row => {
    const selected = selectedPassages(row, state, words, exact);
    if (selected) {
      if (!selected.entries.length && !selected.documentLink) return false;
      passages.set(row, selected);
    } else if (term && !matchesRecord(row, state.from, words, exact)) return false;
    return [...state.filters].every(([key, choices]) => (selected && key === "outcome") ||
      choices.some(value => values(row, key, state.from, selected).includes(value)));
  });
  const field = state.sort;
  if (field) {
    const keys = new Map(items.map(row => [row, columnValue(row, field, state.from, passages.get(row))]));
    items.sort((a, b) => {
      const first = keys.get(a);
      const second = keys.get(b);
      const empty = val => val === "" || val == null;
      if (empty(first) || empty(second)) return Number(empty(first)) - Number(empty(second));
      const diff = typeof first === "number" && typeof second === "number" ? first - second
        : collator.compare(first, second);
      return (state.descending ? -diff : diff) || collator.compare(a.id, b.id);
    });
  } else if (exact) {
    items.sort((a, b) => Number(b === exact) - Number(a === exact));
  } else if (state.metric === "recent") {
    items.sort((a, b) => collator.compare(recentDate(b), recentDate(a)));
  }
  return items;
}

function coverage(row) {
  const clauses = direct(row, "Requirement", ["implementation map"]);
  return {total: clauses.length, count: clauses.filter(c => observations(c).length).length};
}
function columnValue(row, key, origin, passage) {
  if (linkKinds.has(key)) return related(row, linkKinds.get(key)).length;
  switch (key) {
    case "coverage": {
      const data = coverage(row);
      return data.total ? data.count / data.total : null;
    }
    case "proof": return display(values(row, "resultConfirmation", origin)[0] ?? "unknown", "confirmation");
    case "version": return row.evidenceAt || row.baseline || "";
    case "controls": return row.treatmentNote;
    case "checkDate": {
      const pair = relatedResult(row, origin);
      return pair ? pair.scoped?.date : row.resultDate;
    }
    case "method": return direct(row, "Case", ["check method"])[0]?.id;
    case "date": return recentDate(row) || row.date;
    case "kind": return section(row);
    case "outcome": return display(passage?.value ?? relatedResult(row, origin)?.value ?? outcome(row));
    case "rating": case "projection": case "severity": case "priority":
      return row[key] ? ["Low", "Medium", "High", "Critical", "P3", "P2", "P1", "P0"].indexOf(row[key]) : null;
    case "operation": case "library": case "module":
      return values(row, key, origin, passage).map(v => fieldLabel(v, key)).join(", ");
    case "status": case "applicability": case "implementation": case "confirmation":
      return values(row, key).map(v => display(v, key)).join(", ");
    default: return row[key];
  }
}

function riskColumn(row, key) {
  const box = element("div", "", "column-list");
  if (key === "rating") {
    box.append(tag(row.rating));
    if (row.provisional) box.append(element("small", display(row.ratingBasis)));
    if (row.alternative) box.append(element("small", "Иные условия · " + display(row.alternative)));
    if (row.scenario) box.append(element("small", "Будущий сценарий · " + display(row.scenario)));
  } else {
    box.append(tag(row.projection));
    if (row.projectionBasis === "unaccepted") box.append(element("small", display(row.projectionBasis)));
    if (row.retained) box.append(element("small", "Сохранён · " + display(row.retained)));
  }
  return box;
}

function relatedCount(row, kind) {
  const size = related(row, kind).length;
  if (!size) return element("span", "0", "muted");
  const link = linkTo(kind, String(size), {from: row}, "number");
  link.setAttribute("aria-label", row.id + " · " + kinds.get(kind) + " · " + size);
  return link;
}
function listValues(row, key, passage) {
  const all = values(row, key, list.from, passage);
  if (!all.length) return element("span", "Нет данных", "muted");
  const content = element("div", "", "column-list");
  const context = new Set();
  if (key === "module") {
    for (const [item, reasons] of groupsByRow.get(row).get("Module") ?? []) {
      if ([...reasons].every(label => label.startsWith("Контекст операции"))) {
        for (const name of item.modules) context.add(name);
      }
    }
  }
  const ordered = [...all].sort((a, b) => Number(context.has(a)) - Number(context.has(b)));
  const allIndirect = ordered.every(value => context.has(value));
  if (allIndirect) content.append(element("small", "Контекст операции"));
  function label(value) {
    const node = element("span", fieldLabel(value, key));
    if (!allIndirect && context.has(value)) node.append(element("small", "Контекст операции"));
    return node;
  }
  for (const value of ordered.slice(0, 2)) content.append(label(value));
  if (all.length > 2) {
    const expand = element("details");
    expand.append(element("summary", "Ещё " + (all.length - 2)));
    for (const value of ordered.slice(2)) expand.append(label(value));
    content.append(expand);
  }
  content.title = all.join("\n");
  return content;
}

function cellContent(row, key) {
  if (linkKinds.has(key)) return relatedCount(row, linkKinds.get(key));
  switch (key) {
    case "id": return recordLink(row, row.id, "entry");
    case "title": {
      const link = recordLink(row, row.title, "row-title");
      const selected = displayedPassages.get(row);
      const [proof, finding] = row.kind === "Evidence" ? [row, selected?.finding ?? list.from] : [list.from, row];
      if (proof?.kind !== "Evidence" || finding?.kind !== "Finding") return link;
      const {label, subjects, entries} = selected ?? findingRelation(proof, finding);
      const box = element("div", "", "column-list");
      const showResult = row === proof && list.columns.includes("outcome") && resultSubject(proof);
      const reason = showResult ? [] : [label];
      if (!showResult && !entries.length && resultSubject(proof)) reason.push("Вне проверяемого фрагмента");
      box.append(link);
      if (reason.length || subjects.length) box.append(element("small", [...reason, ...subjects].join(" · ")));
      return box;
    }
    case "method": return linksFor(direct(row, "Case", ["check method"]), "Нет способа");
    case "module": case "library": case "operation": return listValues(row, key, displayedPassages.get(row));
    case "coverage": {
      const {count, total} = coverage(row);
      if (!total) return element("span", "Нет пунктов", "muted");
      return linkTo("Requirement", count + " из " + total, {
        metric: "observed", filters: new Map([["module", row.modules]])
      });
    }
    case "source": return recordLink(row, row.source.split("/").at(-1), "source-name", "source");
    case "date": {
      const {date, sources} = activity.get(row);
      if (!date) return element("span", "Нет данных", "muted");
      const cell = element("div", date, "column-list");
      if (row.dossier) {
        for (const source of sources) cell.append(element("small", activityTitle(row, source)));
      }
      return cell;
    }
    case "controls": {
      const details = element("details", "", "long-value");
      details.append(element("summary", "Условия и меры"), element("p", row.treatmentNote));
      return details;
    }
    case "proof": {
      const pair = relatedResult(row, list.from);
      const proof = pair ? pair.scoped : row.latest?.length === 1 ? lookup(row.latest[0]) : null;
      const status = tag(proof?.confirmation ?? "unknown", "confirmation");
      if (!proof) return status;
      const link = recordLink(proof, "", "", "evidence");
      link.append(status);
      return link;
    }
    case "confirmation": return badge(row);
    case "outcome": {
      const pair = displayedPassages.get(row) ?? relatedResult(row, list.from);
      if (pair) return relatedVerdict(pair);
      return row.kind !== "Case" && !row.caseNotes && (list.columns.includes("proof") || list.columns.includes("confirmation"))
        ? tag(outcome(row)) : resultWithBasis(row);
    }
    case "rating": case "projection": return riskColumn(row, key);
    case "status": return tag(values(row, key)[0] ?? "not-applicable", key);
    case "applicability": case "priority": case "implementation": case "severity":
      return tag(row[key], key);
    case "version": return evidenceVersions(row);
    default: return columnValue(row, key, list.from) || element("span", "Нет данных", "muted");
  }
}

function evidenceVersions(row) {
  const box = element("div", "", "column-list");
  for (const [label, value] of [["Свидетельство", row.evidenceAt], ["База", row.baseline],
    ["Решение", row.decisionBaseline]]) {
    if (!value) continue;
    const component = element("code", value.slice(0, 10));
    component.title = value;
    const field = element("span", label + " · ");
    field.append(component);
    box.append(field);
  }
  return box.childElementCount ? box : element("span", "Не указана", "muted");
}

function updateTable(replace = true, amount = pageSize) {
  if (replace) refreshAddress();
  renderChips();
  const common = [...(shared.get(list.kind) ?? [])].filter(([key]) => !list.columns.includes(key));
  const context = common.map(([key, text]) => columnLabels.get(key) + " · " + text.toLowerCase());
  const note = byId("shared-note");
  note.hidden = !context.length;
  note.textContent = context.length ? "Для всего раздела — " + context.join(" / ") : "";
  const source = candidates(list);
  displayedPassages.clear();
  matches = sortedRows(source, list, displayedPassages);
  const results = byId("results");
  results.replaceChildren();
  byId("count").textContent = "Найдено " + matches.length + " из " + source.length +
    (source.length < rows.length ? " · всего " + rows.length : "");
  if (!matches.length) {
    results.append(element("p", "Совпадений нет. Измените запрос или сбросьте все условия.", "empty"));
    byId("more").hidden = true;
    return;
  }
  const table = element("table", "", "records");
  table.setAttribute("aria-label", kinds.get(list.kind) ?? "Все разделы");
  const head = table.createTHead().insertRow();
  const columns = ["id", "title", ...list.columns];
  const mobileSort = selectControl("sort-select", "Порядок", columns.map(key => [key, columnLabels.get(key)]),
    "По умолчанию");
  mobileSort.field.value = list.sort;
  mobileSort.field.onchange = () => {
    list.sort = mobileSort.field.value;
    list.descending = false;
    updateTable();
    byId("sort-select").focus({preventScroll: true});
  };
  const mobileTools = element("div", "", "mobile-sort");
  const reverse = action(list.descending ? "↓" : "↑", () => {
    list.descending = !list.descending;
    updateTable();
    byId("reverse").focus({preventScroll: true});
  });
  reverse.disabled = !list.sort;
  reverse.id = "reverse";
  reverse.setAttribute("aria-label", list.descending ? "Сортировать по возрастанию" : "Сортировать по убыванию");
  mobileTools.append(mobileSort.label, reverse);
  results.append(mobileTools);
  for (const key of columns) {
    const cell = element("th", "", "col-" + key);
    cell.scope = "col";
    const active = list.sort === key;
    if (active) cell.setAttribute("aria-sort", list.descending ? "descending" : "ascending");
    const button = action(columnLabels.get(key), () => {
      list.descending = list.sort === key && !list.descending;
      list.sort = key;
      updateTable();
      byId("results").querySelector(".col-" + key + " button").focus({preventScroll: true});
    }, "sort");
    const arrow = element("span", active ? list.descending ? "↓" : "↑" : "↕");
    arrow.setAttribute("aria-hidden", "true");
    button.append(arrow);
    cell.append(button);
    head.append(cell);
  }
  table.createTBody();
  results.append(table);
  visible = 0;
  appendPage(amount);
}

function appendPage(amount) {
  const body = byId("results").querySelector("tbody");
  for (const row of matches.slice(visible, amount)) {
    const line = body.insertRow();
    line.dataset.pos = positions.get(row);
    for (const key of ["id", "title", ...list.columns]) {
      const cell = line.insertCell();
      cell.className = "col-" + key;
      cell.dataset.label = columnLabels.get(key);
      cell.append(cellContent(row, key));
    }
  }
  visible = Math.min(amount, matches.length);
  const more = byId("more");
  more.hidden = visible >= matches.length;
  more.textContent = "Показать ещё · " + visible + " из " + matches.length;
}
