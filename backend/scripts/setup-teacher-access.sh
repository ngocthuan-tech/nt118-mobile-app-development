#!/usr/bin/env bash
# =============================================================================
#  AI Coach — Chuẩn bị máy ảo cho giảng viên kiểm tra (CHẠY 1 LẦN, bởi nhóm)
#
#  Cách chạy (đăng nhập máy ảo bằng azureuser, trong thư mục backend):
#      sudo bash scripts/setup-teacher-access.sh
#
#  Script làm:
#   1. Tạo user "giangvien" (quyền sudo + docker), đăng nhập SSH bằng MẬT KHẨU.
#      Chỉ riêng user này được dùng mật khẩu; azureuser vẫn chỉ đăng nhập bằng key.
#   2. Cài fail2ban: gõ sai mật khẩu 5 lần trong 10 phút → chặn IP đó 10 phút.
#   3. Tạo swap 2 GB (nếu chưa có) để build Maven/Node không tràn RAM.
#   4. Khoá phiên bản Docker (apt-mark hold) để Ubuntu không tự nâng cấp giữa chừng.
#   5. Tạo thư mục lưu chứng chỉ HTTPS của Caddy: /var/lib/aicoach/caddy
#
#  Chạy lại nhiều lần được. Mật khẩu chỉ tạo MỚI ở lần đầu hoặc khi thêm --reset-password.
#  Việc KHÔNG làm được bằng script: mở cổng 22 cho mọi IP trong Azure Portal (Networking).
# =============================================================================
set -uo pipefail

TEACHER="giangvien"
RESET_PASSWORD=0
[ "${1:-}" = "--reset-password" ] && RESET_PASSWORD=1

say()  { printf '\n\033[1m%s\033[0m\n' "$1"; }
ok()   { printf '  [ OK ] %s\n' "$1"; }
warn() { printf '  [WARN] %s\n' "$1"; }
die()  { printf '  [FAIL] %s\n' "$1" >&2; exit 1; }

[ "$(id -u)" -eq 0 ] || die "Cần chạy bằng sudo:  sudo bash scripts/setup-teacher-access.sh"
command -v docker >/dev/null 2>&1 || die "Máy ảo chưa cài Docker"
getent group docker >/dev/null || die "Chưa có nhóm docker"

# -----------------------------------------------------------------------------
say "[1/5] Tài khoản $TEACHER"
# -----------------------------------------------------------------------------
PASSWORD=""
if id "$TEACHER" >/dev/null 2>&1; then
    ok "User $TEACHER đã có"
    [ "$RESET_PASSWORD" = "1" ] && PASSWORD="new"
else
    useradd --create-home --shell /bin/bash "$TEACHER" || die "Không tạo được user $TEACHER"
    ok "Đã tạo user $TEACHER"
    PASSWORD="new"
fi
if [ "$PASSWORD" = "new" ]; then
    # 20 ký tự chữ + số, bỏ các ký tự dễ nhầm (0 O 1 l I)
    PASSWORD=$(tr -dc 'A-HJ-NP-Za-km-z2-9' </dev/urandom | head -c 20)
    echo "$TEACHER:$PASSWORD" | chpasswd || die "Không đặt được mật khẩu"
    ok "Đã đặt mật khẩu mới: $PASSWORD   ← LƯU LẠI NGAY (cũng được in lại ở cuối)"
else
    ok "Giữ nguyên mật khẩu cũ (muốn đổi: thêm --reset-password)"
fi
usermod -aG sudo,docker "$TEACHER" && ok "$TEACHER thuộc nhóm sudo và docker"

# -----------------------------------------------------------------------------
say "[2/5] SSH: cho riêng $TEACHER đăng nhập bằng mật khẩu"
# -----------------------------------------------------------------------------
SSHD_CONF=/etc/ssh/sshd_config
[ -f "$SSHD_CONF" ] || die "Không thấy $SSHD_CONF"
command -v sshd >/dev/null 2>&1 || export PATH="$PATH:/usr/sbin"
BEGIN="# >>> aicoach: giang vien dang nhap bang mat khau >>>"
END="# <<< aicoach <<<"
cp -p "$SSHD_CONF" "$SSHD_CONF.bak-aicoach"
# Xoá khối cũ (nếu chạy lại) rồi ghi khối mới ở CUỐI file chính.
# Phải đặt ở cuối file chính (không đặt trong sshd_config.d/) vì "Match" có hiệu lực tới hết file.
sed -i "/^$BEGIN\$/,/^$END\$/d" "$SSHD_CONF"
cat >>"$SSHD_CONF" <<EOF
$BEGIN
Match User $TEACHER
    PasswordAuthentication yes
$END
EOF
if ! sshd -t 2>/tmp/sshd-check.log; then
    cp -p "$SSHD_CONF.bak-aicoach" "$SSHD_CONF"
    cat /tmp/sshd-check.log >&2
    die "Cấu hình SSH lỗi → đã khôi phục file cũ, SSH không bị ảnh hưởng"
fi
eff_teacher=$(sshd -T -C "user=$TEACHER,host=check,addr=203.0.113.1" 2>/dev/null | awk '/^passwordauthentication /{print $2}')
eff_azure=$(sshd -T -C "user=azureuser,host=check,addr=203.0.113.1" 2>/dev/null | awk '/^passwordauthentication /{print $2}')
if [ "$eff_teacher" != "yes" ]; then
    cp -p "$SSHD_CONF.bak-aicoach" "$SSHD_CONF"
    die "Kiểm tra thử: $TEACHER vẫn chưa được dùng mật khẩu → đã khôi phục file cũ"
fi
systemctl reload ssh 2>/dev/null || systemctl reload sshd 2>/dev/null || systemctl restart ssh \
    || die "Không nạp lại được dịch vụ SSH"
ok "$TEACHER: đăng nhập bằng mật khẩu = $eff_teacher"
ok "azureuser: đăng nhập bằng mật khẩu = ${eff_azure:-?} (chỉ dùng key)"

# -----------------------------------------------------------------------------
say "[3/5] fail2ban (chống dò mật khẩu)"
# -----------------------------------------------------------------------------
if ! command -v fail2ban-client >/dev/null 2>&1; then
    DEBIAN_FRONTEND=noninteractive apt-get update -qq >/dev/null 2>&1
    DEBIAN_FRONTEND=noninteractive apt-get install -y -qq fail2ban >/dev/null 2>&1 \
        || warn "Không cài được fail2ban (không ảnh hưởng việc giảng viên đăng nhập)"
fi
if command -v fail2ban-client >/dev/null 2>&1; then
    mkdir -p /etc/fail2ban/jail.d
    cat >/etc/fail2ban/jail.d/aicoach.local <<'EOF'
# AI Coach: gõ sai mật khẩu SSH 5 lần trong 10 phút → chặn IP đó 10 phút (tự mở lại)
[sshd]
enabled  = true
maxretry = 5
findtime = 10m
bantime  = 10m
EOF
    systemctl enable fail2ban >/dev/null 2>&1
    systemctl restart fail2ban >/dev/null 2>&1
    sleep 2
    if systemctl is-active --quiet fail2ban; then
        ok "fail2ban đang chạy (sai 5 lần → chặn 10 phút)"
    else
        warn "fail2ban không khởi động được — xem: sudo journalctl -u fail2ban -n 30"
    fi
fi

# -----------------------------------------------------------------------------
say "[4/5] Swap và khoá phiên bản Docker"
# -----------------------------------------------------------------------------
if swapon --show --noheadings | grep -q .; then
    ok "Đã có swap: $(swapon --show --noheadings --bytes | awk '{s+=$3} END {printf "%.1f GB", s/1073741824}')"
else
    if { fallocate -l 2G /swapfile 2>/dev/null || dd if=/dev/zero of=/swapfile bs=1M count=2048 status=none; } \
        && chmod 600 /swapfile && mkswap /swapfile >/dev/null && swapon /swapfile; then
        grep -q '^/swapfile ' /etc/fstab || echo '/swapfile none swap sw 0 0' >>/etc/fstab
        sysctl -q vm.swappiness=10
        echo 'vm.swappiness=10' >/etc/sysctl.d/99-aicoach-swap.conf
        ok "Đã tạo swap 2 GB (/swapfile)"
    else
        warn "Không tạo được swap"
    fi
fi
held=""
for p in docker-ce docker-ce-cli containerd.io docker-compose-plugin docker-buildx-plugin docker.io docker-compose-v2; do
    if dpkg -s "$p" >/dev/null 2>&1; then apt-mark hold "$p" >/dev/null && held="$held $p"; fi
done
[ -n "$held" ] && ok "Đã khoá phiên bản:$held" || warn "Không tìm thấy gói Docker để khoá phiên bản"

# -----------------------------------------------------------------------------
say "[5/5] Thư mục chứng chỉ HTTPS"
# -----------------------------------------------------------------------------
mkdir -p /var/lib/aicoach/caddy/data /var/lib/aicoach/caddy/config && ok "/var/lib/aicoach/caddy"

# -----------------------------------------------------------------------------
HOST=$(hostname -f 2>/dev/null || hostname)
echo
echo "============================================================="
echo " XONG. Thông tin đăng nhập cho giảng viên:"
echo "   User     : $TEACHER"
if [ -n "$PASSWORD" ]; then
    echo "   Mật khẩu : $PASSWORD"
    echo "   → Lưu ngay vào Others/ssh_giangvien.txt (mật khẩu chỉ hiện 1 lần)."
else
    echo "   Mật khẩu : (giữ nguyên như lần trước)"
fi
echo "   Lệnh     : ssh $TEACHER@<API_DOMAIN trong .env>"
echo
echo " Việc còn lại trong Azure Portal: vm-aicoach → Networking → luật cổng 22"
echo " → Source = Any, rồi Save. Không làm bước này thì giảng viên không SSH được."
echo " (máy: $HOST)"
echo "============================================================="
