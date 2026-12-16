# Đo bốn kỹ thuật Android trong lúc truyền 36 MiB

16/12/2026 · Nhóm 9 · [Biểu đồ tương tác](../bq-results/bq-LIVE-95ce7524.html) · [22 lượt gốc](../bq-results/bq-LIVE-95ce7524.csv) · [Tái lập](ANDROID_DEMO.md) · [Kịch bản demo](ANDROID_DEFENSE.md)

**Hai kết quả nhất quán nhất là giảm thời gian chuẩn bị nguồn và tăng tốc khi dùng bốn tác vụ.** Gộp tiến độ giúp giảm số lần phát, nhưng tỷ lệ khung vượt hạn vẫn cao. Bỏ ghi tạm vào Room giảm số lệnh ghi, chưa chứng minh tăng tốc ổn định.

## Thiết kế đối chứng

- Cùng APK Optimized benchmark của giai đoạn 3, cùng tiến trình, thiết bị ảo Android 14 API 34 x86_64, hai lõi ảo, RAM 1.536 MiB, màn hình 720 × 1280, SwiftShader. Máy Windows 8 GB RAM. Giữ nguyên phiên bản ứng dụng. Chỉ sửa gói kiểm thử và công cụ đo. SHA-256 APK được đối chiếu với [đợt thiết bị](ANDROID_DEVICE_2026-12-16.md).
- DeviceProbeTest.liveUpload dùng một URI MediaStore. Ứng dụng gọi AppDiagnostics.recordUpload và FluxioClient.uploadMultipart để gửi thật bằng OkHttp qua 10.0.2.2 tới máy chủ HTTP thử trên máy tính. ActiveTransferCard trong MainActivity nhận tiến độ từ StateFlow. Bài thử chỉ hiển thị thẻ, không qua đăng nhập hoặc toàn bộ tab Tiến trình. Không có độ trễ chèn vào truyền tải.
- 36 phần × 1 MiB để vượt ngưỡng 32 URL mỗi lô. Máy chủ thử từ chối dữ liệu sai SHA-256, PUT trùng hoặc danh sách hoàn tất sai. Mỗi lượt kiểm tra đúng 36 phần, hai lần lấy URL, đủ 37.748.736 byte gửi và xác nhận, không retry, không còn phiên chờ. **22/22 lượt đạt, tương ứng 792 PUT.** Không ghép tệp tải lại ở phép thử này. Đối chứng tải xuống so hash toàn tệp thuộc [đợt MinIO](ANDROID_PILOT_2026-12-16.md).
- Loại khối 0 gồm hai lượt làm nóng. Bốn khối sau mỗi khối chứa FULL và bốn cấu hình tắt riêng từng kỹ thuật. Khối 2 đảo thứ tự khối 1, khối 4 đảo khối 3. Dùng chung một lượt FULL trong mỗi khối. Như vậy có 20 lượt phân tích, bốn quan sát cho mỗi cấu hình. Không coi bốn đối chiếu trong cùng khối là độc lập.
- Tính trung vị theo cấu hình. Phần trăm giảm tính bằng 100 × (1 − trung vị FULL / trung vị khi tắt). Số khối tốt hơn tính bằng so sánh trực tiếp trong cùng khối. Giữ cả khối đầu dù thời gian FULL lớn nhất. Không có căn cứ khái quát cho mọi thiết bị.

## Kết quả

| Câu hỏi | Tắt riêng | FULL | FULL thấp hơn |
|---|---:|---:|---:|
| M1 · Chuẩn bị nguồn mất bao lâu? | 1.053,5 ms | 9 ms | 4/4 khối |
| M2 · Truyền xong trong bao lâu? | 37,387 s | 16,473 s | 4/4 khối |
| M3 · P95 thời gian khung hình là bao nhiêu? | 100,114 ms | 75,644 ms | 3/4 khối |
| M4 · CPU toàn tiến trình dùng bao nhiêu thời gian? | 4.183,5 ms | 3.941,5 ms | 2/4 khối |

### M1 · I/O và cache

AndroidUploadSource.prepare kiểm tra khả năng seek trước khi mở vùng đọc. NO_M1 ghi 36 MiB vào cache mỗi lần. FULL không sao chép với URI này. Chuẩn bị nhanh hơn cả bốn khối. Với nguồn không hỗ trợ seek, ứng dụng vẫn có thể cần cache. Ghi ít tệp trung gian không chứng minh tiết kiệm heap. Đợt MinIO 24 MiB ghi nhận heap lấy mẫu cao hơn 23,8% khi bật cả sáu cơ chế.

### M2 · Một hoặc bốn tác vụ

Đỉnh đồng thời thực tế là 1 và 4. Thời gian trung vị giảm 55,9%. Khi nhận xong lô URL thứ hai, FULL đã ghi nhận 24–25 PUT thành công, NO_M2 ghi nhận 30, đều dưới 32. Điều này xác nhận hàng đợi có thể lấy URL kế tiếp khi lô đầu vẫn đang truyền. Cả hai dùng runPartQueue nên không tách được lợi ích riêng của việc lấy trước URL. P95 khung hình ở NO_M2 là 63,587 ms, thấp hơn FULL. Cần thử thêm hai tác vụ trước khi chọn cấu hình cân bằng giữa giao diện và thời gian truyền.

### M3 · Compose khi có tải mạng

UploadMeter.wrote gộp cập nhật trong 100 ms, còn ACK và chuyển pha vẫn phát ngay. Trung vị số lần phát giảm từ 615 xuống 121. P95 từng lượt lấy theo thứ hạng làm tròn lên rồi mới tính trung vị, giảm 24,4%. Ở khối 1, P95 của FULL lại cao hơn (150,040 so với 87,602 ms). Không có báo cáo FrameMetrics bị mất trong cửa sổ đo.

Số khung vượt deadline là 731/855 (85,5%) khi tắt M3 và 406/467 (86,9%) ở FULL. Tỷ lệ **tăng 1,4 điểm phần trăm** dù số khung vượt hạn giảm. Giao diện vẽ ít khung hơn khi phát ít cập nhật, thời lượng upload từng lượt cũng khác nhau. Đây là lý do phải công bố cả mẫu số. Chưa thể khẳng định giao diện mượt hơn. Phép phát lại tiến độ 3 giây trước đây kiểm soát đầu vào tốt hơn nhưng thiếu tải truyền thực.

### M4 · Ghi Room

Mỗi phần 1 MiB có bốn mốc 256 KiB. NO_M4 ghi 144 ước lượng tạm so với 0 ở FULL. Cả hai vẫn lưu ACK của 36 phần. Trung vị thời gian tải là 16,514 và 16,473 giây. CPU và thời gian tải chỉ thấp hơn ở hai trong bốn khối. Kết luận được hỗ trợ là giảm số lần gọi ghi tạm. Chưa đo số lần ghi vật lý, điện năng hoặc thời gian chờ khóa cơ sở dữ liệu.

## Tái kiểm tra nhanh

```powershell
python -B -X utf8 bq-work/test_live.py -v
python -B -X utf8 bq-work/measure_live.py bq-results/bq-LIVE-95ce7524.csv
```

Lệnh đầu kiểm tra máy chủ thử và các trường hợp dữ liệu không hợp lệ bằng mẫu riêng. Lệnh sau kiểm tra CSV và tái tạo trang HTML. Mã chạy nằm trong DeviceProbeTest.withCard, frameStats, liveUpload và bq-work/Run-AndroidDeviceProbes.ps1. Các số liệu còn chịu ảnh hưởng của tải máy chủ, trình giả lập đồ họa, bộ nhớ đệm và thứ tự thực thi. Không dùng kết quả này thay cho đo trên điện thoại.
