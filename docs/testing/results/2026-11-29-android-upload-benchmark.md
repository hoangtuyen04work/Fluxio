# Android upload benchmark — 2026-11-29

## Môi trường và cách đo

- Android Emulator `Google sdk_gphone64_x86_64`, API 37; cùng tệp `one2one-test-file-100mb.bin` (104,857,600 byte).
- Backend chạy trên host tại `10.0.2.2:8080`; PostgreSQL và MinIO trong Docker. MinIO và PostgreSQL đều healthy khi đo.
- Đường truyền từ emulator tới host qua `eth0`. Hai lượt đối chứng chạy tuần tự, cùng backend và MinIO, không khởi động lại hạ tầng giữa hai lượt.
- App ghi `durationMillis`, `throughputMbps`, `peakHeapBytes`, `processCpuMillis` và `uidTxBytes` trong `benchmark-logs/upload-performance.csv`. `benchmark-logs/upload-trace.csv` ghi chi tiết các part. Thông lượng là kích thước file nhân 8 chia thời gian toàn bộ thao tác; đây không phải tốc độ mạng tức thời.
- Lượt 2 luồng dùng APK trước khi đổi `OPTIMIZED_UPLOAD_CONCURRENCY`; lượt 4 luồng dùng APK build từ cùng code với hằng số đổi từ 2 thành 4. Unit test Android và `assembleDebug` pass trước khi cài APK 4 luồng.

## Kết quả thật: mạng chậm, 100 MiB, multipart

| Số luồng part | Run ID | Thời gian | Throughput | Peak heap | CPU process | UID TX | Trạng thái |
|---:|---|---:|---:|---:|---:|---:|---|
| 2 | `526c3635-deb2-4b89-af33-1e6769958630` | 519,833 ms | 1.614 Mbps | 9,695,520 B (9.25 MiB) | 57,429 ms | 108,322,719 B | SUCCESS |
| 4 | `f92cdf26-b146-4043-9feb-000a0150b16b` | 434,147 ms | 1.932 Mbps | 8,683,840 B (8.28 MiB) | 52,708 ms | 108,313,411 B | SUCCESS |

Lượt 4 luồng nhanh hơn 85,686 ms (16.5%) trong cặp thử này. Trace 2 luồng cho thấy hai part 32 MiB đầu mất khoảng 330–343 giây, trong khi thao tác đọc tệp từ Android chỉ chiếm phần rất nhỏ; thời gian chủ yếu nằm ở việc gửi qua mạng và chờ MinIO. Cả hai lượt đều hoàn tất mà không OOM. Peak heap không tăng theo kích thước tệp, phù hợp với cách streaming bằng bộ đệm 64 KiB cho từng part.

Đây chỉ là **một cặp đo** trong điều kiện mạng chậm và biến động. Không dùng tỷ lệ 16.5% làm kết luận tổng quát. Cần thêm ít nhất ba cặp xen kẽ 2 và 4 luồng trong cùng điều kiện mạng, cùng bản backend, cùng file và loại warm-up để kết luận có ý nghĩa hơn.

## Dữ liệu trước đó và mẫu loại trừ

CSV có 4 lượt 100 MiB `NORMAL` thành công (28,468–85,523 ms) và 7 lượt `OPTIMIZED` thành công (35,386–519,833 ms, gồm hai lượt mạng chậm ở trên). Không lấy các dải này để kết luận chế độ nào nhanh hơn, vì khác thời điểm, APK và có thể khác tải mạng. Các lượt `FAILED` vì HTTP 401 là lỗi phiên xác thực; các lượt `OutOfMemoryError` của bản `NORMAL` cũ là lỗi bộ nhớ trước khi hoàn tất tệp. Không tính thời gian/throughput của chúng vào trung bình. Bản code logger hiện tại ghi throughput bằng 0 cho lượt `FAILED`, vì chia toàn bộ kích thước file cho một khoảng thời gian lỗi rất ngắn tạo ra tốc độ giả.

## Giới hạn và bước đo tiếp

- `peakHeapBytes` là mẫu heap Java theo chu kỳ 100 ms; không bao gồm toàn bộ bộ nhớ native hoặc mức RAM hệ thống của tiến trình.
- `approxCpuPercent` là CPU process chia cho wall time; trên máy đa lõi có thể lớn hơn 100%.
- `uidTxBytes` gồm lưu lượng của UID trong khoảng đo, có thể bao gồm các request điều khiển và truyền lại; không phải kích thước object MinIO chính xác.
- Kết quả này xác nhận app có thể hoàn tất upload 100 MiB khi đường truyền chậm. Chưa kiểm chứng đầy đủ tình huống mất kết nối rồi tự tiếp tục sau khi app bị kill/restart.
- Để đánh giá đề tài, tiếp tục chạy ma trận trong `docs/testing/UPLOAD-PERFORMANCE-TEST-SCRIPT.md`: 1 warm-up và 3 lượt đo cho từng chế độ/kích thước, xen kẽ thứ tự, ghi điều kiện mạng và lỗi riêng.
