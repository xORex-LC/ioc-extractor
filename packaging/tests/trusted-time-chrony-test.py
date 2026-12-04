#!/usr/bin/env python3
"""Verify the host publisher's UTC interval and reference age using fixed samples."""

import importlib.util
import subprocess
import tempfile
import unittest
from pathlib import Path
from types import SimpleNamespace
from unittest.mock import patch


SPEC = importlib.util.spec_from_file_location(
    "trusted_time_chrony", Path(__file__).resolve().parents[1] / "trusted-time-chrony.py"
)
PUBLISHER = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(PUBLISHER)
SECOND = 1_000_000_000
TICK = 100 * SECOND
UTC = 1_796_361_620 * SECOND
EXCHANGE = 2_000_000
REPORT = "C0000201,192.0.2.1,3,1796361619.0,0.0,0,0,0,0,0,0.002,0.001,16,Normal\n"


class ObservationTest(unittest.TestCase):
    def test_constant_wrong_wall_time_can_be_corrected_in_both_directions(self):
        baseline = PUBLISHER.observation(REPORT, TICK, UTC, TICK + EXCHANGE, UTC + EXCHANGE)
        for days in [-30, 30]:
            offset = days * 86_400
            with self.subTest(days=days):
                corrected_report = REPORT.replace(",0.0,", f",{-offset},", 1)
                wrong = UTC + offset * SECOND
                observation = PUBLISHER.observation(
                    corrected_report, TICK, wrong, TICK + EXCHANGE, wrong + EXCHANGE
                )
                self.assertEqual(observation, baseline)
        tick, lower, upper = baseline
        self.assertLess(tick, TICK)
        self.assertLessEqual(lower + TICK - tick, UTC)
        self.assertGreaterEqual(upper + TICK - tick, UTC)

    def test_rejects_wall_steps_in_capture_and_stale_or_local_references(self):
        for wall_step in [-8 * 3_600 * SECOND, 30 * 86_400 * SECOND]:
            with self.subTest(wall_step=wall_step), self.assertRaisesRegex(ValueError, "Wall clock changed"):
                PUBLISHER.observation(REPORT, TICK, UTC, TICK + EXCHANGE, UTC + EXCHANGE + wall_step)
        for report in [
            REPORT.replace("1796361619", "1796361019"),
            REPORT.replace("1796361619", "1796361719"),
            REPORT.replace("C0000201", "7F7F0101"),
            REPORT.replace("Normal", "Not synchronised"),
        ]:
            with self.subTest(report=report), self.assertRaises(ValueError):
                PUBLISHER.observation(report, TICK, UTC, TICK + EXCHANGE, UTC + EXCHANGE)

    def test_duplicate_reference_keeps_record_and_new_reference_replaces_it(self):
        with tempfile.TemporaryDirectory() as directory:
            output = Path(directory) / "observation"
            args = SimpleNamespace(output=output, socket="/run/chrony/chronyd.sock")
            fresh_report = REPORT.replace("1796361619", "1796361621")
            responses = [subprocess.CompletedProcess([], 0, stdout=report)
                         for report in [REPORT, REPORT, fresh_report]]
            ticks = [tick for i in range(3) for tick in (TICK + i * SECOND, TICK + i * SECOND + EXCHANGE)]
            walls = [wall for i in range(3) for wall in (UTC + i * SECOND, UTC + i * SECOND + EXCHANGE)]
            with patch.object(PUBLISHER, "elapsed_basis", return_value="basis"), \
                    patch.object(PUBLISHER.time, "clock_gettime_ns", side_effect=ticks), \
                    patch.object(PUBLISHER.time, "time_ns", side_effect=walls), \
                    patch.object(PUBLISHER.subprocess, "run", side_effect=responses):
                PUBLISHER.publish(args)
                original = output.read_bytes()
                PUBLISHER.publish(args)
                self.assertEqual(output.read_bytes(), original)
                PUBLISHER.publish(args)
                self.assertNotEqual(output.read_bytes(), original)
            self.assertEqual(output.stat().st_mode & 0o777, 0o644)
            self.assertEqual(output.read_text().splitlines()[-1], str(1_796_361_621 * SECOND))


if __name__ == "__main__":
    unittest.main()
