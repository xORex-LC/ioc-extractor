"""Cross-check scoped observations against the actual controls and their neighbours."""
import unittest

import catalog
import portal


class ReviewScopes(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        revision = portal.git(portal.PROJECT, "rev-parse", "HEAD").decode().strip()
        cls.docs = portal.snapshot(portal.PROJECT, revision, portal.public_sources())
        cls.rows = {r["id"]: r for r in catalog.rows(cls.docs)}

    def note(self, result, case, *clauses):
        item = self.rows["RESULT-SD-" + result]
        subject = "SD-" + case
        self.assertIn(dict(kind="observation", target=item["id"]), self.rows[subject]["links"])
        note = item["caseNotes"][subject]
        self.assertEqual(["SD-" + case.split(".")[0] + "." + str(n) for n in clauses], note["clauses"])
        return note

    def context(self, case, anchor, mode):
        entries = self.rows["SD-" + case]["caseMaterial"]
        material, = [e for e in entries if e["anchor"] == anchor and e["mode"] == mode]
        return material

    def test_retired_name_and_card_path_link_the_exact_excerpt_without_proving_closure(self):
        project = portal.git(portal.PROJECT, "rev-parse", "HEAD").decode().strip()
        rows, docs, _ = portal.public_snapshot(project)
        portal.connect(rows, docs, project)
        records = {row["id"]: row for row in rows}
        proof = records["RESULT-SD-CSV-04.status"]
        issue = records["OPS-10"]
        self.assertIn("FIND-CSV-41 remains open", proof["caseNotes"]["SD-CSV-04.B-03"]["en"])
        self.assertIn("FIND-CSV-41 остаётся открытым", proof["caseNotes"]["SD-CSV-04.B-03"]["ru"])
        self.assertNotIn("FIND-CSV-41", proof["caseNotes"]["SD-CSV-04.B-01"]["en"])
        self.assertIn("OPS-10", proof["caseNotes"]["SD-CSV-04.B-03"]["findingReferences"])
        self.assertNotIn("OPS-10", proof["caseNotes"]["SD-CSV-04.B-01"].get("findingReferences", []))
        self.assertNotIn("FIND-CSV-41", records)
        self.assertIn(dict(kind="mentions", target="OPS-10"), proof["links"])
        self.assertIn(dict(kind="mentions", target=proof["id"]), issue["incoming"])
        self.assertNotIn("outcome", proof)
        self.assertEqual(["RESULT-SD-CSV-04.ops-10-integration"],
                         [e["target"] for e in issue["links"] if e["kind"] == "verification result"])
        sample = records["RESULT-SD-CSV-02.g03"]
        self.assertIn("known-issues/OUT-2.md", sample["caseNotes"]["SD-OUT-01.B-02"]["en"])
        self.assertNotIn("OUT-2.md", sample["caseNotes"]["SD-CSV-02.B-03"]["en"])
        self.assertEqual({"SD-CSV-02.C-01", "SD-OUT-01.B-02"},
                         {key for key, note in sample["caseNotes"].items()
                          if "OUT-2" in note.get("findingReferences", [])})

    def test_open_review_questions_are_distinct_from_the_health_check_failure(self):
        source = self.rows["RESULT-SD-OPS-05.outputs"]
        self.assertIn("FIND-OPS-54", source["verdictText"]["en"])
        self.assertNotIn("FIND-OPS-53", source["verdictText"]["ru"])
        for case, finding in [("B-01", "FIND-OPS-51"), ("B-02", "FIND-OPS-51"), ("B-03", "FIND-OPS-53")]:
            note = source["caseNotes"]["SD-OPS-05." + case]
            self.assertNotIn("deviations", note)
            for passage in ("assessmentEn", "assessmentRu"):
                self.assertIn(finding, note[passage])
                self.assertNotIn("FIND-OPS-54", note[passage])
                self.assertEqual("G08" in note[passage], case == "B-03")
        tail = source["caseNotes"]["SD-OPS-05.B-03"]
        self.assertIn("independent alarms", tail["assessmentEn"])
        self.assertNotIn("FIND-OPS-53", tail["en"])
        self.assertIn("CR/LF", tail["ru"])

    def test_an_observation_of_release_requires_its_own_primary_evidence(self):
        for folder, phrase in [("", "reservation became available again after close"),
                               ("ru/", "удалось занять повторно"), ("", "its partial was gone"),
                               ("ru/", "промежуточный файл исчез")]:
            path = catalog.SEC + folder + "verification/smb-pilot-review.md"
            self.assertEqual(1, self.docs[path].count(phrase))
            with self.subTest(removed=phrase), self.assertRaises(ValueError):
                catalog.rows({**self.docs, path: self.docs[path].replace(phrase, "")})

    def test_analysis_partitions_callers_and_response_size_in_both_languages(self):
        readiness = self.context("OPS-04.B-02", "callers", "inspection")
        limit = self.context("OPS-04.B-03", "callers", "inspection")
        for language in ("en", "ru"):
            self.assertIn("FIND-OPS-42", readiness[language])
            self.assertNotIn("FIND-OPS-43", readiness[language])
            self.assertIn("FIND-OPS-43", limit[language])
            self.assertNotIn("FIND-OPS-42", limit[language])
        self.assertIn("JSON", readiness["en"])
        self.assertIn("response byte", limit["en"])
        self.assertNotIn("observation", {e["kind"] for e in self.rows["SD-OPS-04.B-03"]["links"]})

    def test_paper_withdrawal_names_two_cases_but_did_not_reach_installed_clients(self):
        for case in ("BUILD-04.B-03", "BUILD-04.C-01"):
            scope = self.context(case, "g09", "tabletop")
            self.assertEqual(["SD-BUILD-04.3"], scope["clauses"])
            self.assertIn("No notification", scope["en"])
            self.assertIn("не испытывали", scope["ru"])
            for row in self.rows.values():
                note = row.get("caseNotes", {}).get("SD-" + case, {})
                self.assertNotIn("SD-BUILD-04.3", note.get("clauses", []))
        self.assertNotIn("observation", {e["kind"] for e in self.rows["SD-BUILD-04.B-03"]["links"]})

    def test_every_reading_link_opens_the_section_it_quotes(self):
        for row in self.rows.values():
            for context in row.get("caseMaterial", []):
                source = self.rows[context["review"]]
                target = self.rows[context.get("sourceRecord", source["id"])]
                with self.subTest(case=row["id"], target=target["id"]):
                    self.assertEqual(source["source"], target["source"])
                    self.assertEqual(context["anchor"], target["anchor"])
                    self.assertIn('id="' + target["anchor"] + '"', self.docs[target["translation"]])

    def test_ownership_conflict_links_the_called_experiment_without_second_execution(self):
        ref = self.context("SMB-03.B-04", "residual", "dependency")
        self.assertEqual("RESULT-SD-SMB-02.residual", ref["reference"])
        self.assertEqual("SD-SMB-02.B-03", ref["referenceCase"])
        self.assertIn("#finding-13", ref["ru"])
        self.assertIn("even when the file is intact", ref["en"])
        self.assertEqual(["SD-SMB-03.6", "SD-SMB-03.7"], ref["clauses"])
        check = self.rows["SD-SMB-03.B-04"]
        self.assertEqual(["RESULT-SD-SMB-03.residual"],
                         [e["target"] for e in check["links"] if e["kind"] == "observation"])
        observed = self.note("SMB-02.residual", "SMB-02.B-03", 1, 2)
        self.assertEqual(["FIND-SMB-13"], observed["deviations"])
        self.assertEqual("SD-SMB-02.2", observed["deviationClause"])
        self.assertNotIn("deviations", self.note("SMB-03.residual", "SMB-03.B-04", 6))

    def test_mixed_csv_cohorts_have_one_set_of_totals_and_distinct_input_fragments(self):
        record = self.rows["RESULT-SD-CSV-02.local"]
        headers = self.note("CSV-02.local", "CSV-02.B-01", 1)
        syntax = self.note("CSV-02.local", "CSV-02.B-02", 2)
        for lang, words, header, encoding in (
                ("en", ("Five accepted", "Seven refused", "Four separate managed deliveries"),
                 "duplicate headers", "malformed encoding"),
                ("ru", ("В пяти примерах", "Семь отказов", "Четыре отдельные поставки"),
                 "дубликатом заголовка", "ошибкой кодировки")):
            for word in words:
                self.assertNotIn(word, headers[lang])
                self.assertNotIn(word, syntax[lang])
                self.assertEqual(1, record["series"][lang].count(word))
            self.assertIn(header, headers[lang])
            self.assertNotIn(header, syntax[lang])
            self.assertIn(encoding, syntax[lang])
            self.assertNotIn(encoding, headers[lang])
            for part in (headers, syntax):
                self.assertIn("REJECTED", part[lang])
                self.assertIn("\n[…]\n", part[lang])

    def test_probe_requires_the_measured_failure_not_just_the_setup(self):
        for prefix, observation in (("", "SQL NULL raised"), ("ru/", "SQL NULL вызвал")):
            path = catalog.SEC + prefix + "verification/service-review.md"
            self.assertEqual(1, self.docs[path].count(observation))
            with self.assertRaises(ValueError):
                catalog.rows({**self.docs, path: self.docs[path].replace(observation, "Missing")})

    def test_incomplete_or_conflicting_context_requires_reconciliation(self):
        for path, phrase, changed in (
                ("verification/smb-import-copy", "smb-import-queue-review.md#finding-13",
                 "smb-import-queue-review.md#finding-12"),
                ("ru/verification/build-04", "B-03 и C-01.**", "B-03.**"),
                ("verification/ops-04", "\n\n**FIND-OPS-43 · Low", " **FIND-OPS-43 · Low"),
                ("ru/verification/csv-02", "Семь отказов.", "Все приняты."),
                ("verification/ops-05", "Keep credentials out of arguments", "Revised recommendation")):
            file = catalog.SEC + path + "-review.md"
            with self.subTest(path=path):
                self.assertEqual(1, self.docs[file].count(phrase))
                with self.assertRaises(ValueError):
                    catalog.rows({**self.docs, file: self.docs[file].replace(phrase, changed)})

    def test_local_status_controls_do_not_borrow_the_integration_pass(self):
        local = "CSV-04.ops-10-verification"
        result = self.rows["RESULT-SD-" + local]
        integration = self.rows["RESULT-SD-CSV-04.ops-10-integration"]
        for item in (result, integration):
            self.assertEqual(("PASS", "SD-CSV-04.B-03", "SD-CSV-04.3"),
                             (item["outcome"], item["checkedCase"], item["checkedRequirement"]))
        self.assertNotIn("caseNotes", integration)
        self.assertNotIn("evidenceAt", result)
        status = self.note(local, "CSV-04.B-01", 1)
        health = self.note(local, "OPS-04.B-02", 2)
        for part in (status, health):
            self.assertIn("HTTP 503", part["en"])
            self.assertIn("та же очередь читается", part["ru"])
        self.assertIn("six tables", status["en"])
        self.assertIn("только SELECT", status["ru"])
        self.assertNotIn("DOWN and HTTP 200", status["en"])
        self.assertIn("DOWN and HTTP 200", health["en"])
        self.assertNotIn("six tables", health["en"])
        self.assertIn("218 observations", self.context("OPS-05.C-01", "ops-10-verification", "fixture")["en"])

    def test_cli_observations_require_the_same_mode_and_effect_in_both_languages(self):
        for language, token, replacement in (
                ("", "fixed 12-hour validity", "fixed 24-hour validity"),
                ("ru/", "с регистрацией порядка и сроком", "без регистрации порядка и со сроком"),
                ("", "Dry run created no", "Ordinary run created no"),
                ("ru/", "При `--dry-run` не появилось", "Без `--dry-run` не появилось"),
                ("", "control returned 0", "control returned 1"),
                ("ru/", "пять артефактов и вернул код 0", "пять артефактов и вернул код 1"),
                ("", "before hashes returned 1", "before hashes returned 0"),
                ("ru/", "перед hashes команда вернула 1", "перед hashes команда вернула 0"),
                ("", "identical bytes returned 0", "identical bytes returned 1"),
                ("ru/", "на тех же байтах вернул 0", "на тех же байтах вернул 1")):
            path = catalog.SEC + language + "verification/document-intake-review.md"
            with self.subTest(path=path, change=replacement):
                self.assertEqual(1, self.docs[path].count(token))
                changed = self.docs[path].replace(token, replacement)
                with self.assertRaises(ValueError):
                    catalog.rows({**self.docs, path: changed})

    def test_control_failure_and_recovery_follow_their_own_input(self):
        for case, clause in (("DOC-01.B-01", 4), ("DOC-05.B-03", 2)):
            preview = self.note("DOC-01.residual", case, clause)
            self.assertIn("Dry run created no business rows", preview["en"])
            self.assertIn("не появилось бизнес-строк", preview["ru"])
            self.assertNotIn("five artifacts", preview["en"])
            self.assertNotIn("пять артефактов", preview["ru"])
        commit = self.note("DOC-01.residual", "DOC-01.B-03", 5)
        for token in ("completed five artifacts", "three of five", "rank 2"):
            self.assertIn(token, commit["en"])
        self.assertIn("пять артефактов", commit["ru"])
        self.assertNotIn("Dry run created", commit["en"])
        self.assertNotIn("не появилось бизнес-строк", commit["ru"])
        for case in ("DOC-02.B-01", "STATE-02.B-02"):
            race = self.note("DOC-02.residual", case, 1 if case.startswith("DOC") else 2)
            self.assertIn("version 10", race["en"])
            self.assertIn("one command succeeded", race["en"])
        self.assertIn("no blocked slices", self.note("STATE-06.delivery", "LIB-01.B-02", 2)["en"])

    def test_cross_profile_recovery_only_credits_the_measured_step(self):
        for result, case, clause, token in (
                ("CSV-01.queue", "SMB-02.B-01", 1, "without a receipt"),
                ("SMB-02.current-evidence", "CSV-04.B-02", 2, "CLAIMING"),
                ("STATE-02.g01", "SMB-02.B-04", 5, "Matching proof"),
                ("STATE-01.local", "CSV-03.B-02", 2, "CSV in"),
                ("STATE-01.local", "DOC-01.B-03", 5, "Document, second artifact"),
                ("STATE-03.g04", "STATE-02.B-01", 1, "STAGED"),
                ("OPS-07.external", "STATE-03.B-02", 2, "WAL"),
                ("OPS-04.aggregate", "CSV-04.B-03", 3, "SNAPSHOT_PINNED")):
            with self.subTest(result=result, case=case):
                note = self.note(result, case, clause)
                self.assertIn(token, note["en"])
                if case == "SMB-02.B-01":
                    # The prior source stayed at the head and blocked an independent delivery.
                    self.assertEqual(["FIND-SMB-03"], note["deviations"])
                    self.assertNotIn("outcome", self.rows["RESULT-SD-CSV-01.queue"])
                else:
                    self.assertNotIn("deviations", note)
        self.assertNotIn("Document, second artifact", self.note("STATE-01.local", "CSV-03.B-02", 2)["en"])
        self.assertNotIn("CSV in", self.note("STATE-01.local", "DOC-01.B-03", 5)["en"])

    def test_summaries_and_local_fixtures_do_not_supply_an_extra_run(self):
        for case, number in (("SMB-02.B-05", 7), ("SMB-02.B-07", 8)):
            ref = self.context(case, "residual", "summary")
            self.assertEqual(["SD-SMB-02." + str(number)], ref["clauses"])
            self.assertEqual("RESULT-SD-CSV-04.replay", ref["reference"])
            self.assertNotIn("SD-" + case, self.rows["RESULT-SD-SMB-02.residual"]["caseNotes"])
        self.assertEqual(["SD-SMB-02.6"], self.context(
            "SMB-02.B-05", "current-evidence", "readout")["clauses"])
        self.assertIn("local 0.3.0 JARs", self.context("LIB-01.C-01", "admission", "fixture")["en"])
        inventory = self.rows["RESULT-SERVICE-REVIEW.inventory"]
        self.assertEqual(["SD-BUILD-01.C-01"], list(inventory["caseNotes"]))
        self.assertEqual([], inventory["caseNotes"]["SD-BUILD-01.C-01"]["clauses"])
        fixture = self.context("BUILD-03.C-01", "inventory", "fixture")
        self.assertIn("inspected local build", fixture["en"])
        self.assertNotIn("outcome", inventory)

    def test_two_recovery_findings_have_separate_written_assessments(self):
        for anchor, case, number, finding, marker in (
                ("restart", "OPS-07.B-01", 1, "FIND-OPS-72", "last four cases still requested start"),
                ("removal", "OPS-07.B-02", 2, "FIND-OPS-71", "without deleting anything")):
            part = self.note("OPS-07." + anchor, case, number)
            self.assertEqual([finding], part["deviations"])
            self.assertIn(marker, part["en"])
            for key in ("assessmentEn", "assessmentRu"):
                self.assertIn(finding, part[key])
            self.assertNotIn("outcome", self.rows["RESULT-SD-OPS-07." + anchor])

    def test_rewording_both_case_headings_cannot_silently_drop_a_reviewed_section(self):
        for name, prefix in (("ops-05", "B-01–B-03"), ("doc-04", "B-03"), ("lib-01", "B-02")):
            with self.subTest(review=name):
                docs = self.docs.copy()
                for language in ("", "ru/"):
                    path = catalog.SEC + language + "verification/" + name + "-review.md"
                    key = "### " + prefix + " · "
                    self.assertEqual(1, docs[path].count(key))
                    docs[path] = docs[path].replace(key, "### ")
                with self.assertRaisesRegex(ValueError, "reviewed section"):
                    catalog.rows(docs)

    def test_mismatch_in_one_language_invalidates_the_supplement(self):
        for name, old, new in (("service", "9908d58388b9", "0908d58388b9"),
                               ("csv-04", "шесть таблиц", "семь таблиц"),
                               ("ops-07", "на хосте не наблюдали.", "TODO")):
            path = catalog.SEC + "ru/verification/" + name + "-review.md"
            with self.subTest(source=name):
                self.assertEqual(1, self.docs[path].count(old))
                with self.assertRaises(ValueError):
                    catalog.rows({**self.docs, path: self.docs[path].replace(old, new)})
