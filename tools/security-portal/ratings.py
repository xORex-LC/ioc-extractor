"""Read the scoped estimates of the risk register, using the project's own matrix."""

import re


_LEVEL = r"(?:Low|Medium|High|Critical)"
_FORMULA = re.compile(rf"\b({_LEVEL}) × ({_LEVEL}) = ({_LEVEL})\b")
_ROW = re.compile(r"^\| (RISK-[A-Z]+-\d\d)\b")
_MATRIX = re.compile(r"^\| (High|Medium|Low) \| (\w+) \| (\w+) \| (\w+) \| (\w+) \|$", re.M)
_IMPACTS = ("Low", "Medium", "High", "Critical")


def _require(ok):
    if not ok:
        raise ValueError("Unrecognised or inconsistent risk assessment")


def _scale(convention):
    table = convention.split('<a id="risk"></a>\n', 1)
    _require(len(table) == 2)
    section = table[1].split("\n<a id=", 1)[0]
    _require(" | Low | Medium | High | Critical |" in section)
    rows = _MATRIX.findall(section)
    _require(len(rows) == 3 and {row[0] for row in rows} == {"Low", "Medium", "High"})
    result = {(row[0], axis): level for row in rows for axis, level in zip(_IMPACTS, row[1:])}
    _require(set(result.values()) <= set(_IMPACTS))
    return result


def _formulas(text, matrix):
    matches = list(_FORMULA.finditer(text))
    _require(len(matches) == text.count("×"))
    for value in matches:
        _require(matrix.get((value[1], value[2])) == value[3])
    return matches


def _basis(anchor, lead, heading, estimate):
    """The SMB and document-intake qualifiers belong to the whole table."""
    explicit = bool(re.search(r"\((?:provisional|предварительно)\)", estimate))
    if anchor == "doc":
        _require(lead.endswith((" · proposed ratings", " · предварительная оценка")))
        return "proposed-rating", explicit
    if anchor in {"smb-fetch", "queue", "copy"}:
        _require(re.search(r"^(?:Provisional (?:estimates|for)|Предварительные оценки|Предварительно для)\b",
                           lead, re.M))
        return "provisional-rating", explicit
    _require(heading in {"| Risk | Current | Rationale and treatment | If verified |",
                         "| Риск | Сейчас | Обоснование и меры | После подтверждения |"})
    return ("provisional-rating" if explicit else "initial-rating"), explicit


def _residual(treatment, matrix):
    """A retained level is not by itself a forecast or a risk decision."""
    last = treatment[-1]
    formulas = _formulas(last, matrix)
    forecasts = [(value[3], "forecast") for value in formulas]
    for pattern, basis in (
            (rf"(?:Projected residual|Прогноз остаточного риска) ({_LEVEL})\b", "forecast"),
            (rf"(?:^|\. )({_LEVEL}) (?:is conditional on|conditional on|зависит от|при проверенных)\b",
             "forecast"),
            (rf"(?:Residual|Остаточный) ({_LEVEL}) (?:is unaccepted|не принят)\b", "unaccepted")):
        forecasts.extend((value, basis) for value in re.findall(pattern, last))
    # Some tables give the reason to retain a level next to a separate
    # numerical forecast. "Medium remains unconfirmed" is not retention.
    retained = []
    for cell in treatment:
        retained.extend(re.findall(
            rf"\b(?:Keep|Retain|and retain|[Сс]охранить|[Сс]охранять|остаётся) ({_LEVEL})\b", cell))
        retained.extend(re.findall(
            rf"\b({_LEVEL}) (?:remains for|остаётся для|сохраняется для)\b", cell))
    _require(len(forecasts) <= 1 and len(retained) <= 1)
    # Never infer a decision from arbitrary level words or an owner agreeing to a clause.
    _require(not re.search(rf"(?:Residual|Остаточный) {_LEVEL}\b", last)
             or forecasts and forecasts[0][1] == "unaccepted")
    fields = {}
    if forecasts:
        fields["projection"], fields["projectionBasis"] = forecasts[0]
    if retained:
        fields["retained"], = retained
    return fields, [value.groups() for value in formulas]


def _read(text, matrix):
    result = {}
    anchor, lead, heading = None, [], None
    for line in text.splitlines():
        if match := re.fullmatch(r'<a id="([\w-]+)"></a>', line):
            anchor, lead, heading = match[1], [], None
        elif line.startswith("## "):
            if lead:
                anchor = None
            lead, heading = [line], None
        elif line.startswith(("| Risk ", "| Риск ")):
            _require(heading is None)
            heading = line
        elif match := _ROW.match(line):
            key = match[1]
            _require(anchor and heading and line.endswith("|") and key not in result)
            cells = [part.strip() for part in line[1:-1].split("|")]
            _require(len(cells) == len(heading.split("|")) - 2)
            start = 2 if cells[1].startswith("THR-") else 1
            estimate = cells[start]
            context = "\n".join(lead).strip()
            basis, explicit = _basis(anchor, context, heading, estimate)
            values = _formulas(estimate, matrix)
            _require(1 <= len(values) <= 2)
            fields, residual = _residual(cells[start + 1:], matrix)
            if values[0].start() == 0:
                fields.update(rating=values[0][3], ratingBasis=basis, provisional=basis != "initial-rating")
                if len(values) == 2:
                    fields["alternative"] = values[1][3]
            else:
                _require(len(values) == 1 and re.search(
                    r"\b(?:Proposed (?:design|parallel sources)|Проект|При независимых источниках)\b",
                    estimate[:values[0].start()]))
                fields.update(scenario=values[0][3], ratingBasis="future-scenario")
            # Even a repeated explicit qualifier and both formula axes must agree in translation.
            structural = (anchor, explicit, [value.groups() for value in values], residual, fields)
            result[key] = (structural, context + "\n" + heading)
        elif heading is None and line:
            lead.append(line)
    return result


def assessments(source, translation, convention, translated_convention):
    """Validate both editions. Keep conditions in the comparison fingerprint."""
    matrix = _scale(convention)
    _require(matrix == _scale(translated_convention))
    main, other = _read(source, matrix), _read(translation, matrix)
    _require(main and main.keys() == other.keys())
    result = {}
    for key, (structural, context) in main.items():
        _require(structural == other[key][0])
        anchor, _, _, _, fields = structural
        result[key] = dict(anchor=anchor, ratingContext=context, **fields)
    return result
