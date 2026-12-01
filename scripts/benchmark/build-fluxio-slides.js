// Build an editable PowerPoint deck from measured Fluxio results.
// Uses Office Open XML directly so no external presentation package is needed.
const fs = require('fs');
const path = require('path');
const os = require('os');
const { execFileSync } = require('child_process');

const root = path.resolve(__dirname, '../..');
const outDir = path.join(root, 'docs', 'presentation');
const out = path.join(outDir, 'Fluxio-toi-uu-upload-Android.pptx');
const work = fs.mkdtempSync(path.join(os.tmpdir(), 'fluxio-slides-'));
const W = 12192000, H = 6858000, E = 914400;
const C = { navy: '10253F', blue: '2463C5', cyan: '27B6C8', ink: '17263B', muted: '5A6B7C', pale: 'EDF4FB', white: 'FFFFFF', green: '157A65', red: 'B43C4B', line: 'CFDBE8', amber: 'C68020' };
const esc = s => String(s).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
const I = n => Math.round(n * E);
const put = (p, s) => { const f = path.join(work, p); fs.mkdirSync(path.dirname(f), { recursive: true }); fs.writeFileSync(f, s, 'utf8'); };
const performance = fs.readFileSync(path.join(root, 'benchmark-logs', 'upload-performance.csv'), 'utf8').trim().split(/\r?\n/).slice(1).map(line => {
  const v = line.split(','); return { startedAt: v[0], runId: v[1], mode: v[2], name: v[3], bytes: +v[4], ms: +v[5], cpu: +v[7], heap: +v[11], status: v[13] };
}).filter(r => r.startedAt >= '2026-11-30T02:27:00Z' && r.startedAt < '2026-11-30T03:03:00Z'
  // This run selected the 1.36 GB file during the scheduled 500 MiB test.
  && r.runId !== '4edcfd30-ec74-4b16-b8b7-f61107d05352');
if (performance.length !== 50 || performance.some(r => r.status !== 'SUCCESS')) {
  throw new Error('The presentation requires the 50 successful paired benchmark runs from 30 November.');
}
const fileGroups = [
  { label: '10 MiB', bytes: 10485760 },
  { label: '50 MiB', bytes: 52428800 },
  { label: '100 MiB', bytes: 104857600 },
  { label: '500 MiB', bytes: 524288000 },
  { label: '1,36 GB', bytes: 1358121652 }
];
const median = values => {
  const sorted = [...values].sort((a, b) => a - b);
  const mid = (sorted.length - 1) / 2;
  return (sorted[Math.floor(mid)] + sorted[Math.ceil(mid)]) / 2;
};
const fixed = (value, digits = 2) => (Math.round(value * 10 ** digits) / 10 ** digits).toFixed(digits);
const summary = (bytes, mode) => {
  const rows = performance.filter(r => r.bytes === bytes && r.mode === mode && r.status === 'SUCCESS');
  if (rows.length !== 5) throw new Error(`Expected five ${bytes} ${mode} results`);
  return { n: rows.length, duration: median(rows.map(r => r.ms / 1000)), cpu: median(rows.map(r => r.cpu / 1000)), heap: median(rows.map(r => r.heap / 1048576)) };
};

let slides = [];
function slide(title, kicker = '') {
  const s = { xml: [], id: 2, title };
  slides.push(s);
  rect(s, 0, 0, 13.333, 7.5, C.white);
  rect(s, 0, 0, 0.15, 7.5, C.blue);
  if (kicker) text(s, kicker.toUpperCase(), 0.62, 0.34, 11.7, 0.3, 10, C.blue, true);
  if (title) text(s, title, 0.62, 0.79, 11.9, 0.68, 28, C.navy, true);
  text(s, String(slides.length).padStart(2, '0'), 12.1, 7.07, 0.55, 0.2, 9, C.muted);
  return s;
}
function shape(s, x, y, w, h, fill, line = null, radius = false) {
  const id = s.id++;
  s.xml.push(`<p:sp><p:nvSpPr><p:cNvPr id="${id}" name="Shape ${id}"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr><p:spPr><a:xfrm><a:off x="${I(x)}" y="${I(y)}"/><a:ext cx="${I(w)}" cy="${I(h)}"/></a:xfrm><a:prstGeom prst="${radius ? 'roundRect' : 'rect'}"><a:avLst/></a:prstGeom><a:solidFill><a:srgbClr val="${fill}"/></a:solidFill>${line ? `<a:ln w="12700"><a:solidFill><a:srgbClr val="${line}"/></a:solidFill></a:ln>` : '<a:ln><a:noFill/></a:ln>'}</p:spPr></p:sp>`);
}
function rect(...args) { shape(...args); }
function text(s, value, x, y, w, h, size = 18, color = C.ink, bold = false, align = 'l') {
  const id = s.id++;
  const paras = String(value).split('\n').map(t => `<a:p><a:pPr algn="${align}"/><a:r><a:rPr lang="vi-VN" sz="${Math.round(size * 100)}" b="${bold ? 1 : 0}"><a:solidFill><a:srgbClr val="${color}"/></a:solidFill><a:latin typeface="Arial"/><a:ea typeface="Arial"/><a:cs typeface="Arial"/></a:rPr><a:t>${esc(t)}</a:t></a:r><a:endParaRPr lang="vi-VN"/></a:p>`).join('');
  s.xml.push(`<p:sp><p:nvSpPr><p:cNvPr id="${id}" name="Text ${id}"/><p:cNvSpPr txBox="1"/><p:nvPr/></p:nvSpPr><p:spPr><a:xfrm><a:off x="${I(x)}" y="${I(y)}"/><a:ext cx="${I(w)}" cy="${I(h)}"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom><a:noFill/><a:ln><a:noFill/></a:ln></p:spPr><p:txBody><a:bodyPr wrap="square" lIns="0" tIns="0" rIns="0" bIns="0" anchor="ctr"/><a:lstStyle/>${paras}</p:txBody></p:sp>`);
}
function footer(s, value) { text(s, value, 0.62, 6.96, 11.0, 0.22, 9, C.muted); }
function line(s, x, y, w, color = C.line) { rect(s, x, y, w, 0.012, color); }
function bullet(s, n, head, body, y) {
  text(s, String(n).padStart(2, '0'), 0.7, y, 0.55, 0.45, 17, C.blue, true);
  text(s, head, 1.35, y - 0.03, 10.6, 0.43, 20, C.ink, true);
  text(s, body, 1.35, y + 0.46, 10.4, 0.56, 14, C.muted);
}
function resultPair(s, group, metric, max, y, suffix, digits = 2) {
  const normal = summary(group.bytes, 'NORMAL');
  const optimized = summary(group.bytes, 'OPTIMIZED');
  text(s, group.label, 0.78, y + 0.24, 1.35, 0.4, 17, C.navy, true);
  const draw = (label, data, color, yy) => {
    text(s, `${label} (n=${data.n})`, 2.18, yy - 0.02, 2.0, 0.35, 13, color, true);
    rect(s, 4.15, yy + 0.05, 5.85, 0.23, C.pale);
    rect(s, 4.15, yy + 0.05, Math.max(0.035, 5.85 * data[metric] / max), 0.23, color);
    text(s, `${fixed(data[metric], digits)} ${suffix}`, 10.2, yy - 0.04, 2.1, 0.41, 16, color, true);
  };
  draw('NORMAL', normal, C.blue, y);
  draw('OPTIMIZED', optimized, C.green, y + 0.45);
}

// 1. Cover
{
  const s = slide('', 'Môn học: Tối ưu phần mềm di động');
  rect(s, 0.15, 0, 13.183, 7.5, C.navy);
  rect(s, 0.15, 0, 0.17, 7.5, C.cyan);
  text(s, 'FLUXIO', 0.83, 1.03, 9.8, 0.72, 39, C.white, true);
  text(s, 'Tối ưu truyền tệp lớn\ntrên Android', 0.83, 2.13, 11.5, 1.78, 35, C.white, true);
  text(s, 'Streaming  •  Multipart upload  •  Download Range', 0.86, 4.57, 11, 0.52, 20, '8CE1E4');
  text(s, 'Đồ án môn Tối ưu phần mềm di động  |  Số liệu 30.11.2026', 0.86, 6.35, 11, 0.32, 13, 'B9CBDD');
}
// 2. Problem
{
  const s = slide('Bài toán và mục tiêu', 'Đề tài');
  bullet(s, 1, 'Tệp lớn gây áp lực lên bộ nhớ và CPU', 'Cần truyền dữ liệu theo luồng, không nạp toàn bộ tệp vào heap.', 1.82);
  bullet(s, 2, 'Kết nối có thể gián đoạn giữa chừng', 'Cần lưu trạng thái để tiếp tục phần còn thiếu sau khi dịch vụ phục hồi.', 3.16);
  bullet(s, 3, 'Đánh giá bằng số liệu trên cùng ứng dụng', 'So sánh NORMAL và OPTIMIZED; đo thời gian, CPU process và Java heap.', 4.50);
}
// 3. Comparison
{
  const s = slide('Hai chế độ upload', 'Thiết kế so sánh');
  const xs = [0.77, 4.11, 8.3];
  text(s, 'Tiêu chí', xs[0], 1.74, 3, 0.42, 17, C.muted, true);
  text(s, 'NORMAL', xs[1], 1.74, 3.6, 0.42, 19, C.blue, true);
  text(s, 'OPTIMIZED', xs[2], 1.74, 3.8, 0.42, 19, C.green, true);
  line(s, 0.75, 2.26, 11.8);
  const rows = [
    ['Cách gửi', 'Một PUT cho cả tệp', 'Multipart, part tối đa 32 MiB'],
    ['Đọc tệp', 'Streaming 64 KiB', 'Streaming 64 KiB mỗi part'],
    ['Đồng thời', 'Một request', 'Tối đa 4 part'],
    ['Sau gián đoạn', 'Gửi lại từ đầu', 'Kiểm tra và gửi part còn thiếu']
  ];
  rows.forEach((r, i) => { const y = 2.55 + i * 0.93; text(s, r[0], xs[0], y, 3, 0.5, 16, C.ink, true); text(s, r[1], xs[1], y, 3.7, 0.64, 16); text(s, r[2], xs[2], y, 4.1, 0.64, 16); if (i < 3) line(s, 0.75, y + 0.75, 11.8); });
  footer(s, 'Nguồn: FluxioClient.kt và UploadApplicationService.java; kích thước part theo tệp.');
}
// 4. Architecture
{
  const s = slide('Kiến trúc truyền dữ liệu', 'Android, backend và hạ tầng');
  const box = (x, y, w, h, name, desc, color) => { rect(s, x, y, w, h, C.pale, C.line, true); rect(s, x, y, 0.11, h, color); text(s, name, x + 0.28, y + 0.23, w - 0.4, 0.41, 18, C.navy, true); text(s, desc, x + 0.28, y + 0.84, w - 0.45, h - 1.0, 13, C.muted); };
  box(0.74, 2.0, 3.28, 2.3, 'Android', 'Đọc URI, chia part, gửi dữ liệu, lưu phiên upload', C.blue);
  box(5.04, 2.0, 3.28, 2.3, 'Spring Boot', 'Xác thực, tạo phiên, cấp URL, đối soát part', C.cyan);
  box(9.34, 2.0, 3.28, 2.3, 'MinIO', 'Nhận dữ liệu trực tiếp, lưu multipart object', C.green);
  text(s, 'API điều khiển', 4.04, 2.55, 0.95, 0.7, 11, C.blue, true, 'ctr');
  text(s, 'URL ký sẵn', 8.34, 2.55, 0.95, 0.7, 11, C.green, true, 'ctr');
  rect(s, 4.11, 3.2, 0.78, 0.05, C.blue); rect(s, 8.41, 3.2, 0.78, 0.05, C.green);
  text(s, 'PostgreSQL: trạng thái phiên và metadata', 5.06, 4.78, 6.8, 0.55, 17, C.ink);
  text(s, 'Dữ liệu file đi từ Android tới MinIO; backend không proxy nội dung file.', 0.77, 5.73, 11.5, 0.75, 19, C.navy, true);
  footer(s, 'Nguồn: docker-compose.e2e.yml và luồng upload trong FluxioClient.kt.');
}
// 5. Implementation
{
  const s = slide('Công nghệ sử dụng', 'Stack triển khai');
  text(s, 'Ứng dụng Android', 0.8, 1.8, 5.5, 0.44, 20, C.blue, true);
  text(s, 'Kotlin, Coroutine, OkHttp', 0.8, 2.43, 5.5, 0.44, 18, C.ink);
  text(s, 'Backend', 6.74, 1.8, 5.5, 0.44, 20, C.cyan, true);
  text(s, 'Java 21, Spring Boot 4', 6.74, 2.43, 5.5, 0.44, 18, C.ink);
  line(s, 0.8, 3.34, 11.5);
  text(s, 'Lưu trữ và thử nghiệm', 0.8, 3.71, 11.5, 0.44, 20, C.green, true);
  text(s, 'PostgreSQL, MinIO, Docker Compose, Android Emulator', 0.8, 4.34, 11.6, 0.55, 18, C.ink);
  text(s, 'Presigned URL cho phép Android gửi dữ liệu trực tiếp tới MinIO.', 0.8, 5.44, 11.4, 0.58, 18, C.navy, true);
  footer(s, 'Nguồn: build.gradle.kts, pom.xml, docker-compose.e2e.yml, FluxioClient.kt.');
}
// 6. Implementation
{
  const s = slide('Kỹ thuật đã triển khai', 'Tối ưu phía Android');
  bullet(s, 1, 'Streaming', 'Mỗi luồng dùng bộ đệm 64 KiB để đọc và ghi tệp.', 1.8);
  bullet(s, 2, 'Chunking', 'Part được tính theo kích thước tệp, tối đa 32 MiB. Tệp 100 MiB có 4 part 25 MiB.', 3.14);
  bullet(s, 3, 'Bất đồng bộ có giới hạn', 'Coroutine và Semaphore giới hạn tối đa 4 part đồng thời.', 4.48);
  footer(s, 'Nguồn: FluxioClient.kt và UploadApplicationService.java.');
}
// 7. Methods
{
  const s = slide('Phần 3: Download Range và resume', 'Đã tích hợp trên giao diện');
  bullet(s, 1, 'Tiếp tục từ byte đã ghi', 'Nút Download dùng HTTP Range và buffer 64 KiB; không tải lại phần đã có.', 1.74);
  bullet(s, 2, 'Kiểm tra phiên bản tệp', 'Nếu object version hoặc kích thước đổi, app đặt lại offset về 0.', 3.03);
  bullet(s, 3, 'Đã thử gián đoạn trên emulator', 'Force-stop và ngắt mạng với tệp 100 MiB: cả hai lần hoàn tất, SHA-256 khớp.', 4.32);
  text(s, 'Chưa có số đo hiệu năng download để so sánh với cách tải từ đầu.', 0.82, 5.87, 11.4, 0.6, 15, C.muted);
  footer(s, 'Nguồn: FluxioClient.kt và docs/testing/results/2026-11-29-resumable-download.md.');
}
// 8. Methods
{
  const s = slide('Môi trường và chỉ số đo', 'Thực nghiệm');
  text(s, 'Android Emulator API 37', 0.8, 1.8, 5.35, 0.52, 21, C.navy, true);
  text(s, 'Backend trên host; PostgreSQL + MinIO trong Docker', 0.8, 2.48, 11.5, 0.54, 18, C.ink);
  line(s, 0.8, 3.29, 11.5);
  text(s, 'Số đo trong upload-performance.csv', 0.8, 3.59, 11.6, 0.45, 20, C.navy, true);
  text(s, 'Thời gian toàn lượt', 0.8, 4.28, 4.1, 0.4, 16);
  text(s, 'CPU time của process', 4.87, 4.28, 4.1, 0.4, 16);
  text(s, 'Peak Java heap', 8.93, 4.28, 3.25, 0.4, 16);
  text(s, '50 lượt qua ADB ngày 30/11: 5 lượt mỗi chế độ × 5 kích thước, chạy theo cặp và đảo thứ tự.', 0.8, 5.36, 11.5, 0.65, 17, C.muted);
  footer(s, 'Chỉ số heap là Java heap được lấy mẫu, không phải tổng RAM/RSS.');
}
// 9. Emulator and backend setup
{
  const s = slide('Cấu hình máy ảo để đo', 'Môi trường thử nghiệm');
  text(s, 'Android Emulator: Medium_Phone', 0.8, 1.7, 11.3, 0.49, 22, C.navy, true);
  text(s, 'Android API 37', 0.8, 2.45, 5.4, 0.43, 18, C.ink);
  text(s, 'Kiến trúc x86_64', 6.72, 2.45, 5.4, 0.43, 18, C.ink);
  text(s, '4 lõi CPU ảo', 0.8, 3.12, 5.4, 0.43, 18, C.ink);
  text(s, 'RAM cấu hình 4096 MiB', 6.72, 3.12, 5.4, 0.43, 18, C.ink);
  text(s, 'Màn hình 1080 × 2400, 420 dpi', 0.8, 3.79, 11.5, 0.43, 18, C.ink);
  line(s, 0.8, 4.45, 11.5);
  text(s, 'Backend chạy trên máy host; PostgreSQL và MinIO chạy trong Docker.', 0.8, 4.81, 11.5, 0.6, 17, C.navy, true);
  text(s, 'MinIO qua adb reverse: emulator 127.0.0.1:9000 → host. Kết quả đo trong môi trường nội bộ.', 0.8, 5.67, 11.5, 0.59, 15, C.muted);
  footer(s, 'Nguồn: cấu hình AVD, docker-compose.e2e.yml và 50 lượt đo ngày 30.11.2026.');
}
// 10. All five file sizes
{
  const s = slide('Số đo theo 5 kích thước tệp', 'Các lượt upload thành công');
  text(s, 'Kích thước', 0.77, 1.72, 1.55, 0.36, 14, C.muted, true);
  text(s, 'NORMAL: n / thời gian / CPU / heap', 2.37, 1.72, 4.9, 0.36, 14, C.blue, true);
  text(s, 'OPTIMIZED: n / thời gian / CPU / heap', 7.29, 1.72, 5.08, 0.36, 14, C.green, true);
  line(s, 0.77, 2.14, 11.7);
  fileGroups.forEach((g, i) => {
    const y = 2.35 + i * 0.77;
    const n = summary(g.bytes, 'NORMAL'), o = summary(g.bytes, 'OPTIMIZED');
    const label = x => `n=${x.n}   ${fixed(x.duration)} s   ${fixed(x.cpu)} s   ${fixed(x.heap)} MiB`;
    text(s, g.label, 0.77, y, 1.55, 0.48, 16, C.navy, true);
    text(s, label(n), 2.37, y, 4.8, 0.48, 14, C.ink);
    text(s, label(o), 7.29, y, 5.0, 0.48, 14, C.ink);
    if (i < 4) line(s, 0.77, y + 0.61, 11.7);
  });
  text(s, 'Trung vị của 5 lượt mỗi chế độ/kích thước. 1,36 GB = 1.358.121.652 byte ≈ 1,26 GiB.', 0.79, 6.32, 11.5, 0.35, 12, C.muted);
  footer(s, 'Nguồn: upload-performance.csv. 50 lượt ghép cặp qua ADB ngày 30.11.2026.');
}
// 11. Duration of smaller files
{
  const s = slide('Thời gian: tệp 10–100 MiB', 'NORMAL và OPTIMIZED');
  text(s, 'Median thời gian toàn lượt, thang 0–6 giây', 0.79, 1.61, 11.4, 0.42, 17, C.navy, true);
  resultPair(s, fileGroups[0], 'duration', 6, 2.30, 's');
  resultPair(s, fileGroups[1], 'duration', 6, 3.55, 's');
  resultPair(s, fileGroups[2], 'duration', 6, 4.80, 's');
  text(s, 'Ở 10–100 MiB, median OPTIMIZED cao hơn 0,04–0,18 giây trong bộ đo này.', 0.79, 6.26, 11.5, 0.44, 12, C.muted);
  footer(s, 'Nguồn: upload-performance.csv. 5 lượt mỗi chế độ/kích thước qua ADB ngày 30.11.2026.');
}
// 12. Duration of larger files
{
  const s = slide('Thời gian: tệp 500 MiB–1,36 GB', 'NORMAL và OPTIMIZED');
  text(s, 'Median thời gian toàn lượt, thang 0–70 giây', 0.79, 1.61, 11.4, 0.42, 17, C.navy, true);
  resultPair(s, fileGroups[3], 'duration', 70, 2.43, 's');
  resultPair(s, fileGroups[4], 'duration', 70, 4.20, 's');
  text(s, 'Median OPTIMIZED giảm 2,7% ở 500 MiB và 10,5% ở 1,36 GB trong bộ đo này.', 0.79, 6.13, 11.5, 0.43, 14, C.muted);
  footer(s, 'Nguồn: upload-performance.csv. 5 lượt mỗi chế độ/kích thước qua ADB ngày 30.11.2026.');
}
// 13. CPU across all sizes
{
  const s = slide('CPU process theo kích thước tệp', 'Các lượt upload thành công');
  text(s, 'Median CPU process (giây). Mỗi cặp có thang riêng để thấy chênh lệch trong cùng kích thước.', 0.78, 1.62, 11.4, 0.53, 15, C.navy, true);
  fileGroups.forEach((g, i) => {
    const n = summary(g.bytes, 'NORMAL'), o = summary(g.bytes, 'OPTIMIZED');
    resultPair(s, g, 'cpu', Math.max(n.cpu, o.cpu) * 1.05, 2.26 + i * 0.82, 's');
  });
  footer(s, 'Nguồn: 50 lượt qua ADB ngày 30.11.2026. CPU là thời gian tích lũy của tiến trình Android.');
}
// 14. Heap across all sizes
{
  const s = slide('Java heap theo kích thước tệp', 'Các lượt upload thành công');
  text(s, 'Median peak Java heap (MiB). Mỗi cặp có thang riêng; độ dài bar không so sánh giữa các hàng.', 0.78, 1.62, 11.4, 0.53, 15, C.navy, true);
  fileGroups.forEach((g, i) => {
    const n = summary(g.bytes, 'NORMAL'), o = summary(g.bytes, 'OPTIMIZED');
    resultPair(s, g, 'heap', Math.max(n.heap, o.heap) * 1.05, 2.26 + i * 0.82, 'MiB');
  });
  footer(s, 'Nguồn: 50 lượt qua ADB ngày 30.11.2026. Peak Java heap được lấy mẫu mỗi 100 ms.');
}
// 15. Recovery
{
  const s = slide('Tiếp tục sau gián đoạn', 'Độ ổn định');
  bullet(s, 1, 'Lưu uploadId và thông tin file', 'App giữ phiên multipart để có thể tiếp tục sau khi mở lại.', 1.78);
  bullet(s, 2, 'Đối soát part với backend', 'GET parts xác nhận part nào đã có trên MinIO.', 3.12);
  bullet(s, 3, 'Chỉ gửi phần còn thiếu', 'Lỗi kết nối hoặc HTTP 5xx được chờ và thử lại khi dịch vụ phục hồi.', 4.46);
  footer(s, 'HTTP 401 cần đăng nhập lại; cần dữ liệu phiên và object multipart còn nguyên.');
}
// 16. Conclusion
{
  const s = slide('Kết luận và giới hạn', 'Tổng kết');
  bullet(s, 1, 'Đã triển khai các kỹ thuật cốt lõi', 'Streaming, multipart bất đồng bộ và Download Range có resume trên giao diện.', 1.78);
  bullet(s, 2, 'Đã thử phục hồi upload và download', 'Upload tệp ~1,26 GiB thành công; download 100 MiB tiếp tục sau force-stop và mất mạng.', 3.12);
  bullet(s, 3, 'Thời gian tệp 1,36 GB giảm trong bộ đo qua ADB', 'Median 62,79 → 56,18 giây, giảm 10,5%. Kết quả được đo trên Android Emulator.', 4.46);
  footer(s, 'Nguồn: benchmark-logs, 2026-11-29-multipart-recovery.md và 2026-11-29-resumable-download.md.');
}

const slideXml = s => `<?xml version="1.0" encoding="UTF-8" standalone="yes"?><p:sld xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"><p:cSld><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="0" cy="0"/><a:chOff x="0" y="0"/><a:chExt cx="0" cy="0"/></a:xfrm></p:grpSpPr>${s.xml.join('')}</p:spTree></p:cSld><p:clrMapOvr><a:masterClrMapping/></p:clrMapOvr></p:sld>`;
const rels = body => `<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">${body}</Relationships>`;
put('[Content_Types].xml', `<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/ppt/presentation.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"/><Override PartName="/ppt/slideMasters/slideMaster1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideMaster+xml"/><Override PartName="/ppt/slideLayouts/slideLayout1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideLayout+xml"/><Override PartName="/ppt/theme/theme1.xml" ContentType="application/vnd.openxmlformats-officedocument.theme+xml"/><Override PartName="/docProps/core.xml" ContentType="application/vnd.openxmlformats-package.core-properties+xml"/>${slides.map((_, i) => `<Override PartName="/ppt/slides/slide${i+1}.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slide+xml"/>`).join('')}</Types>`);
put('_rels/.rels', rels('<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="ppt/presentation.xml"/><Relationship Id="rId2" Type="http://schemas.openxmlformats.org/package/2006/relationships/metadata/core-properties" Target="docProps/core.xml"/>'));
put('docProps/core.xml', `<?xml version="1.0" encoding="UTF-8" standalone="yes"?><cp:coreProperties xmlns:cp="http://schemas.openxmlformats.org/package/2006/metadata/core-properties" xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:title>Fluxio - Tối ưu truyền tệp lớn trên Android</dc:title><dc:creator>Fluxio</dc:creator></cp:coreProperties>`);
put('ppt/presentation.xml', `<?xml version="1.0" encoding="UTF-8" standalone="yes"?><p:presentation xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"><p:sldMasterIdLst><p:sldMasterId id="2147483648" r:id="rId1"/></p:sldMasterIdLst><p:sldIdLst>${slides.map((_,i)=>`<p:sldId id="${256+i}" r:id="rId${i+2}"/>`).join('')}</p:sldIdLst><p:sldSz cx="${W}" cy="${H}" type="screen16x9"/><p:notesSz cx="6858000" cy="9144000"/></p:presentation>`);
put('ppt/_rels/presentation.xml.rels', rels('<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="slideMasters/slideMaster1.xml"/>' + slides.map((_,i)=>`<Relationship Id="rId${i+2}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide" Target="slides/slide${i+1}.xml"/>`).join('')));
put('ppt/slideMasters/slideMaster1.xml', `<?xml version="1.0" encoding="UTF-8" standalone="yes"?><p:sldMaster xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"><p:cSld><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="0" cy="0"/><a:chOff x="0" y="0"/><a:chExt cx="0" cy="0"/></a:xfrm></p:grpSpPr></p:spTree></p:cSld><p:clrMap accent1="accent1" accent2="accent2" accent3="accent3" accent4="accent4" accent5="accent5" accent6="accent6" bg1="lt1" bg2="lt2" folHlink="folHlink" hlink="hlink" tx1="dk1" tx2="dk2"/><p:sldLayoutIdLst><p:sldLayoutId id="2147483649" r:id="rId1"/></p:sldLayoutIdLst><p:txStyles><p:titleStyle/><p:bodyStyle/><p:otherStyle/></p:txStyles></p:sldMaster>`);
put('ppt/slideMasters/_rels/slideMaster1.xml.rels', rels('<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/><Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/theme" Target="../theme/theme1.xml"/>'));
put('ppt/slideLayouts/slideLayout1.xml', `<?xml version="1.0" encoding="UTF-8" standalone="yes"?><p:sldLayout xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" type="blank" preserve="1"><p:cSld name="Blank"><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="0" cy="0"/><a:chOff x="0" y="0"/><a:chExt cx="0" cy="0"/></a:xfrm></p:grpSpPr></p:spTree></p:cSld><p:clrMapOvr><a:masterClrMapping/></p:clrMapOvr></p:sldLayout>`);
put('ppt/slideLayouts/_rels/slideLayout1.xml.rels', rels('<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="../slideMasters/slideMaster1.xml"/>'));
put('ppt/theme/theme1.xml', `<?xml version="1.0" encoding="UTF-8" standalone="yes"?><a:theme xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" name="Fluxio"><a:themeElements><a:clrScheme name="Fluxio"><a:dk1><a:srgbClr val="10253F"/></a:dk1><a:lt1><a:srgbClr val="FFFFFF"/></a:lt1><a:dk2><a:srgbClr val="17263B"/></a:dk2><a:lt2><a:srgbClr val="EDF4FB"/></a:lt2><a:accent1><a:srgbClr val="2463C5"/></a:accent1><a:accent2><a:srgbClr val="27B6C8"/></a:accent2><a:accent3><a:srgbClr val="157A65"/></a:accent3><a:accent4><a:srgbClr val="C68020"/></a:accent4><a:accent5><a:srgbClr val="B43C4B"/></a:accent5><a:accent6><a:srgbClr val="5A6B7C"/></a:accent6><a:hlink><a:srgbClr val="2463C5"/></a:hlink><a:folHlink><a:srgbClr val="5A6B7C"/></a:folHlink></a:clrScheme><a:fontScheme name="Fluxio"><a:majorFont><a:latin typeface="Arial"/></a:majorFont><a:minorFont><a:latin typeface="Arial"/></a:minorFont></a:fontScheme><a:fmtScheme name="Fluxio"><a:fillStyleLst><a:solidFill><a:schemeClr val="accent1"/></a:solidFill></a:fillStyleLst><a:lnStyleLst><a:ln w="9525"><a:solidFill><a:schemeClr val="accent1"/></a:solidFill></a:ln></a:lnStyleLst><a:effectStyleLst><a:effectStyle><a:effectLst/></a:effectStyle></a:effectStyleLst><a:bgFillStyleLst><a:solidFill><a:schemeClr val="lt1"/></a:solidFill></a:bgFillStyleLst></a:fmtScheme></a:themeElements></a:theme>`);
slides.forEach((s, i) => { put(`ppt/slides/slide${i+1}.xml`, slideXml(s)); put(`ppt/slides/_rels/slide${i+1}.xml.rels`, rels('<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/>')); });
fs.mkdirSync(outDir, { recursive: true });
if (fs.existsSync(out)) fs.unlinkSync(out);
const zipCommand = `$ErrorActionPreference='Stop'; Add-Type -AssemblyName System.IO.Compression; Add-Type -AssemblyName System.IO.Compression.FileSystem; $source='${work.replace(/'/g,"''")}'; $target='${(out + '.zip').replace(/'/g,"''")}'; $archive=[IO.Compression.ZipFile]::Open($target,[IO.Compression.ZipArchiveMode]::Create); try { Get-ChildItem -LiteralPath $source -File -Recurse | ForEach-Object { $relative=$_.FullName.Substring($source.Length+1).Replace('\\','/'); [IO.Compression.ZipFileExtensions]::CreateEntryFromFile($archive,$_.FullName,$relative,[IO.Compression.CompressionLevel]::Optimal) | Out-Null } } finally { $archive.Dispose() }`;
execFileSync('powershell', ['-NoProfile', '-Command', zipCommand], { stdio: 'inherit' });
fs.renameSync(out + '.zip', out);
fs.rmSync(work, { recursive: true, force: true });
console.log(`${out}\n${slides.length} slides`);
