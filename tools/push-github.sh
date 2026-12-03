#!/usr/bin/env bash
# 推送 bankBidding（前端）+ borf-bankBidding（后端）到 GitHub
# 用法：GIT_PAT=github_pat_xxx bash tools/push-github.sh
# 说明：本机 github.com 被本地代理 fake-IP 接管，只有强制 HTTP/1.1 才能握手，
#       且链路偶发 SSL_ERROR_SYSCALL，故循环重试；遇到 403 直接停（凭据权限不足）。
set -u
TOKEN="${GIT_PAT:-}"
[ -z "$TOKEN" ] && { echo "缺少 GIT_PAT 环境变量"; exit 2; }
cd "$(dirname "$0")/.." || exit 2
REPO="https://x-access-token:${TOKEN}@github.com/TheShuai0/bankBidding.git"
export GIT_TERMINAL_PROMPT=0
LOG="$(dirname "$0")/../.push-github.log"

for i in 1 2 3 4 5 6 7 8; do
  echo "=== 第 $i 次推送 ==="
  git -c http.version=HTTP/1.1 push "$REPO" main >"$LOG" 2>&1
  rc=$?
  tail -4 "$LOG" | sed 's/^/    /'
  if [ $rc -eq 0 ]; then echo "推送成功"; exit 0; fi
  if grep -qE "403|denied to" "$LOG"; then
    echo "凭据已通过认证，但对该仓库没有写权限（token 未包含此仓库的 Contents 读写权限）"
    exit 3
  fi
  sleep 3
done
echo "重试 8 次仍失败，见 $LOG"
exit 1