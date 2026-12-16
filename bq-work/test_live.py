"""Offline checks for the live experiment. No emulator or listening socket needed."""
import csv
import io
import json
import tempfile
import unittest
from pathlib import Path
from uuid import UUID

import bq_device_fixture as fixture
from measure_live import MIB, read_blocks


class Request(fixture.Handler):
    def __init__(self, method, path, data):
        self.command = method
        self.path = path
        body = data if isinstance(data, bytes) else json.dumps(data).encode()
        self.rfile = io.BytesIO(body)
        self.headers = {"Content-Length": str(len(body)), "Authorization": "Bearer fixture"}

    def reply(self, data, status=200, etag=None):
        return status, data, etag


class FixtureTests(unittest.TestCase):
    def setUp(self):
        self.addCleanup(fixture.sessions.clear)
        self.addCleanup(fixture.lab_sessions.clear)
        self.addCleanup(fixture.fault_pending.clear)

    def test_lab_injects_one_failure_and_accepts_verified_retransmission(self):
        create = Request("POST", fixture.ROOT, {"sizeBytes": 36 * MIB})
        create.headers["Authorization"] = "Bearer lab-retry"
        key = create.control()[1]["uploadId"]
        for expected in [503, 200]:
            request = Request("POST", f"{fixture.ROOT}/{key}/part-urls", {"partNumbers": [1]})
            request.headers["Authorization"] = "Bearer lab-retry"
            self.assertEqual(request.control()[0], expected)
        payload = bytes((31 * i) % 256 for i in range(256)) * 4096
        for _ in range(2):
            self.assertEqual(Request("PUT", f"/part/{key}/1", payload).do_PUT()[0], 200)
        self.assertEqual(Request("PUT", f"/part/{key}/1", bytes(MIB)).do_PUT()[0], 400)

    def create(self, count):
        status, data, _ = Request("POST", fixture.ROOT, {"sizeBytes": count * MIB}).control()
        self.assertEqual(status, 200)
        self.assertEqual(data["partCount"], count)
        return data["uploadId"]

    def test_batch_boundary(self):
        key = self.create(36)
        path = f"{fixture.ROOT}/{key}/part-urls"
        for numbers, expected in [(range(1, 33), 200), (range(33, 37), 200),
                                  (range(1, 34), 400), ([0], 400), ([37], 400)]:
            status, _, _ = Request("POST", path, {"partNumbers": list(numbers)}).control()
            self.assertEqual(status, expected)

    def test_corruption_replay_and_completion(self):
        for count in (4, 36):
            key = self.create(count)
            url = f"{fixture.ROOT}/{key}/complete"
            self.assertEqual(Request("POST", url, {"parts": []}).control()[0], 409)
            self.assertEqual(Request("PUT", f"/part/{key}/1", bytes(MIB)).do_PUT()[0], 400)
            parts = []
            for number in range(1, count + 1):
                data = bytes((31 * i + number - 1) % 256 for i in range(256)) * 4096
                path = f"/part/{key}/{number}"
                status, _, tag = Request("PUT", path, data).do_PUT()
                self.assertEqual(status, 200)
                parts.append(dict(partNumber=number, sizeBytes=MIB, etag=tag))
            self.assertEqual(Request("PUT", path, data).do_PUT()[0], 409)
            self.assertEqual(Request("POST", url, {"parts": parts[::-1]}).control()[0], 409)
            self.assertEqual(Request("POST", url, {"parts": parts}).control()[0], 200)
            self.assertNotIn(key, fixture.sessions)


class ReportTests(unittest.TestCase):
    def setUp(self):
        directory = tempfile.TemporaryDirectory(prefix="bq-live-test-")
        self.addCleanup(directory.cleanup)
        self.path = Path(directory.name) / "data.csv"
        self.rows = []
        for block, order in enumerate(("03", "01234", "43210", "34012", "21043")):
            for position, code in enumerate(order):
                self.rows.append(dict(
                    block=block, position=position, runId=str(UUID(int=len(self.rows) + 1)),
                    preset="FULL" if code == "0" else "NO_M" + code,
                    confirmedBytes=36 * MIB, stagedBytes=36 * MIB if code == "1" else 0,
                    peakWorkers=1 if code == "2" else 4, acceptedBeforeSecondSign=30,
                    progressWrites=144 if code == "4" else 0, publications=50, droppedReports=0,
                    durationMs=5000, prepareMs=10, cpuMs=200, frames=12, overDeadline=3,
                    p50Us=12000, p95Us=20000))

    def read(self, rows):
        with self.path.open("w", encoding="utf-8", newline="") as f:
            writer = csv.DictWriter(f, fieldnames=rows[0].keys())
            writer.writeheader()
            writer.writerows(rows)
        return read_blocks(self.path)

    def test_exclude_warmup(self):
        groups = self.read(self.rows)
        self.assertEqual(len(groups), 5)
        for group in groups.values():
            self.assertEqual([r["block"] for r in group], [1, 2, 3, 4])

    def test_invalid_runs(self):
        with self.assertRaises(ValueError):
            self.read(self.rows[:-1])
        for change in [dict(runId=self.rows[0]["runId"]), dict(position=1), dict(block=0),
                       dict(preset="NO_M3"), dict(overDeadline=13), dict(confirmedBytes=4 * MIB),
                       dict(stagedBytes=MIB), dict(progressWrites=144), dict(peakWorkers=5)]:
            with self.subTest(change=change), self.assertRaises(ValueError):
                self.read(self.rows[:2] + [dict(self.rows[2], **change)] + self.rows[3:])


if __name__ == "__main__":
    unittest.main()
