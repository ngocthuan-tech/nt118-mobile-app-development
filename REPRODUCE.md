# AI Coach — Hướng dẫn dựng lại hệ thống (Reproducibility)

Tài liệu này đi kèm **video Reproducibility**. Các lệnh dưới đây giống hệt trong video, làm theo đúng thứ tự.

| Thông tin | Giá trị |
|---|---|
| Máy chủ | `aicoach-r15.koreacentral.cloudapp.azure.com` (Azure VM, Ubuntu) |
| Tài khoản SSH | `giangvien` — mật khẩu trong `Others/ssh_giangvien.txt` (có quyền `sudo` và `docker`) |
| Mã nguồn | `https://github.com/ngocthuan-tech/nt118-mobile-app-development` — tag **`v1.0-final`** |
| Kiến trúc | Docker Compose: `db` (PostgreSQL 16) · `api` (Spring Boot 3) · `admin-web` (React) · `caddy` (HTTPS) |

**Máy giảng viên cần:** SSH và `scp` (có sẵn trên Windows 10+/macOS/Linux), Postman.

**Thư mục `Others` trong file nộp:**

```
Others/
├── github_link.txt
├── ssh_giangvien.txt          ← user + mật khẩu SSH
├── tai_khoan_admin.txt        ← tài khoản web admin
├── config/.env                ← cấu hình thật (mật khẩu DB, khoá JWT, email) — không có trên GitHub
├── database/aicoach_db.sql    ← bản sao lưu database, khớp với tag v1.0-final
└── postman/AICoach_Reproducibility.postman_collection.json
```

---

## Bước 1. SSH vào máy chủ

Mở terminal **trong thư mục `Others`** (để dùng lại ở bước 5):

```bash
ssh giangvien@aicoach-r15.koreacentral.cloudapp.azure.com
```

Lần đầu kết nối, gõ `yes` để tin cậy máy chủ, rồi nhập mật khẩu trong `ssh_giangvien.txt`.

## Bước 2. (Tuỳ chọn) Xem hệ thống đang chạy

```bash
cd ~/aicoach/backend
docker compose ps
bash scripts/verify.sh
```

## Bước 3. Xoá sạch hệ thống

```bash
cd ~/aicoach/backend && docker compose down -v --rmi local
cd ~ && rm -rf ~/aicoach ~/aicoach_db.sql
docker ps -a
docker volume ls
```

Lúc này container, database, image tự build và mã nguồn đều đã bị xoá; API không còn trả lời.
Xoá theo cách khác (ví dụ chỉ `rm -rf ~/aicoach`) thì các bước sau vẫn dựng lại được.

## Bước 4. Tải lại mã nguồn từ GitHub

```bash
git clone --branch v1.0-final --depth 1 https://github.com/ngocthuan-tech/nt118-mobile-app-development.git ~/aicoach
cd ~/aicoach/backend
git log -1 --oneline
```

## Bước 5. Đưa file cấu hình và bản sao lưu lên máy chủ

Mở **một terminal mới trên máy giảng viên**, đứng trong thư mục `Others`:

```bash
scp config/.env giangvien@aicoach-r15.koreacentral.cloudapp.azure.com:~/aicoach/backend/.env
scp database/aicoach_db.sql giangvien@aicoach-r15.koreacentral.cloudapp.azure.com:~/aicoach_db.sql
```

Quay lại cửa sổ SSH, kiểm tra:

```bash
ls -la ~/aicoach/backend/.env ~/aicoach_db.sql
```

## Bước 6. Khôi phục database

```bash
cd ~/aicoach/backend
bash scripts/restore-db.sh ~/aicoach_db.sql
```

Script tự khởi động PostgreSQL, tạo lại database trống rồi nạp bản sao lưu.

## Bước 7. Build và chạy toàn bộ hệ thống

```bash
docker compose up -d --build
```

Lần đầu mất khoảng **5–15 phút** (build Spring Boot bằng Maven và web admin bằng Node). Chờ tới khi dấu nhắc lệnh hiện lại.

## Bước 8. Kiểm tra hệ thống

```bash
bash scripts/verify.sh
```

Script kiểm tra container, database (bảng, phiên bản Flyway, dữ liệu, tài khoản admin), HTTPS, web admin, Swagger và bảo mật JWT.
Kết quả đúng: tất cả `[ OK ]` và dòng **`==> HỆ THỐNG ĐÃ SẴN SÀNG`**. Script tự chờ API khởi động (tối đa 3 phút), không cần chạy lại.

> Container `admin-web` ở trạng thái **exited (0) là bình thường**: nó chỉ chép web admin cho Caddy rồi tự tắt.

## Bước 9. Gọi API bằng Postman

1. Postman → **Import** → chọn `Others/postman/AICoach_Reproducibility.postman_collection.json`
   (không cần chọn environment — địa chỉ server đã nằm trong collection).
2. Bấm **Send** lần lượt từ 1 đến 5, hoặc chuột phải collection → **Run collection** → **Run**:

| # | Request | Kết quả đúng |
|---|---|---|
| 1 | Health | 200, server và database UP |
| 2 | Đăng ký | 201 — email tự tạo mới mỗi lần, gọi lại bao nhiêu lần cũng được |
| 3 | Đăng nhập | 200 — token tự lưu |
| 4 | Trang chủ (có token) | 200 |
| 5 | Trang chủ không token | **401** — bảo mật hoạt động đúng |

Ngoài ra có thể xem toàn bộ API tại Swagger: `https://aicoach-r15.koreacentral.cloudapp.azure.com/swagger-ui.html`
và web admin tại `https://aicoach-r15.koreacentral.cloudapp.azure.com/admin/` (tài khoản trong `tai_khoan_admin.txt`).

---

## Xử lý sự cố

| Hiện tượng | Cách xử lý |
|---|---|
| SSH: `Permission denied` sau 5 lần gõ sai mật khẩu, rồi `Connection refused/timed out` | Máy chủ tạm chặn IP 10 phút để chống dò mật khẩu. Chờ 10 phút rồi thử lại |
| `permission denied while trying to connect to the Docker daemon` | Thoát SSH (`exit`) rồi đăng nhập lại |
| `scp: ... No such file or directory` | Chưa làm bước 4 (thư mục `~/aicoach/backend` chưa có) |
| `docker compose up` báo `Thieu DB_PASSWORD/JWT_SECRET/API_DOMAIN` | Chưa chép `.env` (bước 5) hoặc chép sai thư mục |
| Build dừng với `exit code: 137` / `Killed` | Thiếu RAM lúc build — chạy lại `docker compose up -d --build` |
| `verify.sh` báo `api: liên tục khởi động lại` | `docker compose logs --tail 80 api` — thường do `.env` sai |
| `verify.sh` báo database lệch phiên bản Flyway | Dùng đúng `aicoach_db.sql` trong file nộp (khớp tag `v1.0-final`) |
| `verify.sh` báo lỗi HTTPS ngay sau khi build | Chờ 1–2 phút cho Caddy khởi động, chạy lại `bash scripts/verify.sh` |

## Ghi chú kỹ thuật

- **Không có bí mật trên GitHub:** mật khẩu database, khoá JWT, mật khẩu email chỉ nằm trong `.env` (đã `.gitignore`); repo chỉ có `backend/.env.example`.
- **Cấu trúc database** do Flyway tạo từ `backend/src/main/resources/db/migration/V*.sql`. Bản sao lưu và tag `v1.0-final` được tạo cùng lúc nên cùng phiên bản migration.
- **Dữ liệu nền** (9 bài tập, 3 giáo án) và tài khoản quản trị đầu tiên được server tự nạp khi khởi động, kể cả khi không khôi phục bản sao lưu.
- **Chứng chỉ HTTPS** lưu ở `/var/lib/aicoach/caddy` (ngoài thư mục mã nguồn và ngoài volume Docker), nên xoá/dựng lại không phải xin lại chứng chỉ Let's Encrypt.
- Các script chỉ dùng `bash scripts/<tên>.sh`, chạy lại nhiều lần được. `verify.sh` chỉ đọc, không thay đổi hệ thống.

---

## Dành cho nhóm: chuẩn bị trước khi nộp (làm 1 lần, đúng thứ tự)

1. Merge code, gắn tag rồi push: `git tag v1.0-final && git push origin v1.0-final`.
2. Trên máy ảo (user `azureuser`): `cd ~/nt118-mobile-app-development && git pull`, rồi
   `sudo bash backend/scripts/setup-teacher-access.sh` → tạo user `giangvien`, fail2ban, swap, khoá phiên bản Docker,
   thư mục chứng chỉ. Lưu mật khẩu in ra vào `Others/ssh_giangvien.txt`.
3. Azure Portal → `vm-aicoach` → **Networking** → luật cổng **22** → Source = **Any** → Save.
4. **Sao lưu dữ liệu thật TRƯỚC khi tập dượt** (bước 3 sẽ xoá database):
   `cd ~/nt118-mobile-app-development/backend && bash scripts/backup-db.sh` rồi tải `~/aicoach_db.sql` về `Others/database/`,
   chép `.env` hiện tại về `Others/config/.env` (đặt `SEED_DEMO=false`).
5. Đăng nhập bằng `giangvien`, làm bước 3 → 9 ở trên. Tập ít nhất **2 lần** liền đều đạt thì mới quay video.
6. Quay video xong: `bash scripts/backup-db.sh` lần cuối → thay `Others/database/aicoach_db.sql`.
7. Từ lúc quay video tới khi có điểm: không stop VM, không sửa luật cổng 22, không đổi mật khẩu `giangvien`,
   không xoá/sửa tag, không deploy code mới lên máy chủ. Nếu bắt buộc phải sửa code: tag mới + backup mới + quay lại bước 4 của video.
