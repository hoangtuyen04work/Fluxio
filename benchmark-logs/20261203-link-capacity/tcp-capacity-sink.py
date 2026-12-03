"""Local TCP diagnostic: time payload delivery separately from client EOF delay."""
import argparse
import json
import socket
import threading
import time

parser = argparse.ArgumentParser()
parser.add_argument("--connections", type=int, required=True)
parser.add_argument("--bytes", type=int, default=524288000)
args = parser.parse_args()
results = []
errors = []


def receive(connection):
    total = 0
    last_payload = None
    buffer = bytearray(1024 * 1024)
    try:
        with connection:
            connection.settimeout(60)
            while True:
                count = connection.recv_into(buffer)
                if not count:
                    break
                last_payload = time.perf_counter()
                total += count
        results.append((total, last_payload))
    except Exception as error:
        errors.append(str(error))


with socket.socket() as server:
    server.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
    server.settimeout(15)
    server.bind(("127.0.0.1", 18081))
    server.listen(args.connections)
    print("READY", flush=True)
    threads = []
    started = None
    for _ in range(args.connections):
        connection, _ = server.accept()
        if started is None:
            started = time.perf_counter()
        thread = threading.Thread(target=receive, args=(connection,))
        thread.start()
        threads.append(thread)
    for thread in threads:
        thread.join()
    finished = time.perf_counter()

if errors or len(results) != args.connections:
    raise RuntimeError(f"Incomplete transfer: {errors}")
received = sum(item[0] for item in results)
if received != args.bytes or any(item[1] is None for item in results):
    raise RuntimeError(f"Expected {args.bytes} bytes, received {received}")
payload_seconds = max(item[1] for item in results) - started
print(json.dumps({
    "connections": args.connections,
    "receivedBytes": received,
    "bytesPerConnection": [item[0] for item in results],
    "payloadSeconds": payload_seconds,
    "socketLifetimeSeconds": finished - started,
    "eofDelaySeconds": finished - started - payload_seconds,
    "payloadMbps": received * 8 / payload_seconds / 1e6,
}), flush=True)
