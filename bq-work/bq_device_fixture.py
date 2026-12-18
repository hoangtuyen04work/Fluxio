"""In-memory HTTP fixture for the disposable AVD only. No paths map to local files."""
import hashlib
from functools import lru_cache
import json
import re
import threading
import uuid
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

PART = 1024 * 1024
ENDPOINT = "http://10.0.2.2:18081"
ROOT = "/api/v1/uploads"
PART_MIB = {4: 1, 10: 1, 36: 1, 100: 4, 500: 10, 1024: 16}


@lru_cache(maxsize=256)
def expected_digest(number, length):
    block = bytes((i * 31 + number - 1) % 256 for i in range(256)) * 256
    digest = hashlib.sha256()
    for _ in range(length // len(block)):
        digest.update(block)
    return digest.hexdigest()


lock = threading.Lock()
sessions = {}
lab_sessions = set()
fault_pending = set()


class Handler(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def log_message(self, *_):
        pass

    def reply(self, data, status=200, etag=None):
        body = json.dumps(data).encode()
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Connection", "close")
        self.close_connection = True
        if etag:
            self.send_header("ETag", etag)
        self.end_headers()
        self.wfile.write(body)

    def do_PUT(self):
        length = int(self.headers.get("Content-Length", "-1"))
        if self.path == "/probe":
            return self.reply({}, 200 if length == 65536 and self.rfile.read(length) == bytes(65536) else 400)
        match = re.fullmatch(r"/part/([0-9a-f-]{36})/([1-9][0-9]{0,3})", self.path)
        if not match:
            return self.reply({}, 404)
        session, number = match[1], int(match[2])
        with lock:
            if session not in sessions:
                return self.reply({}, 404)
            count, unit, _, total, device = sessions[session]
        if number > count or length != min(unit, total - (number - 1) * unit):
            return self.reply({}, 400)
        sha = hashlib.sha256()
        remaining = length
        while remaining:
            block = self.rfile.read(min(remaining, 65536))
            if not block:
                return
            sha.update(block)
            remaining -= len(block)
        digest = sha.hexdigest()
        if not device and digest != expected_digest(number, unit):
            return self.reply({}, 400)
        with lock:
            if session not in sessions:
                return self.reply({}, 404)
            count, unit, received, total, device = sessions[session]
            # A duplicate PUT after process restart is a test failure.
            if number in received and session not in lab_sessions:
                return self.reply({}, 409)
            received[number] = digest
        return self.reply({}, etag=digest)

    def control(self):
        length = int(self.headers.get("Content-Length", "0"))
        auth = self.headers.get("Authorization")
        if not 0 <= length <= 2 * PART or auth not in ("Bearer fixture", "Bearer lab", "Bearer lab-retry"):
            return self.reply({}, 400)
        body = json.loads(self.rfile.read(length)) if length else {}
        if self.path == ROOT and self.command == "POST":
            total = body.get("sizeBytes")
            if type(total) is not int or not 0 < total <= 5120 * PART:
                return self.reply({}, 400)
            device = "labPartSizeBytes" in body
            if device:
                unit = body["labPartSizeBytes"]
                auto = min(32 * PART, max(5 * PART, (total + 3) // 4))
                if (auth == "Bearer fixture" or type(unit) is not int or
                        unit not in {auto, *(n * PART for n in (1, 4, 5, 8, 10, 16, 32))}):
                    return self.reply({}, 400)
            elif total in {s * PART for s in PART_MIB}:
                unit = PART_MIB[total // PART] * PART
            else:
                return self.reply({}, 400)
            key = str(uuid.uuid4())
            count = (total + unit - 1) // unit
            if not device:
                for number in range(1, count + 1):
                    expected_digest(number, unit)
            with lock:
                sessions[key] = (count, unit, {}, total, device)
                if auth != "Bearer fixture":
                    lab_sessions.add(key)
                if auth == "Bearer lab-retry":
                    fault_pending.add(key)
            return self.reply(dict(uploadId=key, partSizeBytes=unit, partCount=count, labDevice=device))
        match = re.fullmatch(ROOT + r"/([0-9a-f-]{36})(/parts|/part-urls|/complete)?", self.path)
        if not match:
            return self.reply({}, 404)
        key, action = match.groups()
        with lock:
            if key not in sessions:
                return self.reply({}, 404)
            count, unit, received, total, device = sessions[key]
            signed = [dict(partNumber=n, sizeBytes=min(unit, total - (n - 1) * unit), etag=tag)
                      for n, tag in sorted(received.items())]
            if action == "/parts" and self.command == "GET":
                return self.reply(dict(parts=signed))
            if action == "/part-urls" and self.command == "POST":
                if key in fault_pending:
                    fault_pending.remove(key)
                    return self.reply({}, 503)
                numbers = body.get("partNumbers", [])
                if not 1 <= len(numbers) <= 32 or any(not 1 <= n <= count for n in numbers):
                    return self.reply({}, 400)
                return self.reply(dict(parts=[dict(partNumber=n, url=f"{ENDPOINT}/part/{key}/{n}")
                                              for n in numbers]))
            if action == "/complete" and self.command == "POST":
                if len(signed) != count or body.get("parts") != signed:
                    return self.reply({}, 409)
                del sessions[key]
                lab_sessions.discard(key)
                return self.reply(dict(fileId=str(uuid.uuid4())))
            if action is None and self.command == "DELETE":
                del sessions[key]
                fault_pending.discard(key)
                lab_sessions.discard(key)
                return self.reply({})
        self.reply({}, 400)

    do_POST = do_GET = do_DELETE = control


if __name__ == "__main__":
    for size, unit in PART_MIB.items():
        for number in range(1, size // unit + 1):
            expected_digest(number, unit * PART)
    with ThreadingHTTPServer(("127.0.0.1", 18081), Handler) as server:
        print("Fluxio HTTP lab ready on 127.0.0.1:18081 (Ctrl+C to stop)", flush=True)
        server.serve_forever()
