#!/bin/bash
# 改版本号：bash tools/bump.sh 8.2.0
# 自动算内部数字、改清单、顺手体检一次。别手改 versionCode。
set -e
V="$1"
if [ -z "$V" ]; then
  echo "用法：bash tools/bump.sh 8.2.0"
  echo "例子：bash tools/bump.sh 8.1.5   /   bash tools/bump.sh 9.0.0"
  echo
  echo "当前："
  grep -E 'versionCode|versionName' /root/workspace/ainiang/app/AndroidManifest.xml | sed 's/^ */  /'
  exit 1
fi
cd /root/workspace/ainiang/app

python3 - "$V" <<'PYEOF'
import io, re, sys, json
v = sys.argv[1]
if not re.match(r'^\d+\.\d+\.\d+$', v):
    sys.exit("版本号要写成 主.次.修订 三段，比如 8.2.0；只写 8.2 不行")
maj, mid, rev = [int(x) for x in v.split(".")]
if maj > 999 or mid > 999 or rev > 999:
    sys.exit("每一段最大 999")
code = 900000000 + maj * 10000 + mid * 100 + rev
p = "AndroidManifest.xml"
s = io.open(p, encoding="utf-8").read()
old = re.search(r'android:versionCode="(\d+)"', s)
if old and int(old.group(1)) >= code:
    sys.exit("新的内部数字 %d 不比现在的 %s 大，装机会报已安装更高版本" % (code, old.group(1)))
s = re.sub(r'android:versionCode="\d+"', 'android:versionCode="%d"' % code, s)
s = re.sub(r'android:versionName="[^"]*"', 'android:versionName="%s"' % v, s)
io.open(p, "w", encoding="utf-8").write(s)
print("已改：%s → 内部数字 %d" % (v, code))

hist = "/root/workspace/ainiang/version-history.json"
try:
    h = json.load(io.open(hist, encoding="utf-8"))
    codes = [r["code"] for r in h.get("releases", [])]
    if codes and code <= max(codes):
        print("⚠️  台账最大值是 %d，这次的 %d 不够大" % (max(codes), code))
    else:
        print("✓ 比台账最大值 %s 大" % (max(codes) if codes else "无"))
except Exception as e:
    print("⚠️  台账读取失败：" + str(e))
PYEOF

echo
echo "接着跑：bash build-release.sh  然后  python3 publish/gh_publish.py"
