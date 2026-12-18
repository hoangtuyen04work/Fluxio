"""Compare complete ART blocks from Run-AndroidArt.ps1 without pooling builds."""
import json
import statistics
import sys
from pathlib import Path


def read(path):
    return json.loads(path.read_text(encoding="utf-8-sig"))


def compare(paths):
    identity = None
    for path in paths:
        info = read(path / "device.json")
        print(path.name, info["model"], "emulator" if info["emulator"] else "physical")
        for prefix, metric in (("cold", "timeToInitialDisplayMs"), ("lab", "FluxioLabReadyFirstMs")):
            times = []
            for mode in ("None", "Profile"):
                name = prefix + mode
                data = read(path / f"FluxioBenchmark#{name}.json")
                context = data["context"]
                key = (info["apkSha256"], info["testSha256"], context["build"]["fingerprint"],
                       context.get("artMainlineVersion"), info["iterations"])
                if identity is not None and identity != key:
                    raise ValueError("Different APK, device build, ART or iteration count")
                identity = key
                item, = data["benchmarks"]
                runs = item["metrics"][metric]["runs"]
                if item["name"] != name or len(runs) != info["iterations"] or min(runs) <= 0:
                    raise ValueError(f"Invalid samples in {path} {name}")
                times.append(statistics.median(runs))
            print(f"{metric}: None {times[0]:.2f} ms, Profile {times[1]:.2f} ms, "
                  f"time change {(times[1]/times[0]-1)*100:+.1f}%")


if __name__ == "__main__":
    if len(sys.argv) < 2:
        sys.exit("Pass one or more complete bq-art-* directories")
    compare([Path(arg) for arg in sys.argv[1:]])
