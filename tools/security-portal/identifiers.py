"""One address space for canonical, historical and retired portal IDs."""

from functools import cache
import re
import sys
import unicodedata


# Static anchors, routes, generated controls and filter IDs share the document.
# A record cannot shadow one of them, including through a case variant.
_RESERVED = frozenset("""
    skip-main masthead menu audience snapshot versions theme registry checks analytics
    workspace navigation pins main notice content shade detail back previous trail standalone
    close heading record permalink aliases summary basic open source supplement inventory
    translation evidence proof-meta proof dossier-proof dossier-meta observation document
    document-title path raw description body trace graph-toggle graph connections facts
    published published-history events history-title history data comparison unavailable
    graph-kind graph-prev graph-next base target compare-file differences analysis-module
    analysis-gap checks-mode checks-result checks-query save columns skip shortcuts show-tabs
    search extra toggle reset chips count density results more shared-note sort-select reverse
    module status priority severity area library operation confirmation applicability
    implementation rating projection stride outcome resultconfirmation gap
    ratingbasis scenario alternative projectionbasis retained
""".split())
_WORD = re.compile(r"\w[\w.-]*")
VERSION = unicodedata.unidata_version


def claim(names, value):
    """Match the reader's UTF-16 budget and full, locale-independent case fold."""
    if not (isinstance(value, str) and len(value) <= 120 and _WORD.fullmatch(value)
            and len(value.encode("utf-16-le")) <= 240):
        raise ValueError("Invalid portal address")
    key = value.casefold()
    if key in names or key in _RESERVED:
        raise ValueError("Ambiguous portal address")
    names.add(key)


def collect(rows):
    names = set()
    for row in rows:
        aliases, retired = row.get("aliases", []), row.get("resolvedFindings", [])
        if not (isinstance(aliases, list) and len(aliases) <= 48 and
                isinstance(retired, list) and len(retired) <= 48):
            raise ValueError("Invalid portal address list")
        if retired and (row["kind"] != "Finding" or row["status"] != "closed"):
            raise ValueError("Invalid retirement record")
        for value in (row["id"], *aliases, *retired):
            claim(names, value)
    return names


def references(text, addresses):
    """Resolve whole names and known-issue card destinations to canonical records.

    An exact ID takes precedence over a trailing period used as punctuation.
    Historical closure names can lead to a repair without becoming its aliases.
    """
    result = set()
    for token in _WORD.findall(text):
        key = token.casefold()
        target = addresses.get(key) or addresses.get(key.removesuffix("."))
        if target:
            result.add(target)
    for name in re.findall(r"/known-issues/(?:ru/)?([\w.-]+)\.md(?=[#)])", text):
        if target := addresses.get(name.casefold()):
            result.add(target)
    return result


@cache
def rules():
    """Export the builder's Unicode word ranges and non-identity mappings.

    ECMAScript lowercasing is not full case folding. Browser implementations
    can also support more recent Unicode letters than the build interpreter.
    Use the builder's compact table for both operations, including offline.
    """
    ranges, folds = [], []
    for cp in range(sys.maxunicode + 1):
        char = chr(cp)
        if char.isalnum() or char == "_":  # Python's Unicode \w
            if ranges and ranges[-1][1] == cp - 1:
                ranges[-1][1] = cp
            else:
                ranges.append([cp, cp])
        if (folded := char.casefold()) != char:
            folds.append([char, folded])
    return dict(version=VERSION, ranges=ranges, folds=folds, reserved=sorted(_RESERVED))
