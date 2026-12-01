#!/usr/bin/env bash
# =============================================================================
#  AI Coach — Kiểm tra hệ thống sau khi dựng lại (Reproducibility)
#
#  Cách chạy (trên máy ảo, trong thư mục backend):
#      bash scripts/verify.sh
#
#  Script CHỈ ĐỌC, không sửa hay xoá gì. Chạy lại bao nhiêu lần cũng được.
#  Kết quả: [ OK ] = đạt, [WARN] = cảnh báo (vẫn chạy được), [FAIL] = lỗi, kèm gợi ý cách sửa.
#  Mã thoát: 0 nếu không có lỗi, 1 nếu có ít nhất một [FAIL].
# =============================================================================
set -u

# Luôn đứng ở thư mục backend/ dù gọi script từ đâu
cd "$(dirname "$0")/.." || exit 1

# ---------- Hiển thị ----------
if [ -t 1 ]; then
    GREEN=$'\033[32m'; RED=$'\033[31m'; YELLOW=$'\033[33m'; BOLD=$'\033[1m'; RESET=$'\033[0m'
else
    GREEN=""; RED=""; YELLOW=""; BOLD=""; RESET=""
fi
PASS=0; WARN=0; FAIL=0
ok()   { PASS=$((PASS + 1)); printf '  %s[ OK ]%s %s\n' "$GREEN" "$RESET" "$1"; }
warn() { WARN=$((WARN + 1)); printf '  %s[WARN]%s %s\n' "$YELLOW" "$RESET" "$1"; [ -n "${2:-}" ] && printf '         → %s\n' "$2"; return 0; }
fail() { FAIL=$((FAIL + 1)); printf '  %s[FAIL]%s %s\n' "$RED" "$RESET" "$1"; [ -n "${2:-}" ] && printf '         → %s\n' "$2"; return 0; }
step() { printf '\n%s%s%s\n' "$BOLD" "$1" "$RESET"; }

# Đọc một biến trong .env (không "source" file để tránh lỗi với ký tự đặc biệt trong mật khẩu)
env_get() {
    grep -E "^[[:space:]]*$1=" .env 2>/dev/null | tail -n 1 | cut -d= -f2- \
        | tr -d '\r' | sed -e 's/^[[:space:]]*//' -e 's/[[:space:]]*$//' -e 's/^"\(.*\)"$/\1/' -e "s/^'\(.*\)'$/\1/"
}

# Chạy câu SQL trong container db, trả về giá trị thô
sql() {
    docker compose exec -T db psql -U aicoach -d aicoach -tAc "$1" 2>/dev/null | tr -d '[:space:]'
}

# Trạng thái container của một service: "<status> <exitCode> <health> <restartCount>"
container_state() {
    local cid
    cid=$(docker compose ps -a -q "$1" 2>/dev/null | head -n 1)
    [ -z "$cid" ] && return 1
    docker inspect -f '{{.State.Status}} {{.State.ExitCode}} {{if .State.Health}}{{.State.Health.Status}}{{else}}none{{end}} {{.RestartCount}}' "$cid" 2>/dev/null
}

# Gọi HTTPS tới tên miền. Nếu máy ảo không tự gọi được IP công khai của chính nó,
# thử lại qua 127.0.0.1 (vẫn đi qua Caddy và kiểm tra chứng chỉ thật).
# In ra: "<mã HTTP> <đường đi>" ; nội dung trả về lưu ở $BODY_FILE
BODY_FILE=$(mktemp)
trap 'rm -f "$BODY_FILE"' EXIT
https_get() {
    local path="$1" code
    code=$(curl -sS -o "$BODY_FILE" -w '%{http_code}' --max-time 15 "https://${DOMAIN}${path}" 2>/dev/null)
    if [ -n "$code" ] && [ "$code" != "000" ]; then echo "$code internet"; return; fi
    code=$(curl -sS -o "$BODY_FILE" -w '%{http_code}' --max-time 15 \
        --resolve "${DOMAIN}:443:127.0.0.1" "https://${DOMAIN}${path}" 2>/dev/null)
    echo "${code:-000} localhost"
}

echo "${BOLD}=============================================================${RESET}"
echo "${BOLD}  AI COACH — KIỂM TRA HỆ THỐNG SAU KHI DỰNG LẠI${RESET}"
echo "  Thời điểm : $(TZ=Asia/Ho_Chi_Minh date '+%H:%M:%S %d/%m/%Y') (giờ Việt Nam)"
echo "  Thư mục   : $(pwd)"
if git rev-parse --git-dir >/dev/null 2>&1; then
    echo "  Phiên bản : $(git describe --tags --always 2>/dev/null) ($(git log -1 --format='%h %cd' --date=format:'%d/%m/%Y' 2>/dev/null))"
fi
echo "${BOLD}=============================================================${RESET}"

# -----------------------------------------------------------------------------
step "[1/6] Môi trường"
# -----------------------------------------------------------------------------
if ! command -v docker >/dev/null 2>&1; then
    fail "Chưa cài Docker" "Cài Docker rồi chạy lại script"
    echo; echo "${RED}Dừng kiểm tra vì thiếu Docker.${RESET}"; exit 1
fi
if ! docker info >/dev/null 2>&1; then
    fail "User $(whoami) chưa có quyền dùng Docker" "Thoát SSH (exit) rồi đăng nhập lại; hoặc chạy: sudo usermod -aG docker $(whoami)"
    echo; echo "${RED}Dừng kiểm tra vì không gọi được Docker.${RESET}"; exit 1
fi
ok "Docker $(docker version -f '{{.Server.Version}}' 2>/dev/null), $(docker compose version --short 2>/dev/null | sed 's/^/Compose /')"

if [ ! -f docker-compose.yml ]; then
    fail "Không thấy docker-compose.yml ở $(pwd)" "Chạy script từ thư mục backend của repo"
    exit 1
fi

if [ ! -f .env ]; then
    fail "Thiếu file .env trong $(pwd)" "Chép file Others/config/.env lên máy ảo vào đúng thư mục này (xem REPRODUCE.md)"
    echo; echo "${RED}Dừng kiểm tra vì thiếu .env — các container không thể chạy đúng.${RESET}"; exit 1
fi
ok "Có file .env"

DOMAIN=$(env_get API_DOMAIN)
ADMIN_EMAIL=$(env_get ADMIN_EMAIL | tr '[:upper:]' '[:lower:]')
missing=""
for key in API_DOMAIN DB_PASSWORD JWT_SECRET; do
    [ -z "$(env_get "$key")" ] && missing="$missing $key"
done
if [ -n "$missing" ]; then
    fail "File .env thiếu giá trị:$missing" "Dùng đúng file .env trong thư mục Others/config"
else
    ok "Đủ biến bắt buộc (API_DOMAIN=$DOMAIN)"
fi
[ -z "$ADMIN_EMAIL" ] && warn "ADMIN_EMAIL trong .env đang trống" "Không có tài khoản quản trị mới cho web admin (chỉ còn admin trong dữ liệu khôi phục)"

# -----------------------------------------------------------------------------
step "[2/6] Container"
# -----------------------------------------------------------------------------
API_RUNNING=0
for svc in db api caddy; do
    state=$(container_state "$svc") || state=""
    if [ -z "$state" ]; then
        fail "$svc: chưa được tạo" "Chạy: docker compose up -d --build"
        continue
    fi
    read -r status code health restarts <<<"$state"
    case "$status" in
        running)
            if [ "$health" = "unhealthy" ]; then
                fail "$svc: đang chạy nhưng không khoẻ (unhealthy)" "Xem log: docker compose logs --tail 50 $svc"
            elif [ "$health" = "starting" ]; then
                warn "$svc: đang khởi động (healthcheck chưa xong)" "Chờ 30 giây rồi chạy lại script"
            else
                extra=""; [ "$health" = "healthy" ] && extra=", healthy"
                ok "$svc: running$extra"
            fi
            [ "$svc" = "api" ] && API_RUNNING=1
            ;;
        restarting)
            fail "$svc: liên tục khởi động lại ($restarts lần)" "Xem lỗi: docker compose logs --tail 80 $svc  (thường do sai/thiếu .env)"
            ;;
        *)
            fail "$svc: $status (exit code $code)" "Xem log: docker compose logs --tail 80 $svc ; rồi chạy: docker compose up -d"
            ;;
    esac
done

# admin-web chỉ chạy 1 lần để chép file web cho Caddy rồi tự tắt → "exited (0)" là ĐÚNG
state=$(container_state admin-web) || state=""
if [ -z "$state" ]; then
    fail "admin-web: chưa được tạo" "Chạy: docker compose up -d --build"
else
    read -r status code _ _ <<<"$state"
    if [ "$status" = "exited" ] && [ "$code" = "0" ]; then
        ok "admin-web: exited (0) — bình thường, container này chỉ chép web admin cho Caddy rồi tự tắt"
    elif [ "$status" = "running" ]; then
        warn "admin-web: đang chép file web admin" "Chờ vài giây rồi chạy lại script"
    else
        fail "admin-web: $status (exit code $code)" "Xem log: docker compose logs admin-web"
    fi
fi

# -----------------------------------------------------------------------------
step "[3/6] Backend khởi động (gọi nội bộ, chưa qua HTTPS)"
# -----------------------------------------------------------------------------
# Spring Boot trên máy ảo nhỏ cần khoảng 30–90 giây sau "docker compose up" mới nhận request.
INTERNAL_OK=0
if [ "$API_RUNNING" = "1" ]; then
    printf '  Đang chờ API trả lời (tối đa 180 giây) '
    for _ in $(seq 1 36); do
        resp=$(docker compose exec -T caddy wget -qO- -T 5 http://api:8080/api/v1/health 2>/dev/null)
        if printf '%s' "$resp" | grep -q '"database":"UP"'; then INTERNAL_OK=1; break; fi
        printf '.'; sleep 5
    done
    echo
    if [ "$INTERNAL_OK" = "1" ]; then
        ok "API trả lời /api/v1/health: server UP, database UP"
    else
        fail "API chưa trả lời sau 180 giây" "Xem: docker compose logs --tail 80 api  (tìm dòng ERROR / Flyway / Started)"
    fi
else
    fail "Bỏ qua vì container api không chạy"
fi

# -----------------------------------------------------------------------------
step "[4/6] Database"
# -----------------------------------------------------------------------------
if [ -z "$(sql 'SELECT 1')" ]; then
    fail "Không kết nối được PostgreSQL trong container db" "Xem: docker compose logs --tail 50 db"
else
    # Các bảng nghiệp vụ do Flyway tạo (V1–V7)
    TABLES="users exercises exercise_steps exercise_tips exercise_mistakes plans plan_items workout_sessions session_form_errors password_reset_codes friendships challenges challenge_members challenge_invites notifications"
    lack=""; n=0
    for t in $TABLES; do
        n=$((n + 1))
        [ "$(sql "SELECT to_regclass('public.$t') IS NOT NULL")" = "t" ] || lack="$lack $t"
    done
    if [ -z "$lack" ]; then
        ok "Đủ $n bảng nghiệp vụ"
    else
        fail "Thiếu bảng:$lack" "Flyway chưa chạy xong — xem: docker compose logs api | grep -i flyway"
    fi

    # Phiên bản Flyway trong database phải bằng migration mới nhất trong mã nguồn đang checkout
    expected=$(ls src/main/resources/db/migration/ 2>/dev/null | sed -n 's/^V\([0-9]*\)__.*\.sql$/\1/p' | sort -n | tail -n 1)
    current=$(sql "SELECT COALESCE(MAX(version::int),0) FROM flyway_schema_history WHERE success AND version ~ '^[0-9]+\$'")
    failed=$(sql "SELECT COUNT(*) FROM flyway_schema_history WHERE NOT success")
    if [ -z "$current" ]; then
        fail "Không đọc được bảng flyway_schema_history" "Xem: docker compose logs api | grep -i flyway"
    elif [ "${failed:-0}" != "0" ]; then
        fail "Flyway có $failed migration chạy lỗi" "Xem: docker compose logs api | grep -i flyway"
    elif [ -n "$expected" ] && [ "$current" != "$expected" ]; then
        fail "Database đang ở V$current nhưng mã nguồn có tới V$expected" "Database và mã nguồn lệch phiên bản — dùng đúng file backup đi kèm tag này"
    else
        ok "Flyway: đã áp dụng tới V$current, không có migration lỗi"
    fi

    ex=$(sql "SELECT COUNT(*) FROM exercises"); pl=$(sql "SELECT COUNT(*) FROM plans")
    if [ "${ex:-0}" -ge 9 ] 2>/dev/null && [ "${pl:-0}" -ge 3 ] 2>/dev/null; then
        ok "Dữ liệu nền: $ex bài tập, $pl giáo án"
    else
        fail "Dữ liệu nền chưa đủ: ${ex:-0} bài tập, ${pl:-0} giáo án (cần ≥ 9 và ≥ 3)" "API nạp dữ liệu nền khi khởi động — chờ API chạy xong rồi chạy lại script"
    fi

    admins=$(sql "SELECT COUNT(*) FROM users WHERE role = 'ADMIN'")
    if [ "${admins:-0}" -ge 1 ] 2>/dev/null; then
        if [ -n "$ADMIN_EMAIL" ] && [ "$(sql "SELECT COUNT(*) FROM users WHERE role='ADMIN' AND lower(email)='$ADMIN_EMAIL'")" != "1" ]; then
            warn "Có $admins tài khoản ADMIN nhưng không có $ADMIN_EMAIL" "Đăng nhập web admin bằng tài khoản admin trong file Others/tai_khoan_admin.txt"
        else
            ok "Có $admins tài khoản quản trị (ADMIN) cho web admin"
        fi
    else
        fail "Chưa có tài khoản ADMIN — không đăng nhập được web admin" "Kiểm tra ADMIN_EMAIL / ADMIN_PASSWORD trong .env rồi chạy: docker compose up -d api"
    fi

    users=$(sql "SELECT COUNT(*) FROM users"); sessions=$(sql "SELECT COUNT(*) FROM workout_sessions")
    ok "Dữ liệu người dùng: ${users:-0} tài khoản, ${sessions:-0} buổi tập"
fi

# -----------------------------------------------------------------------------
step "[5/6] Truy cập qua HTTPS (đúng đường app Android và web admin đi)"
# -----------------------------------------------------------------------------
if [ -z "${DOMAIN:-}" ]; then
    fail "Bỏ qua vì .env không có API_DOMAIN"
else
    # Caddy có thể cần 1–2 phút để lấy chứng chỉ HTTPS ở lần chạy đầu
    printf '  Đang gọi https://%s/api/v1/health (tối đa 120 giây) ' "$DOMAIN"
    result=""
    for _ in $(seq 1 24); do
        result=$(https_get /api/v1/health)
        if [ "${result%% *}" = "200" ] && grep -q '"database":"UP"' "$BODY_FILE"; then break; fi
        printf '.'; sleep 5
    done
    echo
    code=${result%% *}; via=${result##* }
    note=""; [ "$via" = "localhost" ] && note=" (máy ảo kiểm tra qua 127.0.0.1)"
    if [ "$code" = "200" ] && grep -q '"database":"UP"' "$BODY_FILE"; then
        ok "HTTPS + chứng chỉ hợp lệ: /api/v1/health → 200, database UP$note"
    elif [ "$code" = "000" ]; then
        fail "Không gọi được HTTPS (lỗi kết nối hoặc chứng chỉ chưa có)" "Xem: docker compose logs --tail 50 caddy ; chờ 1–2 phút rồi chạy lại script"
    else
        fail "/api/v1/health trả về HTTP $code$note" "Xem: docker compose logs --tail 50 caddy api"
    fi

    if [ "$code" != "000" ]; then
        r=$(https_get /admin/)
        if [ "${r%% *}" = "200" ] && grep -qi '<div id="root"' "$BODY_FILE"; then
            ok "Web admin: https://$DOMAIN/admin/ → 200"
        else
            fail "Web admin trả về HTTP ${r%% *}" "Xem: docker compose logs admin-web caddy"
        fi

        r=$(https_get /swagger-ui/index.html)
        if [ "${r%% *}" = "200" ]; then ok "Swagger: https://$DOMAIN/swagger-ui.html → 200"
        else warn "Swagger trả về HTTP ${r%% *}" "Không ảnh hưởng app; xem: docker compose logs api"; fi

        # Bảo mật: gọi API cần đăng nhập mà không có token phải bị từ chối
        r=$(https_get /api/v1/home)
        if [ "${r%% *}" = "401" ]; then ok "Bảo mật JWT: gọi /api/v1/home không có token → 401 (đúng)"
        else fail "Gọi /api/v1/home không có token trả về HTTP ${r%% *} (mong đợi 401)"; fi
    fi
fi

# -----------------------------------------------------------------------------
step "[6/6] An toàn và tài nguyên máy ảo"
# -----------------------------------------------------------------------------
# "docker port" chỉ liệt kê cổng THẬT SỰ được mở ra máy chủ (dạng 5432/tcp -> 0.0.0.0:5432).
# Cổng chỉ "expose" nội bộ trong mạng Docker (5432/tcp, không có ->) thì không hiện → đúng thiết kế.
db_cid=$(docker compose ps -q db 2>/dev/null | head -n 1)
db_pub=""
[ -n "$db_cid" ] && db_pub=$(docker port "$db_cid" 2>/dev/null | grep -E '^5432/' || true)
if [ -n "$db_pub" ]; then
    warn "Cổng PostgreSQL đang mở ra ngoài máy chủ: $db_pub" "Theo thiết kế chỉ api được nói chuyện với db"
else
    ok "Database không mở cổng ra Internet (chỉ container api truy cập được)"
fi

free_gb=$(df -BG --output=avail . 2>/dev/null | tail -n 1 | tr -dc '0-9')
if [ -z "$free_gb" ]; then
    warn "Không đọc được dung lượng ổ đĩa"
elif [ "$free_gb" -lt 2 ]; then
    fail "Ổ đĩa chỉ còn ${free_gb} GB" "Dọn bộ nhớ đệm build: docker builder prune -f"
elif [ "$free_gb" -lt 5 ]; then
    warn "Ổ đĩa còn ${free_gb} GB (nên ≥ 5 GB để build lại)" "Dọn bộ nhớ đệm build: docker builder prune -f"
else
    ok "Ổ đĩa còn ${free_gb} GB"
fi

mem=$(free -m 2>/dev/null | awk '/^Mem:/ {print $7}')
[ -n "$mem" ] && ok "RAM còn trống khoảng ${mem} MB"

# -----------------------------------------------------------------------------
echo
echo "${BOLD}=============================================================${RESET}"
printf '  KẾT QUẢ: %s%d đạt%s, %s%d cảnh báo%s, %s%d lỗi%s\n' \
    "$GREEN" "$PASS" "$RESET" "$YELLOW" "$WARN" "$RESET" "$RED" "$FAIL" "$RESET"
if [ "$FAIL" -eq 0 ]; then
    echo "  ${GREEN}${BOLD}==> HỆ THỐNG ĐÃ SẴN SÀNG${RESET}"
    if [ -n "${DOMAIN:-}" ]; then
        echo "      API        : https://$DOMAIN/api/v1/"
        echo "      Swagger    : https://$DOMAIN/swagger-ui.html"
        echo "      Web admin  : https://$DOMAIN/admin/"
        echo "      Tiếp theo  : mở Swagger hoặc web admin trên trình duyệt để kiểm tra"
    fi
    echo "${BOLD}=============================================================${RESET}"
    exit 0
else
    echo "  ${RED}${BOLD}==> CÒN LỖI — xem các dòng [FAIL] và gợi ý → ở trên${RESET}"
    echo "${BOLD}=============================================================${RESET}"
    exit 1
fi
