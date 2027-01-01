"""Independent plan and protocol checks for observations outside case headings."""

import unittest

import catalog
import portal
from test_review_sections import HEADED_SUBJECTS


# These are the new requirement subjects, not the number of paragraphs, tests
# or extra observation links. Some new episodes concern an already observed subject.
ADDITIONAL = """
    SMB-01.3 SMB-01.6 SMB-02.1 SMB-02.2 SMB-02.5 SMB-02.7 SMB-02.8 SMB-03.5 SMB-03.6 SMB-03.7
    DOC-01.4 DOC-01.5 DOC-02.1 DOC-02.2
    DOC-03.1 DOC-03.2 DOC-03.3 DOC-04.1 DOC-04.2 DOC-05.1 DOC-05.2 DOC-05.3
    CSV-01.1 CSV-01.2 CSV-02.1 CSV-02.2 CSV-02.3 CSV-03.1 CSV-03.2
    STATE-02.1 STATE-02.2 STATE-04.1 STATE-04.2 OUT-02.1 OPS-01.1 OPS-01.2 OPS-03.1
    OPS-06.1 LIB-04.1 LIB-04.2 BUILD-01.1 BUILD-01.2 BUILD-02.1 BUILD-02.2
    BUILD-04.1 BUILD-04.2 BUILD-05.1 BUILD-05.2
"""


OBSERVED = {"SD-" + code for code in (HEADED_SUBJECTS + ADDITIONAL).split()}


class ReviewNotes(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        sha = portal.git(portal.PROJECT, "rev-parse", "HEAD").decode().strip()
        cls.docs = portal.snapshot(portal.PROJECT, sha, portal.public_sources())
        cls.records = {row["id"]: row for row in catalog.rows(cls.docs)}

    def episodes(self, subject):
        case = self.records["SD-" + subject]
        return {edge["target"]: self.records[edge["target"]]
                for edge in case["links"] if edge["kind"] == "observation"}

    def note(self, evidence, case):
        return self.episodes(case)["RESULT-SD-" + evidence]["caseNotes"]["SD-" + case]

    def test_secondary_paths_match_their_own_plan_even_if_the_clause_was_already_counted(self):
        # Check both directions of the paths. Removing one source here can
        # leave the aggregate set of observed clauses entirely unchanged.
        for episode, case, clause, en, ru in (
                ("OPS-04.aggregate", "OPS-02.B-02", "OPS-02.2",
                 "Forty consecutive failures", "После 40 отказов"),
                ("BUILD-01.g09", "BUILD-01.C-01", None, "31,801", "31 801"),
                ("BUILD-03.refresh", "BUILD-03.B-01", "BUILD-03.1", "one omitted digest", "одного хеша"),
                ("BUILD-03.refresh", "BUILD-03.B-02", "BUILD-03.2",
                 "The synthetic key", "Синтетический ключ"),
                ("DOC-05.preview", "DOC-01.B-01", "DOC-01.4", "Three projections", "три проекции"),
                ("LIB-01.restart", "STATE-06.B-01", "STATE-06.1",
                 "no extra writes", "не вызвали лишних записей"),
                ("CSV-02.g03", "OUT-01.B-02", "OUT-01.2",
                 "independent strict CSV parser", "Независимый строгий разбор"),
                ("STATE-02.residual", "CSV-03.B-02", "CSV-03.2", "FINALIZING", "FINALIZING")):
            with self.subTest(case=case, episode=episode):
                part = self.note(episode, case)
                self.assertEqual(["SD-" + clause] if clause else [], part["clauses"])
                self.assertIn(en, part["en"])
                self.assertIn(ru, part["ru"])
                self.assertNotIn("deviations", part)
                self.assertNotIn("outcome", self.records["RESULT-SD-" + episode])
        self.assertIn("Unit control and validation were simulated", self.note("OPS-04.aggregate", "OPS-02.B-02")["en"])
        self.assertNotIn("503", self.note("OPS-04.aggregate", "OPS-02.B-02")["en"])
        self.assertIn("excludes service descriptors", self.note("BUILD-01.g09", "BUILD-01.C-01")["en"])
        self.assertIn("No preview IOC", self.note("DOC-05.preview", "DOC-01.B-01")["en"])
        self.assertIn("in-memory transport", self.note("LIB-01.restart", "STATE-06.B-01")["en"])
        self.assertIn("did not exercise a spreadsheet", self.note("CSV-02.g03", "OUT-01.B-02")["en"])
        for case in ("STATE-06.B-02", "STATE-06.C-01"):
            self.assertNotIn("RESULT-SD-LIB-01.restart", self.episodes(case))

    def test_summary_is_linked_to_the_underlying_experiment(self):
        for case, summary, underlying in (
                ("BUILD-05.B-01", "BUILD-05.residual", "BUILD-05.g09"),
                ("BUILD-05.B-02", "BUILD-05.residual", "BUILD-05.g09"),
                ("CSV-03.B-02", "CSV-03.residual", "STATE-02.residual")):
            with self.subTest(case=case):
                part = self.note(summary, case)
                target = "RESULT-SD-" + underlying
                self.assertEqual(target, part["reference"])
                self.assertIn(target, self.episodes(case))
                self.assertIn({"kind": "summary of", "target": target}, self.episodes(case)["RESULT-SD-" + summary]["links"])
                self.assertNotIn("outcome", self.records["RESULT-SD-" + summary])
        self.assertNotIn("reference", self.note("BUILD-05.residual", "BUILD-05.C-01"))

    def test_controls_in_one_paragraph_do_not_bleed_into_the_neighbouring_search(self):
        for language, counts, recovery, queue, failed, missing in (
                ("en", "2, 0, 0 and 1", "Recovery of one delivery", "held head", "scanner failure", "stub reports absent"),
                ("ru", "2, 0, 0 и 1", "восстановлении одной поставки", "голову очереди", "отказе любой", "без отчётов")):
            writes = self.note("CSV-03.residual", "CSV-03.B-01")[language]
            restart = self.note("CSV-03.residual", "CSV-03.B-02")[language]
            self.assertIn(counts, writes)
            self.assertNotIn(recovery, writes)
            self.assertIn(recovery, restart)
            self.assertNotIn(counts, restart)
            self.assertIn(queue, self.note("DOC-03.disposition", "DOC-03.B-03")[language])
            self.assertNotIn(queue, self.note("DOC-03.disposition", "DOC-01.B-02")[language])
            reports = self.note("BUILD-03.refresh", "BUILD-03.B-01")[language]
            credentials = self.note("BUILD-03.refresh", "BUILD-03.B-02")[language]
            self.assertIn(missing, reports)
            self.assertNotIn(failed, reports)
            self.assertIn(failed, credentials)
            self.assertNotIn(missing, credentials)

    def test_input_path_and_publication_checks_retain_their_limits(self):
        control = self.note("CSV-02.g03", "CSV-02.C-01")
        self.assertEqual([], control["clauses"])
        for lang, tokens in (("en", ("identical bytes", "host-masks-v1", "no import delivery", "3 and 0", "spreadsheet")),
                             ("ru", ("одинаковыми байтами", "host-masks-v1", "квитанций импорта нет", "3 и 0", "Табличные"))):
            for term in tokens:
                self.assertIn(term, control[lang])
            self.assertIn("fill-missing", self.note("CSV-03.residual", "CSV-03.B-01")[lang])
            self.assertNotIn("fill-missing", self.note("CSV-03.residual", "CSV-03.B-02")[lang])
            self.assertIn("Trusted Time 0.3.0", self.note("BUILD-05.residual", "BUILD-05.C-01")[lang])
            for suffix in ("01", "02"):
                self.assertNotIn("Trusted Time", self.note("BUILD-05.residual", "BUILD-05.B-" + suffix)[lang])
                self.assertIn("247", self.note("BUILD-05.g09", "BUILD-05.B-" + suffix)[lang])

    def test_distinct_exercises_sharing_a_source_paragraph(self):
        for episode, first, second, left, right in (
                ("BUILD-05.g09", "01", "02", ("foreign or changed", "чужих или изменённых"),
                 ("without re-upload", "без повторной загрузки")),
                ("BUILD-02.g09", "01", "02", ("OIDC", "OIDC"), ("16 local", "16 локальных")),
                ("BUILD-02.residual", "01", "02", ("added write", "добавленные права"), ("25 combinations", "25 сочетаний")),
                ("CSV-01.local", "01", "02", ("atomic transfer", "атомарного переноса"), ("65 bytes", "65 байтах")),
                ("CSV-04.g08", "01", "03", ("private candidate marker", "Закрытая метка"), ("missing table", "отсутствии таблицы")),
                ("STATE-04.residual", "01", "02", ("exact UTC", "точном UTC"), ("paused legacy", "переход старых данных"))):
            for lang, a, b in zip(("en", "ru"), left, right, strict=True):
                with self.subTest(episode=episode, language=lang):
                    name = episode.split(".")[0] + ".B-"
                    one, two = self.note(episode, name + first)[lang], self.note(episode, name + second)[lang]
                    self.assertIn(a, one)
                    self.assertNotIn(a, two)
                    self.assertIn(b, two)
                    self.assertNotIn(b, one)

    def test_losing_either_report_control_or_the_recovery_link_requires_reconciliation(self):
        for name, english, russian in (
                ("build-03", "stub reports absent", "без отчётов заглушек"),
                ("build-03", "missing JSON", "отсутствие JSON"),
                ("build-03", "one omitted digest", "пропуск одного хеша"),
                ("build-03", "It accepted full coverage", "Полный набор прошёл"),
                ("csv-03", "state-02-review.md#residual", "state-02-review.md#residual"),
                ("csv-04", "This confirms [FIND-SMB-04]", "Это подтверждает [FIND-SMB-04]")):
            for base, part in ((catalog.REVIEWS, english), (catalog.REVIEWS.replace("/verification", "/ru/verification"), russian)):
                path = base + name + "-review.md"
                with self.subTest(path=path, text=part):
                    self.assertIn(part, self.docs[path])
                    changed = self.docs[path].replace(part, "TODO")
                    with self.assertRaises(ValueError):
                        catalog.rows({**self.docs, path: changed})

    def test_trust_intervals_and_recovery_authority_have_different_subjects(self):
        clock = self.note("LIB-04.residual", "LIB-04.B-01")
        proof = self.note("LIB-04.residual", "LIB-04.B-02")
        for language, recovery, denial in (("en", "matching revoked proof", "Repeating that authorization failed"),
                                           ("ru", "С совпадающим идентификатором", "Повтор отклонён")):
            for term in ("maximumUncertainty", "freshFor", "HOLDOVER", "CONFIRMED"):
                self.assertIn(term, clock[language])
                self.assertNotIn(term, proof[language])
            self.assertIn(recovery, proof[language])
            self.assertIn(denial, proof[language])
            self.assertNotIn(denial, clock[language])

    def test_both_failures_and_recovery_are_visible_in_document_and_slice_cases(self):
        for proof, case, terms in (
                ("DOC-01.residual", "DOC-01.B-03", ("three of five", "new ID", "TERMINAL")),
                ("DOC-02.residual", "DOC-02.B-01", ("conflict", "advanced the hold first")),
                ("DOC-03.disposition", "DOC-01.B-02", ("preserved the retry limit", "third launch was refused")),
                ("DOC-05.policy", "DOC-05.B-02", ("FATAL", "no projection", "clean run wrote both")),
                ("DOC-05.preview", "DOC-05.B-03", ("Exit 1", "Three projections", "missing masks CSV", "No preview IOC")),
                ("OUT-02.residual", "OUT-02.B-01", ("Before publication", "SKIPPED", "Time revoked")),
                ("OUT-03.g05", "OUT-02.B-01", ("same-length", "after restoration"))):
            with self.subTest(case=case):
                note = self.note(proof, case)
                for term in terms:
                    self.assertIn(term, note["en"])
        self.assertEqual(["SD-DOC-01.5"], self.note("DOC-03.disposition", "DOC-01.B-02")["clauses"])
        self.assertNotIn("SD-DOC-01.2", OBSERVED)
        self.assertFalse(self.episodes("OUT-02.B-02"))
        control, = self.records["SD-OUT-02.B-02"]["caseMaterial"]
        self.assertIn("SKIPPED", control["en"])
        self.assertIn("unchanged canonical row", control["en"])
        self.assertEqual("control", control["mode"])
        for proof, case, finding in (("DOC-02.access", "DOC-02.B-02", "FIND-DOC-22"),
                                     ("DOC-03.disposition", "DOC-03.B-03", "FIND-DOC-33"),
                                     ("DOC-05.preview", "DOC-05.B-03", "FIND-DOC-53")):
            self.assertEqual([finding], self.note(proof, case)["deviations"])
            self.assertNotIn("outcome", self.records["RESULT-SD-" + proof])
        self.assertNotIn("deviations", self.note("DOC-03.disposition", "DOC-01.B-02"))

    def test_distinct_observed_subjects_are_not_the_union_of_all_case_plans(self):
        actual = {link["target"] for item in self.records.values() if item["kind"] == "Evidence"
                  for link in item["links"] if link["kind"] in {"observed clause", "checked clause"}}
        self.assertEqual(actual, OBSERVED)
        self.assertNotIn("SD-SMB-01.7", actual)
        self.assertNotIn("SD-DOC-01.1", actual)
        self.assertNotIn("SD-BUILD-04.3", actual)

    def test_build_controls_cover_opposite_branches_and_historical_runs(self):
        for proof, case, terms in (
                ("OPS-06.residual", "OPS-06.B-01", ("Removing the worker", "four receipt fields")),
                ("BUILD-01.g09", "BUILD-01.B-02", ("120 nested", "88 staged", "Removing Tika")),
                ("BUILD-01.residual", "BUILD-01.B-01", ("wrong expected", "matching digest", "changed expectation")),
                ("BUILD-02.g09", "BUILD-02.B-01", ("OIDC write access", "read-only contents")),
                ("BUILD-02.residual", "BUILD-02.B-01", ("added write permissions",)),
                ("BUILD-02.g09", "BUILD-02.B-02", ("16 local combinations",)),
                ("BUILD-02.residual", "BUILD-02.B-02", ("25 combinations",)),
                ("BUILD-03.g09", "BUILD-03.B-01", ("security-scan", "138 dependency", "27 distinct hashes")),
                ("BUILD-04.g09", "BUILD-04.C-01", ("recorded release", "annotated")),
                ("BUILD-05.residual", "BUILD-05.C-01", ("b9728477", "15831322876", "15831971964",
                                                      "did not establish explicit approval"))):
            with self.subTest(proof=proof, case=case):
                part = self.note(proof, case)
                for term in terms:
                    self.assertIn(term, part["en"])
        for name in ("B-02", "C-01"):
            archive = self.note("BUILD-01.residual", "BUILD-01." + name)
            self.assertIn("signature failed", archive["en"])
            self.assertEqual(["FIND-BUILD-11"], archive["deviations"])
        self.assertNotIn("signature failed", self.note("BUILD-01.residual", "BUILD-01.B-01")["en"])
        self.assertIn("RESULT-SERVICE-REVIEW.local-execution", self.episodes("BUILD-03.B-01"))
        self.assertIn("RESULT-SERVICE-REVIEW.ops-01", self.episodes("OPS-01.B-01"))
        self.assertIn("RESULT-SERVICE-REVIEW.probe", self.episodes("CSV-04.B-03"))

    def test_the_activation_fixture_does_not_demonstrate_deployment_or_the_response_limit(self):
        activation = self.records["RESULT-SD-OPS-04.activation"]
        self.assertEqual("398bdba1", activation["baseline"])
        self.assertNotIn("outcome", activation)
        note = self.note("OPS-04.activation", "OPS-04.B-02")
        self.assertEqual(["FIND-OPS-42"], note["deviations"])
        self.assertIn("top-level DOWN and nested UP", note["en"])
        self.assertIn("три компонента", note["ru"])
        self.assertFalse(self.episodes("OPS-04.B-03"))
        self.assertFalse(self.episodes("OPS-04.C-01"))
        self.assertIn("RESULT-SD-OPS-05.g08", self.episodes("OPS-05.C-01"))
        self.assertIn("RESULT-SD-OPS-05.g08", self.episodes("CSV-04.B-02"))
        self.assertNotIn("RESULT-SD-OPS-05.g08", self.episodes("CSV-04.C-01"))

    def test_partial_notes_are_bidirectional_and_never_supply_success(self):
        for note in self.records.values():
            if "caseNotes" not in note:
                continue
            self.assertNotIn("evidenceAt", note)
            for case, part in note["caseNotes"].items():
                self.assertNotEqual(case, note.get("checkedCase"))
                self.assertIn(note["id"], self.episodes(case[3:]))
                for lang, source in (("en", note["evidence"]), ("ru", self.docs[note["translation"]])):
                    for fragment in part[lang].split("\n[…]\n"):
                        self.assertTrue(fragment)
                        self.assertIn(fragment, source)
                for key in part["clauses"]:
                    self.assertIn(dict(kind="planned case", target=case), self.records[key]["links"])
                    self.assertTrue(case.startswith(key.split(".")[0] + "."))
                if not part["clauses"]:
                    self.assertTrue(case.endswith(".C-01"))

    def test_utc_cutoff_and_activation_have_distinct_direct_support(self):
        first, second = (self.episodes("STATE-04.B-" + n) for n in ("01", "02"))
        self.assertEqual(list(first), ["RESULT-SD-STATE-04.residual"])
        self.assertEqual({"RESULT-SD-STATE-04.residual", "RESULT-SD-DOC-05.preview"}, second.keys())
        preview = self.note("DOC-05.preview", "STATE-04.B-02")
        self.assertEqual(["SD-STATE-04.2"], preview["clauses"])
        self.assertIn("Legacy rows with activation refused", preview["en"])
        self.assertIn("Explicitly authorised legacy retirement", preview["en"])
        self.assertNotIn("deviations", preview)
        item, = first.values()
        self.assertEqual((item["date"], item["baseline"]), ("2026-12-14", "440b1d51"))
        self.assertNotIn("outcome", item)
        self.assertIn("T + 1 ms", item["caseNotes"]["SD-STATE-04.B-01"]["en"])
        self.assertIn("исходная граница", item["caseNotes"]["SD-STATE-04.B-02"]["ru"])
        self.assertFalse(self.episodes("STATE-04.C-01"))

    def test_shared_profiles_have_only_the_observed_subjects(self):
        shared = self.records["RESULT-SMB-PILOT-REVIEW.g06"]
        self.assertEqual({key: value["clauses"] for key, value in shared["caseNotes"].items()}, {
            "SD-SMB-01.B-06": ["SD-SMB-01.3", "SD-SMB-01.6"],
            "SD-SMB-03.B-05": ["SD-SMB-03.5", "SD-SMB-03.7"]})
        # A normal release is observable. A crash, daemon commit and
        # cancellation of the CSV writer do not follow from these lines.
        fetch = shared["caseNotes"]["SD-SMB-01.B-06"]
        copy = shared["caseNotes"]["SD-SMB-03.B-05"]
        self.assertIn("reservation became available again after close", fetch["en"])
        self.assertIn("удалось занять повторно", fetch["ru"])
        self.assertIn("The harness removed it", fetch["en"])
        self.assertIn("its partial was gone", copy["en"])
        self.assertIn("промежуточный файл исчез", copy["ru"])
        for part in (fetch, copy):
            self.assertIn("waiting thread was interrupted", part["en"])
            self.assertIn("document call returned", part["en"])
            self.assertIn("CSV cancellation", part["en"])
            self.assertIn("отмена CSV", part["ru"])
        self.assertNotIn("outcome", shared)
        self.assertEqual(set(shared["operations"]), {"SD-SMB-01", "SD-SMB-03"})
        self.assertFalse(self.episodes("SMB-02.B-06"))
        self.assertEqual(set(self.episodes("SMB-02.B-07")),
                         {"RESULT-SD-CSV-04.replay", "RESULT-SD-CSV-04.expiry"})
        restored = self.records["RESULT-SD-OPS-07.external"]["caseNotes"]["SD-OPS-07.C-01"]
        self.assertEqual(restored["clauses"], ["SD-OPS-07.1", "SD-OPS-07.2"])
        self.assertEqual(self.records["RESULT-SD-DOC-01.residual"]["caseNotes"]
                         ["SD-DOC-01.B-01"]["clauses"], ["SD-DOC-01.4"])
        self.assertEqual(self.records["RESULT-SD-DOC-05.preview"]["caseNotes"]
                         ["SD-DOC-05.B-03"]["clauses"], ["SD-DOC-05.2", "SD-DOC-05.3"])

    def test_recovery_retains_the_original_dates_and_each_controlled_path(self):
        episodes = self.episodes("DOC-01.B-03")
        self.assertEqual({"2026-12-13", "2026-12-14"}, {row["date"] for row in episodes.values()})
        first = episodes["RESULT-SD-STATE-02.g01"]
        self.assertEqual(40, len(first["baseline"]))
        self.assertEqual(set(first["caseNotes"]), {"SD-" + case for case in
                         ["DOC-01.B-03", "STATE-01.B-02", "CSV-03.B-02", "STATE-02.B-01", "SMB-02.B-04"]})
        self.assertIn("new ID", episodes["RESULT-SD-DOC-01.residual"]["caseNotes"]["SD-DOC-01.B-03"]["en"])

    def test_partial_deviation_does_not_grade_a_separate_observation(self):
        a, b = (self.episodes("SMB-02.B-" + n) for n in ("03", "04"))
        result = a["RESULT-SD-SMB-02.residual"]
        self.assertEqual({"RESULT-SD-" + key for key in ["CSV-01.local", "SMB-02.residual", "SMB-02.targeted"]},
                         a.keys())
        self.assertEqual({"RESULT-SD-" + key for key in ["SMB-03.residual", "STATE-02.g01", "STATE-02.residual"]},
                         b.keys() - a.keys())
        self.assertTrue(a.keys() <= b.keys())
        self.assertNotIn("outcome", result)
        self.assertEqual(result["caseNotes"]["SD-SMB-02.B-03"]["deviations"], ["FIND-SMB-13"])
        self.assertEqual(result["caseNotes"]["SD-SMB-02.B-03"]["deviationClause"], "SD-SMB-02.2")
        self.assertNotIn("deviations", result["caseNotes"]["SD-SMB-02.B-04"])
        summary, = self.records["SD-SMB-02.B-07"]["caseMaterial"]
        self.assertEqual("summary", summary["mode"])
        self.assertIn("part of B-07", summary["en"])
        self.assertNotIn("SD-SMB-02.B-07", result["caseNotes"])
        self.assertIn("FIND-BUILD-41", self.records["RESULT-SD-BUILD-04.g09"]["caseNotes"]
                      ["SD-BUILD-04.B-02"]["deviations"])

    def test_retry_timing_is_not_an_alarm_and_replay_is_not_its_neighbour(self):
        self.assertFalse(self.episodes("SMB-02.A-03"))
        timing = self.episodes("CSV-04.B-03")["RESULT-SD-SMB-02.current-evidence"]
        replay = self.episodes("SMB-02.B-05")["RESULT-SD-SMB-02.current-evidence"]
        self.assertIs(timing, replay)
        self.assertEqual("440b1d51", timing["baseline"])
        self.assertEqual(["SD-CSV-04.3"], timing["caseNotes"]["SD-CSV-04.B-03"]["clauses"])
        self.assertEqual(["SD-SMB-02.7"], replay["caseNotes"]["SD-SMB-02.B-05"]["clauses"])
        self.assertIn("CLAIMING", replay["caseNotes"]["SD-SMB-02.B-05"]["ru"])
        self.assertIn("check stopped before cleanup", replay["caseNotes"]["SD-SMB-02.B-05"]["en"])
        part = replay["caseNotes"]["SD-SMB-02.B-05"]
        self.assertIn("B-05 fails this condition", part["assessmentEn"])
        self.assertIn("условие B-05 не выполнено", part["assessmentRu"])
        self.assertEqual(["FIND-SMB-04"], part["deviations"])
        self.assertNotIn("SD-SMB-02.3", OBSERVED)
        self.assertNotIn("SD-SMB-02.6", OBSERVED)

    def test_reviewed_tests_host_settings_and_tabletop_have_no_execution_credit(self):
        for case, mode, clauses in [
                ("SMB-01.A-03", "assertions", [1]), ("SMB-01.A-05", "assertions", [1, 4]),
                ("SMB-01.A-06", "assertions", [1]), ("SMB-01.A-07", "assertions", [2]),
                ("SMB-01.A-08", "assertions", [2]), ("SMB-01.A-09", "assertions", [3]),
                ("SMB-01.A-10", "assertions", [4, 6]), ("SMB-01.B-04", "assertions", [6]),
                ("OPS-06.B-02", "host", [2]), ("OPS-06.C-01", "host", [2]),
                ("BUILD-04.B-03", "tabletop", [3])]:
            item = self.records["SD-" + case]
            materials = {m["mode"]: m["clauses"] for m in item["caseMaterial"]}
            expected = {mode: ["SD-" + case.split(".")[0] + "." + str(n) for n in clauses]}
            if case == "OPS-06.C-01":
                expected["fixture"] = []
            self.assertEqual(expected, materials)
            self.assertFalse(self.episodes(case))
        self.assertNotIn("caseMaterial", self.records["SD-SMB-01.A-04"])
        self.assertEqual(["SD-SMB-02.3", "SD-SMB-02.6"],
                         self.records["SD-SMB-02.A-03"]["caseMaterial"][0]["clauses"])

    def test_cross_operation_observations_do_not_extend_the_subject_of_a_verdict(self):
        state = self.episodes("SMB-02.B-05")["RESULT-SD-STATE-05.replay"]
        self.assertEqual("FAIL", state["outcome"])
        self.assertEqual("SD-STATE-05.B-03", state["checkedCase"])
        self.assertEqual("SD-STATE-05.1", state["checkedRequirement"])
        portion = state["caseNotes"]["SD-SMB-02.B-05"]
        self.assertEqual(["SD-SMB-02.7"], portion["clauses"])
        self.assertIn("One millisecond later", portion["en"])
        self.assertNotIn("outcome", self.records["SD-SMB-02.B-05"])
        self.assertIn("CLAIMING", self.note("CSV-04.replay", "SMB-02.B-05")["ru"])
        self.assertIn("98,670 ms", self.note("CSV-04.replay", "SMB-02.B-07")["en"])
        self.assertIn("15-second", self.note("CSV-04.expiry", "SMB-02.B-07")["en"])
        self.assertEqual(["FIND-SMB-04"], self.note("CSV-04.replay", "SMB-02.B-05")["deviations"])
        self.assertEqual(["FIND-CSV-42"], self.note("CSV-04.replay", "SMB-02.B-07")["deviations"])

    def test_partial_experiments_preserve_the_limits_of_their_baselines(self):
        self.assertEqual("e50850e8", self.records["RESULT-SD-SMB-02.finding-12"]["baseline"])
        self.assertIn("8000", self.note("SMB-02.finding-12", "SMB-02.B-05")["en"])
        self.assertEqual("6899d35d123e82f0070a4fb87016cdf3dd77afcb",
                         self.records["RESULT-SD-SMB-02.targeted"]["baseline"])
        self.assertIn("before download", self.note("SMB-02.targeted", "SMB-02.B-03")["en"])
        self.assertIn("after commit", self.note("SMB-02.targeted", "SMB-02.B-04")["en"])
        self.assertNotIn("outcome", self.records["RESULT-SD-SMB-02.targeted"])
        issue = self.records["RESULT-SD-CSV-04.ops-10-design"]
        self.assertNotIn("baseline", issue)
        self.assertIn("exit 1 and HTTP 500", issue["body"])
        self.assertNotIn("**4", issue["body"])
        self.assertFalse(self.episodes("STATE-03.C-01"))

    def test_files_sequences_and_thresholds_have_primary_support(self):
        for proof, case, terms in (
                ("CSV-01.local", "CSV-01.B-01", ("original digest", "CLAIMING")),
                ("CSV-01.local", "CSV-01.B-02", ("63 and 64", "65 bytes", "no published snapshot")),
                ("CSV-02.local", "CSV-02.B-01", ("aliased headers", "two matching plans")),
                ("CSV-02.local", "CSV-02.B-02", ("1,048,576", "malformed UTF-8", "next valid delivery")),
                ("CSV-02.g03", "CSV-02.B-03", ("reject-delivery", "7 / 0", "retained all seven")),
                ("CSV-04.g08", "CSV-04.B-01", ("private candidate marker", "change counts stayed fixed")),
                ("STATE-03.g04", "STATE-03.B-02", ("coherent pair", "Foreign dataframe", "without its snapshot")),
                ("STATE-03.g07", "STATE-03.B-03", ("WAL", "0640", "access denial by role")),
                ("STATE-04.residual", "STATE-04.B-01", ("T − 1 ms", "T + 2 ms", "exact UTC", "floor")),
                ("SMB-PILOT-REVIEW.g06", "SMB-01.B-06", ("ELAPSED", "blocked", "Next operation", "262,144"))):
            with self.subTest(case=case):
                part = self.note(proof, case) if proof.startswith(("CSV-", "STATE-")) else (
                    self.records["RESULT-" + proof]["caseNotes"]["SD-" + case])
                for term in terms:
                    self.assertIn(term, part["en"])

    def test_restarting_with_a_published_copy_is_distinct_from_retrying_a_download(self):
        recovery, = self.episodes("SMB-03.B-04").values()
        self.assertEqual("RESULT-SD-SMB-03.residual", recovery["id"])
        note = recovery["caseNotes"]["SD-SMB-03.B-04"]
        self.assertEqual(["SD-SMB-03.6"], note["clauses"])
        self.assertEqual({"SD-CSV-01.1", "SD-SMB-02.1", "SD-SMB-03.6"},
                         {e["target"] for e in recovery["links"] if e["kind"] == "observed clause"})
        for language, path, start, retry in (
                ("en", "source", "| Complete file published before", "No partial remained at final inspection"),
                ("ru", "translation", "| Полная копия опубликована до", "незавершённых копий не осталось")):
            text = self.docs[recovery[path]]
            published, = [line for line in text.splitlines() if line.startswith(start)]
            self.assertEqual(published, note[language])
            self.assertIn(retry, text)
            for entry in recovery["caseNotes"].values():
                self.assertNotIn(retry, entry[language])
        self.assertNotIn("outcome", recovery)
        pilot, = self.episodes("SMB-03.B-05").values()
        self.assertEqual("RESULT-SMB-PILOT-REVIEW.g06", pilot["id"])
        self.assertIn("SD-SMB-03.7", pilot["caseNotes"]["SD-SMB-03.B-05"]["clauses"])

    def test_changed_recovery_conditions_or_effects_require_review_in_either_edition(self):
        for language, before, after in (
                ("", "On both paths recovery", "On just one path recovery"),
                ("ru/", "На обоих путях при восстановлении", "Только на одном пути при восстановлении"),
                ("", "before either CLAIMED", "after either CLAIMED"),
                ("ru/", "до перехода в CLAIMED", "после перехода в CLAIMED"),
                ("", "recovery retained the ID", "recovery lost the ID"),
                ("ru/", "сохранились ID и номер", "не сохранились ID и номер"),
                ("", "pinned the expected size", "did not verify the expected size"),
                ("ru/", "закреплены ожидаемый размер", "не закреплены ожидаемый размер"),
                ("", "emitted one pin event", "emitted two pin events"),
                ("ru/", "одно событие закрепления", "два события закрепления"),
                ("", "one rename and one download.", "one rename and two downloads."),
                ("ru/", "и одно скачивание.", "и два скачивания."),
                ("", "download. |\n| Transient SMB failure", "download. | Transient SMB failure")):
            path = catalog.SEC + language + "verification/smb-import-copy-review.md"
            with self.subTest(path=path, change=after):
                self.assertEqual(1, self.docs[path].count(before))
                changed = self.docs[path].replace(before, after)
                with self.assertRaises(ValueError):
                    catalog.rows({**self.docs, path: changed})

    def test_limit_partial_results_to_the_exercised_control(self):
        indexed, = self.episodes("OPS-01.B-02").values()
        note = indexed["caseNotes"]["SD-OPS-01.B-02"]
        self.assertIn("indexed bean source rejection", note["en"])
        self.assertIn("отказ для индексированных источников", note["ru"])
        self.assertNotIn("selected JDK", note["en"])
        self.assertNotIn("date", indexed)

    def test_preparation_history_and_skips_cannot_supply_a_run(self):
        self.assertTrue(self.episodes("OPS-03.B-01"))
        self.assertTrue(self.episodes("OUT-02.B-01"))
        for case in ("OPS-03.B-02", "OPS-03.B-03", "OPS-03.C-01", "OUT-02.B-02", "BUILD-04.B-03"):
            self.assertFalse(self.episodes(case))
        observations = self.episodes("BUILD-02.C-01")
        self.assertTrue(observations)
        for proof in observations.values():
            self.assertEqual([], proof["caseNotes"]["SD-BUILD-02.C-01"]["clauses"])
            self.assertNotIn("outcome", proof)
            self.assertRegex(proof["body"], r"no run for this HEAD|no runs for this SHA")

    def test_unsupported_text_and_subject_drift_stop_the_build(self):
        for file, before, after in [
                ("state-04", "paused legacy activation", "did not examine activation"),
                ("state-04", "Partial B-01 and B-02", "Partial B-01 and B-03"),
                ("ops-05", "Rotation and loss.", "Rotation only."),
                ("smb-import-queue", "B-03 partially failed", "B-03 passed"),
                ("smb-import-queue", "B-05 fails this condition", "B-05 passes this condition"),
                ("build-04", "B-02 partially failed", "B-02 passed"),
                ("state-02", "[D1 B-03]", "[D1 B-02]")]:
            path = catalog.REVIEWS + file + "-review.md"
            with self.subTest(file=file, change=after):
                self.assertIn(before, self.docs[path])
                changed = self.docs[path].replace(before, after, 1)
                with self.assertRaises(ValueError):
                    catalog.rows({**self.docs, path: changed})
