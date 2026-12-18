"""Check Fluxio's hot methods directly in the AGP 9 packaged ART 010 profile."""
import hashlib
import io
import struct
import sys
import zipfile
import zlib
from pathlib import Path


def check(apk):
    expected = {
        ("Lcom/example/fluxio/MainActivity;", "onCreate"),
        ("Lcom/example/fluxio/TransferViewModel;", "enterLab"),
        ("Lcom/example/fluxio/ui/screens/ExperimentScreenKt;", "ExperimentControls"),
    }
    with zipfile.ZipFile(apk) as package:
        profile = package.read("assets/dexopt/baseline.prof")
        if profile[:8] != b"pro\x00010\x00" or not package.read("assets/dexopt/baseline.profm"):
            raise ValueError("Expected ART 010 and nonempty metadata")
        count, size, compressed = struct.unpack_from("<BII", profile, 8)
        raw = zlib.decompress(profile[17:])
        if len(raw) != size or len(profile) != 17 + compressed:
            raise ValueError("Invalid compressed profile")
        stream = io.BytesIO(raw)
        headers = []
        for _ in range(count):
            length, classes, hot, crc, methods = struct.unpack("<HHIII", stream.read(16))
            key = stream.read(length).decode().split("!")[-1]
            headers.append((key if key.endswith(".dex") else "classes.dex", classes, hot, crc, methods))
        for name, classes, hot, crc, methods in headers:
            dex = package.read(name)
            def uint(offset):
                return struct.unpack_from("<I", dex, offset)[0]

            def string(index):
                pos = uint(uint(60) + index * 4)
                while dex[pos] & 128:
                    pos += 1
                return dex[pos + 1:dex.index(0, pos + 1)].decode(errors="replace")

            if package.getinfo(name).CRC != crc or uint(88) != methods:
                raise ValueError(f"DEX mismatch in {name}")
            index = 0
            for delta, caches in struct.iter_unpack("<HH", stream.read(hot)):
                if caches:
                    raise ValueError("Inline caches not supported in this check")
                index += delta
                owner, _, method = struct.unpack_from("<HHI", dex, uint(92) + 8 * index)
                expected.discard((string(uint(uint(68) + 4 * owner)), string(method)))
            stream.seek(2 * classes + (2 * methods + 7) // 8, 1)
    if expected:
        raise ValueError(f"Missing hot methods: {expected}")
    print("Verified 3 hot methods", hashlib.sha256(apk.read_bytes()).hexdigest())


if __name__ == "__main__":
    check(Path(sys.argv[1]))
