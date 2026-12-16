# Kiểm tra tích hợp Fluxio Android ngày 16/12/2026

Nhánh `bq-dev`, bản benchmark, cùng cài trên máy ảo Android 14 API 34 x86_64. Một lượt mỗi bản, thứ tự Normal rồi Optimized. Chạy tuần tự sau khi build xong. Mục đích là kiểm tra đúng cơ chế và đường dữ liệu. Chưa đo khả năng tăng tốc, giảm RAM hay giảm giật.

## Các bước đã chạy

1. Build bằng Gradle wrapper với `-PfluxioTestBuildType=benchmark`, hai tác vụ assemble, hai bộ unit test và hai bộ AndroidTest. 173 tác vụ thành công trong lần build cuối, gồm kiểm tra lintVital. 40/40 unit test mỗi flavor. Kết quả XML nằm trong `Fluxio-Android/app/build/test-results/test{Normal,Optimized}BenchmarkUnitTest`.
2. Cài hai APK ứng dụng, kèm hai gói kiểm thử Android chỉ dùng cho AndroidJUnitRunner. Mỗi flavor chạy 2/2 test đạt, gồm kiểm tra applicationId và `MultipartAndroidTest.lostCompletionCanBeReplayedWithoutResendingBytes`. Xem [hướng dẫn tái lập](ANDROID_DEMO.md).
3. Test tạo tệp MediaStore 2.097.305 byte, gồm bốn phần 512 KiB và phần cuối 153 byte. Gọi FluxioClient trực tiếp, dùng Room, OkHttp và HTTP loopback. Server trong test trả 401 ở yêu cầu complete lần đầu. Client mới mở lại cùng phiên, gửi yêu cầu complete lần hai với cùng khóa và nội dung. Mỗi bản gửi đúng năm PUT. Ghép theo số thứ tự, so từng byte với tệp gốc, xác nhận đã xóa pending sau thành công.
4. Đối chiếu logcat với tag FluxioTest ở thời điểm sau lần complete đầu. Bộ đếm retries bằng 0 vì 401 kết thúc lượt hiện tại. Lần phát lại do client mới thực hiện.

| Chỉ số ghi nhận | Normal | Optimized |
|---|---:|---:|
| Byte đưa vào sink | 2.097.305 | 2.097.305 |
| Byte đã xác nhận | 2.097.305 | 2.097.305 |
| Byte sao chép vào cache để chuẩn bị tệp | 2.097.305 | 0 |
| Số lần phát trạng thái tiến độ, gồm cả chuyển pha | 43 | 12 |
| Ghi ước lượng tạm trong Room | 8 | 0 |
| Số PUT, tính cả lượt khôi phục | 5 | 5 |

Số lần phát phụ thuộc thời gian chạy. Số lần ghi tạm loại trừ giao dịch ACK, đối soát và lưu trạng thái. Không suy ra tổng số lần ghi vật lý, số khung hình hay hiệu năng riêng của M3 từ hai cấu hình có nhiều thay đổi.

## Bản dựng được kiểm tra

| APK ứng dụng | SHA-256 |
|---|---|
| app-normal-benchmark.apk | `5EA641FE789F98BB5A0DE2997ED6BD1D29F27B175EF14896EAA240EA6BF76323` |
| app-optimized-benchmark.apk | `D1CF872116D1444F59C6404433B504654281F5FD948B7D5E4A7D504CED5D306F` |

Giới hạn của bài thử gồm part size giả lập nhỏ, không đi qua màn hình chọn tệp và đăng nhập, không có Spring Boot, MinIO hay mạng ngoài, không giết tiến trình thật. Bài thử mô phỏng lỗi xác thực ở bước hoàn tất. Chưa chứng minh phía server đã commit trước khi mất phản hồi. Tiếp theo cần kiểm tra tệp nhiều phần trên backend thật, tải xuống so SHA-256, hủy và mất mạng trên thiết bị, sau đó đo từng preset theo cặp.
