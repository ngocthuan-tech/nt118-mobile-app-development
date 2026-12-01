#!/usr/bin/env bash
# =============================================================================
#  AI Coach — Sao lưu database ra một file .sql
#
#  Cách chạy (trên máy ảo, trong thư mục backend):
#      bash scripts/backup-db.sh                    → ghi ra ~/aicoach_db.sql
#      bash scripts/backup-db.sh /duong/dan/file.sql
#
#  QUAN TRỌNG: file backup phải đi cùng ĐÚNG phiên bản code (tag) đang chạy.
#  Database đã chạy migration V(n) thì code dùng để dựng lại cũng phải có đủ tới V(n).
# =============================================================================
set -uo pipefail
cd "$(dirname "$0")/.." || exit 1

OUT="${1:-$HOME/aicoach_db.sql}"

if ! docker compose exec -T db pg_isready -U aicoach -d aicoach >/dev/null 2>&1; then
    echo "LỖI: container db không chạy. Chạy: docker compose up -d db" >&2
    exit 1
fi

tmp="${OUT}.tmp"
if ! docker compose exec -T db pg_dump -U aicoach -d aicoach --no-owner --no-privileges > "$tmp"; then
    rm -f "$tmp"
    echo "LỖI: pg_dump thất bại" >&2
    exit 1
fi
mv "$tmp" "$OUT"

q() { docker compose exec -T db psql -U aicoach -d aicoach -tAc "$1" 2>/dev/null | tr -d '[:space:]'; }
echo "Đã sao lưu database vào: $OUT ($(du -h "$OUT" | cut -f1))"
echo "  Phiên bản Flyway : V$(q "SELECT MAX(version::int) FROM flyway_schema_history WHERE success AND version ~ '^[0-9]+\$'")"
echo "  Tài khoản        : $(q 'SELECT COUNT(*) FROM users') (admin: $(q "SELECT COUNT(*) FROM users WHERE role='ADMIN'"))"
echo "  Buổi tập         : $(q 'SELECT COUNT(*) FROM workout_sessions')"
if git rev-parse --git-dir >/dev/null 2>&1; then
    echo "  Code đang chạy   : $(git describe --tags --always 2>/dev/null)"
fi
