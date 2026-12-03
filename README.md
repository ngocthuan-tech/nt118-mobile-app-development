# AI Coach — Huấn luyện viên thể dục tại nhà với AI

[![Android CI](https://github.com/ngocthuan-tech/nt118-mobile-app-development/actions/workflows/android-ci.yml/badge.svg)](https://github.com/ngocthuan-tech/nt118-mobile-app-development/actions/workflows/android-ci.yml)
[![Backend CI](https://github.com/ngocthuan-tech/nt118-mobile-app-development/actions/workflows/backend-ci.yml/badge.svg)](https://github.com/ngocthuan-tech/nt118-mobile-app-development/actions/workflows/backend-ci.yml)
[![Admin Web CI](https://github.com/ngocthuan-tech/nt118-mobile-app-development/actions/workflows/admin-web-ci.yml/badge.svg)](https://github.com/ngocthuan-tech/nt118-mobile-app-development/actions/workflows/admin-web-ci.yml)

> **🔁 Giảng viên dựng lại hệ thống (Reproducibility):** làm theo [**REPRODUCE.md**](REPRODUCE.md) — từng bước copy–dán lệnh, khớp với video hướng dẫn. Bản nộp cuối kỳ là tag **`v1.0-final`**.

AI Coach là ứng dụng Android giúp người dùng **tập thể dục tại nhà không cần huấn luyện viên**: camera điện thoại + ML Kit Pose Detection nhận diện khung xương theo thời gian thực để **tự đếm số lần tập, phát hiện sai tư thế và nhắc sửa bằng giọng nói tiếng Việt**. Đi kèm là giáo án cá nhân hoá, lịch sử và thống kê, danh hiệu theo XP, thử thách với bạn bè, bảng xếp hạng và một trang web quản trị.

## Thông tin đồ án

| | |
|---|---|
| Môn học | NT118 — Phát triển ứng dụng trên thiết bị di động |
| Giảng viên hướng dẫn | Thái Huy Tân |
| Nhóm | Nhóm 8 |
| Thành viên | Nguyễn Ngọc Thuận — 24521742 (Trưởng nhóm) · Hoàng Công Thọ — 24521717 · Trương Đức Thịnh — 24521708 |
| Bản nộp | Nhánh `main`, tag [`v1.0-final`](https://github.com/ngocthuan-tech/nt118-mobile-app-development/tree/v1.0-final) |

**Đường dẫn nhanh**

| | |
|---|---|
| API (Swagger) | https://aicoach-r15.koreacentral.cloudapp.azure.com/swagger-ui.html |
| Web admin | https://aicoach-r15.koreacentral.cloudapp.azure.com/admin/ |
| Base URL của app | `https://aicoach-r15.koreacentral.cloudapp.azure.com/api/v1/` |
| Thiết kế Figma (55 màn) | [`docs/MAN_HINH.md`](docs/MAN_HINH.md) · ảnh trong [`docs/figma/`](docs/figma/) |

---

## Tính năng chính

### 1. Tập luyện với AI (camera)
- **9 bài tập** có luật chấm riêng: Squat, Hít đất, Plank, Lunge, Cầu mông, Chống ghế, Bật nhảy, Nâng gối, Chạm chân.
- **Kiểm tra sẵn sàng trước khi tập:** đủ người trong khung hình, đủ ánh sáng, đúng hướng đứng (chính diện / nghiêng tuỳ bài). Đạt cả ba mới tự đếm ngược và bắt đầu.
- **Đếm rep tự động** bằng máy trạng thái có vùng trễ (chống đếm khống khi rung lắc); Plank tính theo giây giữ đúng tư thế.
- **Phát hiện 13 lỗi tư thế** (chưa xuống đủ sâu, gối chụm, võng hông, nhô mông, ngả người…), vẽ khung xương đè lên hình camera.
- **Huấn luyện viên giọng nói tiếng Việt** (Android TextToSpeech, chạy offline): đếm số, nhắc sửa lỗi, báo nghỉ giữa hiệp.
- Màn kết quả: số rep đúng/sai, tỉ lệ chuẩn, lỗi hay gặp, XP nhận được; chia sẻ thành tích.
- **Toàn bộ xử lý hình ảnh chạy trên máy** — không gửi hình hay video lên server.

### 2. Cá nhân hoá
- Khảo sát lần đầu (mục tiêu, cơ thể, lịch tập) → gợi ý giáo án: *Đốt mỡ toàn thân – 4 tuần*, *Sức mạnh cơ bản – 4 tuần*, *Bụng săn chắc – 2 tuần*.
- Trang chủ trong một lần gọi API: **Bài tập hôm nay** theo giáo án và **Chuỗi 7 ngày**.
- Thư viện bài tập có lọc theo nhóm cơ / độ khó, tìm kiếm không dấu, trang chi tiết từng bài (các bước, mẹo, lỗi thường gặp).

### 3. Tiến độ và danh hiệu
- Lịch sử buổi tập, lịch tháng, biểu đồ thống kê (MPAndroidChart), chi tiết từng buổi.
- **Streak** (số ngày tập liên tiếp theo giờ Việt Nam) và **XP = 2 × rep đúng + 1 × rep sai** — luật tính nằm ở server, app chỉ hiển thị.
- **6 hạng danh hiệu** theo XP tích luỹ: Novice → Intermediate → Advanced → Expert → Master → Grandmaster; huy hiệu theo tổng rep, streak và XP riêng từng bài.

### 4. Cộng đồng
- Tạo **thử thách** (3/7/14/30 ngày, mục tiêu 10–1000 lần/ngày), mời bạn bè hoặc mời bằng email, tham gia bằng **mã mời 6 ký tự**.
- Hoàn thành thử thách được **thưởng 100 XP** — mỗi người chỉ được thưởng một lần, kể cả khi gửi trùng yêu cầu đồng thời (khoá bằng câu `UPDATE … WHERE rewarded_at IS NULL`).
- **Bảng xếp hạng** Bạn bè / Toàn quốc, luôn kèm hạng của chính mình.
- **Thông báo** trong app (lời mời có nút Tham gia / Từ chối) và **nhắc tập hằng ngày** bằng WorkManager (vẫn nhắc khi đã tắt app hoặc khởi động lại máy).

### 5. Tài khoản và bảo mật
- Đăng ký, đăng nhập (JWT), **quên mật khẩu bằng mã 6 số gửi qua email** (hiệu lực 10 phút, sai 5 lần khoá mã).
- Sửa hồ sơ, đổi mật khẩu — **đổi mật khẩu sẽ đăng xuất mọi thiết bị khác**; tài khoản bị admin khoá mất hiệu lực token ngay.

### 6. Web admin
React + Ant Design, chỉ tài khoản `ADMIN`: tổng quan thống kê 7–90 ngày (người dùng, buổi tập theo ngày, bài phổ biến, lỗi tư thế AI hay gặp), quản lý người dùng (tìm, xem chi tiết, khoá/mở), sửa bài tập và giáo án (app thấy thay đổi ngay). Chi tiết: [`docs/WEB_ADMIN.md`](docs/WEB_ADMIN.md).

---

## Kiến trúc hệ thống

```mermaid
flowchart LR
    subgraph Phone["📱 App Android (Java)"]
        UI["Fragment<br/>(Single Activity + Navigation)"] --> VM[ViewModel]
        VM --> Repo[Repository]
        Repo --> Retrofit["Retrofit + OkHttp<br/>AuthInterceptor (JWT)"]
        Cam["CameraX"] --> MLKit["ML Kit<br/>Pose Detection"] --> Engine["WorkoutEngine<br/>RepCounter · ExerciseRules"]
        Engine --> VM
    end

    subgraph Azure["☁️ Azure VM — Docker Compose"]
        Caddy["Caddy<br/>HTTPS Let's Encrypt"]
        API["Spring Boot 3 API<br/>controller → service → repository"]
        Admin["Web admin<br/>(file tĩnh React)"]
        DB[("PostgreSQL 16<br/>Flyway V1–V8")]
        Caddy -->|"/api/*"| API
        Caddy -->|"/admin/*"| Admin
        API --> DB
    end

    Retrofit -->|"HTTPS 443"| Caddy
    Browser["🖥 Trình duyệt admin"] -->|HTTPS| Caddy
```

**Luồng một buổi tập AI**

```
CameraX (khung hình) → ML Kit Pose (33 điểm khớp) → PoseFrame
   → ReadinessEvaluator   kiểm tra khung hình / ánh sáng / hướng đứng
   → WorkoutEngine        ExerciseRule của bài (Strategy pattern) tính góc khớp
        ├─ RepCounter     máy trạng thái có vùng trễ → +1 rep đúng / sai
        └─ FormIssue      lỗi tư thế → PoseOverlayView (vẽ) + VoiceCoach (đọc)
   → WorkoutSummary       → POST /api/v1/sessions → server tính streak, XP, thưởng thử thách
```

Lõi AI (`pose/`) là Java thuần, không phụ thuộc Android → kiểm thử được bằng unit test không cần điện thoại.

---

## Công nghệ

| Phần | Công nghệ |
|---|---|
| App Android | Java 11, XML View + Material 3, ViewBinding · minSdk 24, targetSdk 35 |
| Kiến trúc app | MVVM (Fragment → ViewModel → Repository), Single Activity + Navigation Component (Safe Args) |
| Gọi API | Retrofit 2.11 + OkHttp — mỗi nhóm API một interface trong `data/remote/api/` (không gọi API trực tiếp trong màn hình) |
| AI | CameraX 1.4 + ML Kit Pose Detection (chạy trên máy) · TextToSpeech tiếng Việt |
| Thư viện khác | Glide, MPAndroidChart, WorkManager, SplashScreen API |
| Backend | Spring Boot 3.3 (Java 17), Spring Security + JWT, Spring Data JPA, Flyway, Swagger (springdoc) |
| Database | PostgreSQL 16 — 15 bảng, 8 migration |
| Web admin | React 18 + Vite + TypeScript + Ant Design 5 + Recharts, test bằng Vitest |
| Hạ tầng | Azure VM (Ubuntu, Korea Central), Docker Compose, Caddy (HTTPS tự động) |
| CI | GitHub Actions: Android CI · Backend CI · Admin Web CI |
| Thiết kế | Figma (55 màn) |

---

## Cấu trúc thư mục

```
nt118-mobile-app-development/
├── app/                     App Android
├── backend/                 REST API Spring Boot + docker-compose + script vận hành
├── admin-web/               Web quản trị React
├── docs/                    Tài liệu: màn hình, database, API, kiểm thử, quy trình Git
├── .github/workflows/       3 pipeline CI
├── REPRODUCE.md             Hướng dẫn dựng lại hệ thống cho giảng viên
└── README.md
```

```
app/src/main/java/com/aicoach
├── common/          Resource<T>, BaseFragment, ErrorMapper — dùng chung mọi màn
├── data/model/      User, Exercise, Plan, WorkoutSession, HomeData, Challenge
├── data/remote/     ApiClient, AuthInterceptor, ApiResponse, api/*Api (7 interface), dto/
├── data/local/      TokenManager, SessionEvents, SettingsPrefs
├── data/repository/ Repository cho từng nhóm chức năng
├── domain/          AchievementRules (hạng), BadgeRules (huy hiệu)
├── pose/            Lõi AI: PoseCamera, PoseOverlayView, ReadinessEvaluator, ExerciseRules, RepCounter, WorkoutEngine
├── reminder/        Nhắc tập hằng ngày (WorkManager)
├── util/            ValidationUtils, ResetCodePolicy…
└── ui/
    ├── auth/        Onboarding, đăng nhập/đăng ký, quên mật khẩu, khảo sát, tạo giáo án
    ├── home/        Trang chủ
    ├── exercise/    Thư viện + chi tiết bài tập
    ├── plan/        Giáo án
    ├── workout/     Camera, kiểm tra sẵn sàng, đếm ngược, tập trực tiếp, nghỉ, kết quả, giọng nói
    ├── history/     Lịch sử, lịch tháng, thống kê, chi tiết buổi
    ├── challenge/   Thử thách, bảng xếp hạng, mời bạn
    └── profile/     Hồ sơ, danh hiệu/huy hiệu, thông báo, cài đặt giọng nói, đổi mật khẩu
```

Backend chia theo module: `auth`, `user`, `home`, `exercise`, `plan`, `session`, `progress`, `social`, `admin`, `security`, `common` — xem [`backend/README.md`](backend/README.md).

---

## Chạy project

### App Android
1. Android Studio → **File → New → Project from Version Control** → dán link repo này.
2. Chọn nhánh **`main`** (hoặc checkout tag `v1.0-final`).
3. **Sync Now** → **Run** trên **điện thoại thật** (cần camera để tập AI; máy ảo chỉ xem được các màn khác).
4. App gọi thẳng backend trên Azure qua `BuildConfig.BASE_URL` — không cần file cấu hình. Đăng ký tài khoản mới để dùng.

File APK build sẵn: tab **Actions → Android CI** → bản chạy mới nhất → artifact `ai-coach-debug-apk`.

### Backend (chạy thử trên máy cá nhân)
```bash
cd backend
cp .env.example .env     # điền DB_PASSWORD, JWT_SECRET, ADMIN_EMAIL, ADMIN_PASSWORD; SEED_DEMO=true để có dữ liệu mẫu
docker compose up -d --build
```
Khi `SEED_DEMO=true` có tài khoản demo `demo@aicoach.vn` / `Demo1234`. **Máy chủ thật để `SEED_DEMO=false`** — chỉ giữ dữ liệu người dùng thật.

### Web admin (chế độ phát triển)
```bash
cd admin-web && npm install && npm run dev   # http://localhost:5173/admin/
```

### Dựng lại toàn bộ hệ thống trên máy chủ
Xem [**REPRODUCE.md**](REPRODUCE.md): SSH → xoá sạch → clone tag `v1.0-final` → khôi phục database → `docker compose up -d --build` → `scripts/verify.sh` báo **HỆ THỐNG ĐÃ SẴN SÀNG**.

---

## API và Database

- **API:** chuẩn REST, mọi response dạng `{ "success", "message", "data" }`, xác thực bằng `Authorization: Bearer <token>`. Danh sách đầy đủ ở [`backend/README.md`](backend/README.md#danh-sách-api) và trên [Swagger](https://aicoach-r15.koreacentral.cloudapp.azure.com/swagger-ui.html).
- **Database:** PostgreSQL 16, 15 bảng thuộc 5 nhóm (người dùng, bài tập, giáo án, buổi tập, cộng đồng). Cấu trúc do **Flyway** tạo từ `backend/src/main/resources/db/migration/V1…V8`, Hibernate ở chế độ `validate`. Sơ đồ quan hệ: [`docs/DATABASE.md`](docs/DATABASE.md).

## Kiểm thử và CI

| Phần | Kiểm thử | Pipeline |
|---|---|---|
| App Android | 83 unit test (luật đếm rep, kiểm tra sẵn sàng, luật hạng/huy hiệu, validate form…) | **Android CI** — build APK + chạy unit test |
| Backend | 49 test tích hợp chạy trên PostgreSQL thật (auth, phiên đăng nhập, streak/XP, thử thách, thưởng XP, quyền admin) | **Backend CI** — `mvn verify` + build Docker image |
| Web admin | Unit test Vitest | **Admin Web CI** — test, kiểm tra TypeScript, build Docker, kiểm tra Caddyfile và `docker-compose.yml` |

Mỗi Pull Request phải qua CI (dấu xanh) mới được merge. Biên bản kiểm thử thủ công nằm trong [`docs/`](docs/).

## Bảo mật

- Mật khẩu băm **BCrypt**; đăng nhập sai trả một câu lỗi chung để không lộ email đã đăng ký.
- **JWT HS256**, khoá ký và mọi mật khẩu chỉ nằm trong `.env` trên server (đã `.gitignore`) — repo chỉ có `.env.example`.
- Phiên đăng nhập có số phiên bản: đổi / đặt lại mật khẩu hay bị khoá tài khoản thì token cũ hết hiệu lực ngay.
- Quyền admin kiểm tra ở server theo cột `users.role` mỗi request (không tin dữ liệu trong token).
- Database chỉ nằm trong mạng nội bộ Docker, không mở cổng ra Internet; HTTPS bằng chứng chỉ Let's Encrypt.

## Quy trình Git

```
main        ← bản nộp / demo, chỉ merge từ develop — tag v1.0-final là bản cuối kỳ
develop     ← bản tích hợp của cả nhóm, merge qua Pull Request
feature/*   ← mỗi chức năng một nhánh, mở PR vào develop
fix/*       ← sửa lỗi
```

Chi tiết: [`docs/QUY_TRINH_GIT.md`](docs/QUY_TRINH_GIT.md).

## Tài liệu

| Tài liệu | Nội dung |
|---|---|
| [`REPRODUCE.md`](REPRODUCE.md) | Dựng lại hệ thống từ đầu trên máy chủ |
| [`backend/README.md`](backend/README.md) | Kiến trúc backend, danh sách API, triển khai |
| [`admin-web/README.md`](admin-web/README.md) · [`docs/WEB_ADMIN.md`](docs/WEB_ADMIN.md) | Web quản trị |
| [`docs/MAN_HINH.md`](docs/MAN_HINH.md) | 55 màn hình theo Figma và màn code tương ứng |
| [`docs/DATABASE.md`](docs/DATABASE.md) | Thiết kế database |
| [`docs/ACHIEVEMENT_API.md`](docs/ACHIEVEMENT_API.md) · [`docs/ACHIEVEMENT_ART.md`](docs/ACHIEVEMENT_ART.md) | XP, danh hiệu, huy hiệu |
| [`docs/ICONS.md`](docs/ICONS.md) | Bộ icon dùng chung |
| [`docs/QUY_TRINH_GIT.md`](docs/QUY_TRINH_GIT.md) | Quy trình làm việc với Git |

## Giấy phép

Phát hành theo giấy phép [Apache 2.0](LICENSE). Đồ án phục vụ mục đích học tập.
