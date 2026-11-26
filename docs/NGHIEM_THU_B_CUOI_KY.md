# Nghiệm thu phần B trên Android

## Kiểm tra trên bản cài

Ngày 27/11/2026, tại commit `9996d16`, 78 unit test đã qua. Trên máy ảo API 37, 32/32 test thiết bị đã qua khi bật `livePasswordTest` và trỏ bản debug thử nghiệm tới backend cục bộ. Các test dùng fixture kiểm tra điều hướng lịch sử, dữ liệu biểu đồ, bộ lọc huy hiệu và vòng đời màn hình. Test đổi mật khẩu tạo tài khoản riêng và đăng nhập lại qua API thật. Test giọng nói đã tạo được tệp âm thanh tiếng Việt sau khi tải lại gói giọng trên máy ảo. Các mục dưới đây là checklist kiểm tra thủ công.

- [x] Hồ sơ: sửa cân nặng rồi đóng và mở lại ứng dụng. Đối chiếu cân nặng với GET users/me. Nhập chiều cao 999 để kiểm tra báo lỗi. Tắt mạng rồi thử tải lại khi có mạng.
- [ ] Trên hai thiết bị dùng cùng tài khoản thử riêng, đổi mật khẩu trên thiết bị thứ nhất. Thử một yêu cầu cần đăng nhập trên thiết bị thứ hai và kiểm tra thông báo hết phiên. Thử đăng nhập bằng mật khẩu mới.
- [ ] Tắt/bật giọng, nghe thử tiếng Việt và mở lại cài đặt. Kiểm tra trên điện thoại có cài dữ liệu giọng Việt. Xác nhận giọng miền Nam bằng nghe thực tế.
- [ ] Tiến độ: kiểm tra một tài khoản trống và một tài khoản có buổi tập. So ngày, tổng rep trên biểu đồ với lịch tháng. Chọn một buổi, xem chi tiết và bấm Tập lại.
- [ ] Huy hiệu: so tổng XP với hạng hồ sơ, thử bộ lọc Đã đạt/Chưa đạt. Kiểm tra mốc chuỗi 7 ngày và mốc 5.000 XP riêng một bài với tài khoản có dữ liệu tương ứng.
- [ ] Thử thách trên máy: tạo hai thử thách, mở từng thẻ và sao chép mã. Mỗi mã có 6 ký tự và hai mã khác nhau. Tìm bạn không dấu, xoay máy, gửi lời mời rồi mở lại. Kiểm tra mã, hạn thử thách và trạng thái Đã mời.
- [ ] Thông báo trên máy: mở một lời mời, kiểm tra trạng thái đã đọc rồi chọn tham gia/từ chối. Kiểm tra nút Trang chủ và Back. Sau khi đăng xuất, Back phải giữ người dùng ngoài màn hồ sơ.

## Tích hợp đã đối chiếu trên develop ngày 27/11/2026

- [x] PR #25 đã nối các màn Cộng đồng qua `SocialRepository` và Retrofit. Tài khoản demo trên Azure đọc được hồ sơ, thành tích, 50 buổi tập gần nhất (tối đa), thử thách, thông báo và bảng xếp hạng. Cả sáu API trả HTTP 200.
- [x] PR #26 đã tích hợp bộ lập lịch nhắc tập và cài đặt giọng nói với luồng tập. Bộ unit test Android có kiểm tra lịch nhắc.
- [ ] Thử hai tài khoản trên hai máy, đối chiếu thành viên và điểm sau một buổi tập. Kiểm tra thông báo nhắc tập thực tế sau khi chọn giờ, đổi giờ và tắt nhắc.

## Web Admin

PR #27 đã đưa giao diện React, API quản trị và migration V7 vào `develop`. Trên Azure, cả `/admin/` và `/admin/users` trả HTML 200. API thống kê trả 401 khi thiếu token và 403 khi dùng token người tập. Các thao tác quản trị trong video dùng PostgreSQL cục bộ và giao diện của bản đã merge. [Web trên Azure](https://aicoach-r15.koreacentral.cloudapp.azure.com/admin/) · [PR #27](https://github.com/ngocthuan-tech/nt118-mobile-app-development/pull/27)

[Video demo](../admin-web/evidence/demo.mp4) · [Đăng nhập](../admin-web/evidence/01-login.png) · [Tổng quan](../admin-web/evidence/02-dashboard.png) · [Người dùng](../admin-web/evidence/03-users.png) · [Bài tập](../admin-web/evidence/04-exercises.png) · [Giáo án](../admin-web/evidence/05-plans.png)
