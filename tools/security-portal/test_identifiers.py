"""A common corpus for wire aliases, the built graph and browser imports."""

from copy import deepcopy
import unittest

import assurance
import identifiers
import portal
from test_wire import PROJECT, encode, finding, private, read, supplement


VALID = ["К04.2", "K04.2", "k04-2", "Л-004", "ÉTAPE", "Straße", "Σ", "Е", "Ё",
         "_id", "第８", "Ⅳ", "²", "x" * 120, "𐐀" * 60, "İ"]
INVALID = ["", " ", " B", "-old", ".name", "a:b", "a/b", "a?b", "a#b", "a%b",
           "A\n", "a\u202eb", "a‍b", "E\u0301", "🟠", "x" * 121, "𐐀" * 60 + "a",
           "REGISTRY", "analytics", "record", "unavailable", "MAIN", "Search", "checks-query"]
COLLISIONS = [("Straße", "STRASSE"), ("Σ", "ς"), ("σ", "Σ"), ("Ё", "ё"), ("ÉTAPE", "étape"),
              ("K-1", "K-1"), ("ﬃ", "FFI"), ("𐐀", "𐐨"), ("К04.2", "к04.2")]


def snapshot():
    rows = read(encode([finding(), finding("DEMO-78")]))
    for row in rows:
        row["confirmation"] = "unknown"
        row.pop("translation")
    return dict(rows=rows, project=PROJECT, revision=PROJECT, count=len(rows),
                date="2026-04-01", audience="public", documents={r["source"]: r["title"] for r in rows})


class IdentityTests(unittest.TestCase):
    def test_passage_names_include_card_destinations_and_never_consume_partial_ids(self):
        names = {name.casefold(): name for name in ("OPS-1", "OPS-10", "К04.2", "Straße", "Р-2", "Р-2.")}
        self.assertEqual({"OPS-10", "К04.2", "Straße", "Р-2."},
                         identifiers.references("OPS-10. к04.2 STRASSE Р-2.", names))
        self.assertEqual({"OPS-1", "К04.2"}, identifiers.references(
            "[See](../../known-issues/OPS-1.md) [Here](../known-issues/ru/К04.2.md#history)", names))
        for token in ("OPS-12", "X-OPS-1", "OPS-1.extra", "К04.20", "OPS-1.md", "SSTRASSE"):
            self.assertFalse(identifiers.references(token, names))

    def test_existing_addresses_and_unicode_remain_distinct(self):
        public = read(encode([finding(aliases=VALID)]))
        self.assertEqual(public[0]["aliases"], VALID)
        self.assertEqual(supplement([private(aliases=VALID)], [])[0]["aliases"], VALID)
        data = snapshot()
        data["rows"][0]["aliases"] = VALID
        portal.connect(data["rows"], data["documents"], PROJECT)
        self.assertEqual(assurance.comparison(data)[7][0][2], VALID)
        self.assertIn("Straße", portal.render(data).decode())

    def assert_rejected(self, data):
        with self.assertRaises(ValueError):
            portal.connect(deepcopy(data["rows"]), data["documents"], PROJECT)
        with self.assertRaises(ValueError):
            assurance.comparison(data)

    def address_sample(self, field, value):
        data = snapshot()
        first = data["rows"][0]
        if field == "resolvedFindings":
            first.update(status="closed", resolvedFindings=["Former-1"])
            portal.connect(deepcopy(data["rows"]), data["documents"], PROJECT)
            self.assertEqual(assurance.comparison(data)[7][0][40], ["Former-1"])
        first[field] = value if field == "id" else [value]
        return data

    def test_invalid_addresses_stop_all_paths(self):
        for value in INVALID:
            with self.subTest(value=value):
                with self.assertRaises(ValueError):
                    read(encode([finding(aliases=[value])]))
                with self.assertRaises(ValueError):
                    supplement([private(aliases=[value])], [])
                for field in ("id", "aliases", "resolvedFindings"):
                    self.assert_rejected(self.address_sample(field, value))

    def test_global_collisions_across_primary_alias_and_retired_names(self):
        for a, b in COLLISIONS:
            with self.subTest(first=a, second=b):
                with self.assertRaises(ValueError):
                    read(encode([finding(aliases=[a]), finding("DEMO-78", aliases=[b])]))
                with self.assertRaises(ValueError):
                    supplement([private(aliases=[b])], read(encode([finding(aliases=[a])])))
                for field in ("id", "aliases", "resolvedFindings"):
                    data = self.address_sample(field, a)
                    portal.connect(deepcopy(data["rows"]), data["documents"], PROJECT)
                    assurance.comparison(data)
                    data["rows"][1]["aliases"] = [b]
                    self.assert_rejected(data)

    def test_retired_address_is_reserved_but_not_a_rename(self):
        data = snapshot()
        item = data["rows"][0]
        item.update(resolvedFindings=["Former-1"])
        self.assert_rejected(data)
        item["status"] = "closed"
        with self.assertRaises(ValueError):
            supplement([private(aliases=["FORMER-1"])], data["rows"])
        portal.connect(data["rows"], data["documents"], PROJECT)
        packet = assurance.comparison(data)
        self.assertEqual(packet[7][0][2], [])
        self.assertEqual(packet[7][0][40], ["Former-1"])
