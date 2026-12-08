#!/bin/bash
# 一次出齐三个包。任何一步失败都会打印日志并停下（不要改成 >/dev/null）。
set -e
cd "$(dirname "$0")"
OUT=/sdcard/Download/DSH-Go
LOG=/root/workspace/ainiang/build.log
: > "$LOG"

run() {  # run <说明> <命令...>
  local name="$1"; shift
  if ! "$@" >>"$LOG" 2>&1; then
    echo "错误：$name 失败，最后 25 行日志（完整：$LOG）" >&2
    tail -25 "$LOG" >&2
    exit 1
  fi
}

echo "[1/3] 自用版（带修改器支持）"
run "自用版" env OBF=1 bash build.sh
cp out/AI娘聊天.apk "$OUT/AI娘-自用.apk"
# 自用版必须还带着 SaveBox，否则修改器通道断了
python3 - "$OUT/AI娘-自用.apk" <<'PY'
import sys, zipfile
h = zipfile.ZipFile(sys.argv[1]).read("assets/index.html").decode("utf-8", "ignore")
if h.count("SaveBox") < 5:
    sys.exit("自用版 SaveBox 少于 5 处（%d），修改器通道可能断了" % h.count("SaveBox"))
print("自用版校验通过：SaveBox %d 处" % h.count("SaveBox"))
PY

echo "[2/3] 分享版（无修改器痕迹）"
run "分享版" bash build-clean.sh
cp out/AI娘聊天-干净版.apk "$OUT/AI娘.apk"
cp out/AI娘聊天-干净版.apk "$OUT/AIniang.apk"

echo "[3/3] 修改器"
cd /root/workspace/ainiang-tool
if ! bash build.sh >>"$LOG" 2>&1; then
  echo "错误：修改器构建失败" >&2; tail -25 "$LOG" >&2; exit 1
fi
cp out/AI娘修改器.apk "$OUT/AI娘修改器.apk"

echo
ls -la "$OUT"/*.apk

echo "[校验] 三个包的版本号必须一致"
python3 - <<'PYCHK'
import subprocess, sys
AAPT = "/usr/lib/android-sdk/build-tools/29.0.3/aapt"
files = ["/sdcard/Download/DSH-Go/AI娘-自用.apk",
         "/sdcard/Download/DSH-Go/AI娘.apk",
         "/sdcard/Download/DSH-Go/AIniang.apk"]
seen = {}
for f in files:
    out = subprocess.run([AAPT, "dump", "badging", f], capture_output=True, text=True).stdout
    line = out.split("\n")[0]
    code = name = pkg = ""
    for part in line.split(" "):
        if part.startswith("versionCode="): code = part.split("=")[1].strip("'")
        if part.startswith("versionName="): name = part.split("=")[1].strip("'")
        if part.startswith("name="): pkg = part.split("=")[1].strip("'")
    seen[f.split("/")[-1]] = (pkg, name, code)
    print("   %-16s %-28s %s (%s)" % (f.split("/")[-1], pkg, name, code))
codes = set(v[2] for v in seen.values())
names = set(v[1] for v in seen.values())
if len(codes) != 1 or len(names) != 1:
    sys.exit("三个包版本不一致，别发版")
c = codes.pop(); n = names.pop()
try:
    q = [int(x) for x in n.split(".")] + [0, 0, 0]
    ci = int(c)
    want = (900000000 + q[0] * 10000 + q[1] * 100 + q[2]) if ci >= 900000000 else ((q[0] * 1000000 + q[1] * 1000 + q[2]) if ci >= 8000000 else (q[0] * 10000 + q[1] * 100 + q[2]))
    if int(c) != want:
        sys.exit("versionCode %s 和 versionName %s 不成对，应该是 %d" % (c, n, want))
except ValueError:
    pass
print("   一致：%s (%s)" % (n, c))
PYCHK

echo "构建日志：$LOG"
