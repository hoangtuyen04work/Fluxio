"""Receive TCP streams on the Android emulator host alias and report throughput."""

import argparse
import socket
import threading
import time

parser = argparse.ArgumentParser()
parser.add_argument("--connections", type=int, default=1)
args = parser.parse_args()
totals = []
threads = []


def receive(connection):
    with connection:
        received = 0
        while True:
            chunk = connection.recv(1024 * 1024)
            if not chunk:
                break
            received += len(chunk)
        totals.append(received)


with socket.socket() as server:
    server.bind(("127.0.0.1", 18081))
    server.listen(args.connections)
    print("ready 127.0.0.1:18081", flush=True)
    started = None
    for _ in range(args.connections):
        connection, address = server.accept()
        if started is None:
            started = time.monotonic()
        thread = threading.Thread(target=receive, args=(connection,))
        thread.start()
        threads.append(thread)
    for thread in threads:
        thread.join()
    elapsed = time.monotonic() - started
    received = sum(totals)
    print(f"connections={args.connections} bytes={received} seconds={elapsed:.3f} "
          f"mbps={received * 8 / elapsed / 1e6:.3f}", flush=True)
