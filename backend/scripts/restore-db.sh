#!/usr/bin/env bash
# =============================================================================
#  AI Coach — Khôi phục database từ file backup (.sql)
#
#  Cách chạy (trên máy ảo, trong thư mục backend):
#      bash scripts/restore-db.sh ~/aicoach_db.sql
#  rồi:
#      docker compose up -d --build
#
#  Script XOÁ database aicoach hiện tại (nếu có) rồi nạp lại từ file backup.
#  Chạy lại bao nhiêu lần cũng được: dù database đang trống, đang có dữ liệu cũ,
#  hay container db chưa chạy, kết quả cuối cùng đều giống nhau.
# =============================================================================
set -uo pipefail
cd "$(dirname "$0")/.." || exit 1

FILE="${1:-}"
die() { echo "LỖI: $1" >&2; [ -n "${2:-}" ] && echo "  → $2" >&2; exit 1; }

[ -n "$FILE" ] || die "Chưa chỉ định file backup" "bash scripts/restore-db.sh ~/aicoach_db.sql"
[ -s "$FILE" ] || die "Không thấy file backup hoặc file rỗng: $FILE" "Chép Others/database/aicoach_db.sql lên máy ảo bằng scp (xem REPRODUCE.md)"
grep -q "PostgreSQL database dump" "$FILE" || die "File $FILE không phải bản sao lưu PostgreSQL (pg_dump)"
[ -f .env ] || die "Thiếu file .env trong $(pwd)" "Chép Others/config/.env lên máy ảo vào thư mục này trước"

echo "[1/4] Khởi động database..."
docker compose up -d db >/dev/null 2>&1 || die "Không khởi động được container db" "Xem: docker compose logs db"
for _ in $(seq 1 60); do
    docker compose exec -T db pg_isready -U aicoach -d postgres >/dev/null 2>&1 && break
    sleep 2
done
docker compose exec -T db pg_isready -U aicoach -d postgres >/dev/null 2>&1 \
    || die "Database chưa sẵn sàng sau 120 giây" "Xem: docker compose logs db"

echo "[2/4] Tạm dừng API (nếu đang chạy) để không ai ghi vào database lúc khôi phục..."
docker compose stop api >/dev/null 2>&1 || true

echo "[3/4] Xoá database cũ và tạo lại database trống..."
docker compose exec -T db psql -U aicoach -d postgres -v ON_ERROR_STOP=1 -q \
    -c "SET client_min_messages TO warning;" \
    -c "DROP DATABASE IF EXISTS aicoach WITH (FORCE);" \
    -c "CREATE DATABASE aicoach OWNER aicoach;" \
    || die "Không tạo lại được database"

echo "[4/4] Nạp dữ liệu từ $FILE ..."
docker compose exec -T db psql -U aicoach -d aicoach -v ON_ERROR_STOP=1 -q < "$FILE" >/dev/null \
    || die "Nạp file backup bị lỗi (xem thông báo phía trên)"

q() { docker compose exec -T db psql -U aicoach -d aicoach -tAc "$1" 2>/dev/null | tr -d '[:space:]'; }
echo
echo "Khôi phục xong:"
echo "  Phiên bản Flyway : V$(q "SELECT MAX(version::int) FROM flyway_schema_history WHERE success AND version ~ '^[0-9]+\$'")"
echo "  Tài khoản        : $(q 'SELECT COUNT(*) FROM users') (admin: $(q "SELECT COUNT(*) FROM users WHERE role='ADMIN'"))"
echo "  Buổi tập         : $(q 'SELECT COUNT(*) FROM workout_sessions')"
echo
echo "Bước tiếp theo:  docker compose up -d --build"
