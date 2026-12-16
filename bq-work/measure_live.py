"""Validate the opt-in Android live upload experiment and generate an offline report."""
import argparse
import csv
import html
import statistics
from pathlib import Path
from uuid import UUID


MIB = 1024 * 1024
PRESETS = ("FULL", "NO_M1", "NO_M2", "NO_M3", "NO_M4")
METRICS = (
    ("durationMs", "Tải lên (s)", 1000),
    ("cpuMs", "CPU tiến trình (ms)", 1),
    ("prepareMs", "Chuẩn bị nguồn (ms)", 1),
    ("stagedBytes", "Ghi cache (MiB)", MIB),
    ("peakWorkers", "Tác vụ đồng thời tối đa", 1),
    ("acceptedBeforeSecondSign", "PUT xong khi nhận lô URL thứ hai", 1),
    ("publications", "Lần phát tiến độ", 1),
    ("progressWrites", "Lần ghi tạm vào Room", 1),
    ("frames", "Khung được đo", 1),
    ("p50Us", "P50 khung hình (ms)", 1000),
    ("p95Us", "P95 khung hình (ms)", 1000),
)


def read_blocks(path):
    with path.open(encoding="utf-8-sig", newline="") as f:
        reader = csv.DictReader(f)
        required = {"block", "position", "preset", "runId", "confirmedBytes", "overDeadline", "droppedReports"}
        required.update(key for key, _, _ in METRICS)
        if set(reader.fieldnames or []) != required or len(reader.fieldnames) != len(required):
            raise ValueError("Unexpected LIVE CSV header")
        rows = list(reader)
    if len(rows) != 22 or len({UUID(r["runId"]) for r in rows}) != 22:
        raise ValueError("Expected 22 unique runs")
    second = PRESETS[3:] + PRESETS[:3]
    order = (("FULL", "NO_M3"), PRESETS, PRESETS[::-1], second, second[::-1])
    groups = {name: [] for name in PRESETS}
    for row in rows:
        name = row["preset"]
        data = {k: int(v) for k, v in row.items() if k not in ("preset", "runId")}
        block = data["block"]
        if not 0 <= block < len(order) or not 0 <= data["position"] < len(order[block]):
            raise ValueError("Invalid block or position")
        if order[block][data["position"]] != name:
            raise ValueError("Unexpected preset order")
        if not (data["confirmedBytes"] == 36 * MIB
                and data["stagedBytes"] == (36 * MIB if name == "NO_M1" else 0)
                and data["progressWrites"] == (144 if name == "NO_M4" else 0)
                and 1 <= data["peakWorkers"] <= (1 if name == "NO_M2" else 4)
                and 0 <= data["acceptedBeforeSecondSign"] <= 32
                and 0 <= data["overDeadline"] <= data["frames"] > 0
                and 0 < data["p50Us"] <= data["p95Us"]
                and data["durationMs"] > 0 and min(data.values()) >= 0):
            raise ValueError(f"Invalid measurements for {name} in block {block}")
        if block:
            groups[name].append(data)
    if [(int(r["block"]), int(r["position"])) for r in rows] != [
            (b, i) for b, presets in enumerate(order) for i in range(len(presets))]:
        raise ValueError("Missing, reordered or duplicate observations")
    return groups


def fmt(value):
    return f"{value:.3f}".rstrip("0").rstrip(".").replace(".", ",")


def render(groups, source):
    def table_row(label, values):
        return "<tr><th>" + label + "</th>" + "".join(f"<td>{v}</td>" for v in values) + "</tr>"

    summary = ""
    for key, label, scale in METRICS:
        values = [fmt(statistics.median(r[key] for r in group) / scale) for group in groups.values()]
        summary += table_row(label, values)
        print(label, *values, sep=" | ")
    for key, label in [("overDeadline", "Vượt hạn / tổng khung"), ("droppedReports", "Báo cáo bị mất")]:
        totals = [sum(r[key] for r in group) for group in groups.values()]
        if key == "overDeadline":
            counts = [sum(r["frames"] for r in group) for group in groups.values()]
            totals = [f"{n}/{count} ({fmt(round(100 * n / count, 1))}%)" for n, count in zip(totals, counts)]
        summary += table_row(label, totals)
        print(label, *totals, sep=" | ")
    tests = [
        ("M1", "Đọc trực tiếp", "prepareMs", 1, "ms chuẩn bị nguồn",
         "Tắt M1 buộc sao chép cả tệp vào cache. Đọc trực tiếp cần nguồn cho phép truy cập theo vị trí. Chỉ số này không đo RAM."),
        ("M2", "Hàng đợi truyền tệp", "durationMs", 1000, "giây tải lên",
         "Tắt M2 giới hạn còn một tác vụ. Cả hai dùng cùng hàng đợi và hai lô URL. Dưới 32 PUT hoàn tất lúc nhận lô thứ hai cho thấy hai giai đoạn có thể chồng lấp."),
        ("M3", "Cập nhật Compose", "p95Us", 1000, "ms tại P95 mỗi lượt",
         "Tắt M3 phát tiến độ theo từng buffer. FULL gộp trong 100 ms nhưng vẫn phát mỗi ACK. Số khung có thể khác nhau. Đọc cả tỷ lệ vượt hạn ở bảng dưới."),
        ("M4", "Ghi tiến độ vào Room", "cpuMs", 1, "ms CPU tiến trình",
         "Tắt M4 ghi tạm mỗi 256 KiB. Cả hai lưu đủ ACK. CPU gồm cả giao diện và truyền tệp. Số lệnh ghi tạm không phải số lần ghi vật lý."),
    ]
    panels = ""
    for code, title, key, scale, unit, description in tests:
        disabled = "NO_" + code
        pairs = list(zip(groups[disabled], groups["FULL"]))
        maximum = max(row[key] for pair in pairs for row in pair)
        lower = sum(a[key] > b[key] for a, b in pairs)
        print(code, "FULL lower:", lower, "/ 4", [tuple(r[key] for r in pair) for pair in pairs])
        graph = ""
        for i, pair in enumerate(pairs, 1):
            graph += f'<div class="pair"><b>Khối {i}</b><div>'
            for name, r in zip((disabled, "FULL"), pair):
                width = 100 * r[key] / max(1, maximum)
                graph += (f'<div class="bar"><span>{name}</span><div class="track">'
                          f'<i style="width:{width:.2f}%"></i></div><strong>{fmt(r[key] / scale)}</strong></div>')
            graph += "</div></div>"
        panels += f"""
        <details {'open' if code == 'M3' else ''}>
          <summary>{code} · {title}</summary>
          <p>{description}</p><h3>{unit} · FULL thấp hơn ở {lower}/4 khối</h3>{graph}
        </details>"""
    return f"""<!doctype html><html lang="vi"><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>Fluxio · Android khi đang tải tệp</title>
<style>
*{{box-sizing:border-box}}body{{margin:0;background:#f5f7fa;color:#15283f;font:16px/1.5 'Segoe UI',sans-serif}}
main{{max-width:940px;margin:auto;padding:30px 16px}}nav{{display:flex;flex-wrap:wrap;gap:8px 20px}}
a{{color:#15587c}}h1{{font-size:clamp(28px,5vw,44px);line-height:1.13;margin:.7em 0 .4em}}
p{{max-width:78ch}}details,.scroll{{border:1px solid #cdd8e4;background:white;border-radius:14px;margin-top:12px;padding:16px}}
summary{{font-weight:700;cursor:pointer;font-size:19px}}h3{{font-size:16px;color:#15587c}}
.pair{{display:grid;grid-template-columns:65px 1fr;align-items:center;border-top:1px solid #e2e8f0;padding:8px 0}}
.bar{{display:grid;grid-template-columns:64px 1fr 64px;align-items:center;font-size:14px}}
.track{{background:#f2f4f8}}i{{display:block;height:12px;background:#bb5a20}}.bar:last-child i{{background:#007569}}
strong,td{{text-align:right;font-variant-numeric:tabular-nums}}.scroll{{overflow:auto;padding:0}}
table{{width:100%;border-collapse:collapse;font-size:14px;white-space:nowrap}}th,td{{padding:10px;border-bottom:1px solid #e2e8f0}}
th{{text-align:left}}thead{{background:#163858;color:white}}td:nth-child(2){{font-weight:bold;color:#006156;background:#eff9f6}}
@media(max-width:480px){{.pair{{display:block}}main{{padding:14px 10px}}details{{padding:12px}}}}
@media print{{details{{break-inside:avoid}}.scroll{{overflow:visible}}table{{font-size:11px}}}}
</style><main>
<nav><b>FLUXIO / NHÓM 9</b><a href="bq-Android-24MiB.html">Hai APK · MinIO</a><a href="bq-Android-device.html">Phát lại, mạng và hủy</a>
<a href="{html.escape(source, quote=True)}">CSV · 22 lượt</a></nav>
<h1>Fluxio khi Android đang tải tệp</h1>
<p>Máy ảo API 34 · 36 MiB · 36 phần · HTTP thử qua 10.0.2.2 · Thẻ tiến độ Compose</p>
<p>Trong cùng APK Optimized, mỗi khối có một lượt FULL và bốn lượt tắt riêng một cơ chế.
Hai lượt làm nóng được loại khỏi thống kê. Cùng một lượt FULL được dùng cho bốn đối chiếu trong khối.</p>
{panels}
<h2>Trung vị của bốn khối</h2>
<div class="scroll"><table><thead><tr><th>Chỉ số</th>{''.join(f'<th>{p}</th>' for p in PRESETS)}</tr></thead>
<tbody>{summary}</tbody></table></div>
<p>Hai hàng cuối là tổng. P95 được tính theo từng lượt, sau đó mới lấy trung vị.
Máy chủ thử kiểm tra SHA-256 từng phần và đủ danh sách khi hoàn tất. Chưa đo toàn màn hình hoặc điện thoại thật.
Không cộng chênh lệch của bốn phép thử hay gộp với kết quả MinIO.</p></main></html>"""


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("csv", type=Path)
    args = parser.parse_args()
    report = render(read_blocks(args.csv), args.csv.name)
    args.csv.with_suffix(".html").write_text(report, encoding="utf-8")
