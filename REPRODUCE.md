# AI Coach — Hướng dẫn dựng lại hệ thống (Reproducibility)

> Tài liệu này khớp **từng bước, từng lệnh** với video Reproducibility (folder `Video/Reproducibility`).
> Mỗi khối lệnh ghi rõ chạy ở đâu: **🖥 MÁY THẦY** hay **☁️ MÁY CHỦ** (sau khi SSH). Chỉ cần copy cả khối và dán.

| Thông tin | Giá trị |
|---|---|
| Máy chủ | `aicoach-r15.koreacentral.cloudapp.azure.com` (Azure VM, Ubuntu) |
| Tài khoản SSH | `giangvien` — mật khẩu trong `Others/ssh_giangvien.txt` (có quyền `sudo` và `docker`) |
| Mã nguồn | https://github.com/ngocthuan-tech/nt118-mobile-app-development — tag **`v1.0-final`** |
| Hệ thống | Docker Compose: `db` (PostgreSQL 16) · `api` (Spring Boot 3) · `admin-web` (React) · `caddy` (HTTPS) |
| Thời gian | Khoảng 15–25 phút, phần lớn là chờ build ở bước 7 |

**Máy thầy cần:** `ssh` và `scp` (có sẵn trong PowerShell Windows 10/11, Terminal macOS/Linux), Postman.

**Thư mục `Others` trong file nộp:**

```
Others/
├── REPRODUCE.md               ← chính file này (bản sao để đọc trước khi clone)
├── github_link.txt
├── ssh_giangvien.txt          ← user + mật khẩu SSH
├── tai_khoan_admin.txt        ← tài khoản web admin
├── config/.env                ← cấu hình thật (mật khẩu DB, khoá JWT, email) — KHÔNG có trên GitHub
├── database/aicoach_db.sql    ← bản sao lưu database, khớp với tag v1.0-final
└── postman/AICoach_Reproducibility.postman_collection.json
```

---

## Bước 1. SSH vào máy chủ

**🖥 MÁY THẦY** — mở terminal (PowerShell / Terminal) **ngay trong thư mục `Others`**, rồi chạy:

```bash
ssh giangvien@aicoach-r15.koreacentral.cloudapp.azure.com
```

Lần đầu kết nối gõ `yes`, rồi nhập mật khẩu trong `ssh_giangvien.txt` (gõ mật khẩu sẽ không hiện ký tự — bình thường).

**☁️ MÁY CHỦ** — xem mình là ai, có quyền gì:

```bash
whoami && groups
```

Kết quả có `giangvien` và các nhóm `sudo`, `docker`.

## Bước 2. Xem hệ thống đang chạy

**☁️ MÁY CHỦ**

```bash
cd ~/aicoach/backend && docker compose ps
```

Thấy `backend-db-1`, `backend-api-1`, `backend-caddy-1` đang `Up`.

## Bước 3. Xoá sạch hệ thống

**☁️ MÁY CHỦ**

```bash
cd ~/aicoach/backend && docker compose down -v --rmi local
cd ~ && rm -rf ~/aicoach ~/aicoach_db.sql
docker ps -a
docker volume ls
ls ~
```

Container, database, image tự build, mã nguồn và file backup trên máy chủ đều đã bị xoá
(`docker ps -a` không còn container `backend-*`, `docker volume ls` không còn `backend_pgdata`, `ls ~` trống).

> Thầy xoá theo cách khác cũng được (ví dụ chỉ `rm -rf ~/aicoach`): các bước 4–8 vẫn dựng lại được.

## Bước 4. Tải lại mã nguồn từ GitHub

**☁️ MÁY CHỦ**

```bash
git clone --branch v1.0-final --depth 1 https://github.com/ngocthuan-tech/nt118-mobile-app-development.git ~/aicoach
cd ~/aicoach/backend && git log -1 --oneline && ls
```

## Bước 5. Đưa file cấu hình và bản sao lưu lên máy chủ

**🖥 MÁY THẦY** — mở **thêm một terminal mới**, đứng trong thư mục `Others` (cửa sổ SSH cũ vẫn giữ nguyên):

```bash
scp config/.env giangvien@aicoach-r15.koreacentral.cloudapp.azure.com:aicoach/backend/.env
scp database/aicoach_db.sql giangvien@aicoach-r15.koreacentral.cloudapp.azure.com:aicoach_db.sql
```

Mỗi lệnh hỏi mật khẩu một lần (như bước 1).

**☁️ MÁY CHỦ** — quay lại cửa sổ SSH, kiểm tra 2 file đã lên:

```bash
ls -la ~/aicoach/backend/.env ~/aicoach_db.sql
```

## Bước 6. Khôi phục database

**☁️ MÁY CHỦ**

```bash
cd ~/aicoach/backend && bash scripts/restore-db.sh ~/aicoach_db.sql
```

Script tự khởi động PostgreSQL, tạo lại database trống rồi nạp bản sao lưu; cuối cùng in phiên bản Flyway và số tài khoản.

## Bước 7. Build và chạy toàn bộ hệ thống

**☁️ MÁY CHỦ**

```bash
cd ~/aicoach/backend && docker compose up -d --build
```

Mất khoảng **5–15 phút** (build Spring Boot bằng Maven và web admin bằng Node). Chờ tới khi dấu nhắc lệnh hiện lại,
các dòng cuối có `Started` / `Exited` (container `admin-web` **Exited là bình thường** — chỉ chép web admin cho Caddy rồi tự tắt).

## Bước 8. Kiểm tra hệ thống bằng script

**☁️ MÁY CHỦ**

```bash
cd ~/aicoach/backend && bash scripts/verify.sh
```

Script tự chờ API khởi động (tối đa 3 phút) rồi kiểm tra container, database (bảng, phiên bản Flyway, dữ liệu, tài khoản admin),
HTTPS, web admin, Swagger và bảo mật JWT.
**Kết quả đúng:** tất cả `[ OK ]` và dòng **`==> HỆ THỐNG ĐÃ SẴN SÀNG`**.

## Bước 9. Gọi API bằng Postman

**🖥 MÁY THẦY**

1. Postman → **Import** → chọn `Others/postman/AICoach_Reproducibility.postman_collection.json`
   (cũng có trong repo: `docs/postman/`). **Không cần chọn environment** — địa chỉ máy chủ đã nằm sẵn trong collection.
2. Mở collection **AI Coach — Kiểm tra sau khi dựng lại**, bấm **Send** lần lượt từ 1 đến 5
   (hoặc chuột phải collection → **Run collection** → **Run**):

| # | Request | Kết quả đúng |
|---|---|---|
| 1 | Health | 200 — server và database `UP` |
| 2 | Đăng ký tài khoản mới | 201 — email tự tạo mới mỗi lần, gọi lại bao nhiêu lần cũng được |
| 3 | Đăng nhập | 200 — token tự lưu cho request 4 |
| 4 | Trang chủ (có token) | 200 |
| 5 | Trang chủ KHÔNG có token | **401** — bảo mật hoạt động đúng |

Xem thêm (không bắt buộc):
- Swagger: https://aicoach-r15.koreacentral.cloudapp.azure.com/swagger-ui.html
- Web admin: https://aicoach-r15.koreacentral.cloudapp.azure.com/admin/ (tài khoản trong `tai_khoan_admin.txt`)

---

## Xử lý sự cố

| Hiện tượng | Cách xử lý |
|---|---|
| SSH báo `Connection timed out` / `refused` sau nhiều lần gõ sai mật khẩu | Máy chủ tạm chặn IP **10 phút** khi sai 5 lần (chống dò mật khẩu). Chờ 10 phút rồi thử lại |
| `permission denied while trying to connect to the Docker daemon` | Thoát SSH (`exit`) rồi đăng nhập lại |
| Bước 3: `cd: ... No such file or directory` | Thư mục đã bị xoá trước đó — bỏ qua, chạy tiếp các dòng còn lại |
| Bước 5: `scp: ... No such file or directory` | Chưa làm bước 4 (thư mục `aicoach/backend` chưa có trên máy chủ) |
| Bước 6/7 báo `Thieu DB_PASSWORD` / `JWT_SECRET` / `API_DOMAIN` | Chưa chép `.env` ở bước 5, hoặc chép sai chỗ |
| Bước 7 dừng với `exit code: 137` hoặc `Killed` | Thiếu RAM lúc build — chạy lại đúng lệnh bước 7 |
| Bước 8 báo `api: liên tục khởi động lại` | `cd ~/aicoach/backend && docker compose logs --tail 80 api` — thường do `.env` sai |
| Bước 8 báo database lệch phiên bản Flyway | Dùng đúng `Others/database/aicoach_db.sql` (khớp tag `v1.0-final`), làm lại bước 5 → 8 |
| Bước 8 báo lỗi HTTPS | Chờ 1–2 phút cho Caddy khởi động, chạy lại lệnh bước 8 |

## Toàn bộ lệnh trên máy chủ (bước 2 → 8, để đối chiếu)

```bash
# Bước 2 — xem hệ thống đang chạy
cd ~/aicoach/backend && docker compose ps
# Bước 3 — xoá sạch
cd ~/aicoach/backend && docker compose down -v --rmi local
cd ~ && rm -rf ~/aicoach ~/aicoach_db.sql
# Bước 4 — tải lại mã nguồn
git clone --branch v1.0-final --depth 1 https://github.com/ngocthuan-tech/nt118-mobile-app-development.git ~/aicoach
# Bước 5 — (chạy scp trên MÁY THẦY, xem phía trên)
# Bước 6 — khôi phục database
cd ~/aicoach/backend && bash scripts/restore-db.sh ~/aicoach_db.sql
# Bước 7 — build và chạy
cd ~/aicoach/backend && docker compose up -d --build
# Bước 8 — kiểm tra
cd ~/aicoach/backend && bash scripts/verify.sh
```

## Ghi chú kỹ thuật

- **Không có bí mật trên GitHub:** mật khẩu database, khoá JWT, mật khẩu email chỉ nằm trong `.env` (đã `.gitignore`); repo chỉ có `backend/.env.example`.
- **Cấu trúc database** do Flyway tạo từ `backend/src/main/resources/db/migration/V*.sql`. Bản sao lưu và tag `v1.0-final` được tạo cùng lúc nên cùng phiên bản migration — `verify.sh` kiểm tra điều này.
- **Dữ liệu nền** (9 bài tập, 3 giáo án) và tài khoản quản trị đầu tiên được server tự nạp khi khởi động, kể cả khi không khôi phục bản sao lưu.
- **Chứng chỉ HTTPS** lưu ở `/var/lib/aicoach/caddy` (ngoài mã nguồn và ngoài volume Docker), nên xoá/dựng lại không phải xin lại chứng chỉ Let's Encrypt.
- Các script chạy bằng `bash scripts/<tên>.sh`, chạy lại nhiều lần được. `verify.sh` chỉ đọc, không thay đổi hệ thống.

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
5. Đăng nhập bằng `giangvien`, làm bước 1 → 9 ở trên (lần đầu chưa có `~/aicoach` nên bước 2–3 báo lỗi thư mục — bình thường).
   Tập ít nhất **2 lần** liền đều đạt thì mới quay video. Quay đúng bước 1 → 9, không thêm/bớt lệnh.
6. Quay video xong: `cd ~/aicoach/backend && bash scripts/backup-db.sh` lần cuối → thay `Others/database/aicoach_db.sql`;
   chép file `REPRODUCE.md` này vào `Others/`.
7. Từ lúc quay video tới khi có điểm: không stop VM, không sửa luật cổng 22, không đổi mật khẩu `giangvien`,
   không xoá/sửa tag, không deploy code mới lên máy chủ. Nếu bắt buộc phải sửa code: tag mới + backup mới + quay lại video.
