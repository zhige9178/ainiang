#!/bin/bash
# 一键体检：改代码前跑一次（确认环境没缺），改完再跑一次（确认没改坏）。
# 用法：bash /root/workspace/ainiang/tools/selfcheck.sh
# 返回 0 = 全部通过；非 0 = 有 FAIL，看上面哪一行。
cd /root/workspace/ainiang || exit 1

APP=app
IDX=$APP/assets/index.html
MAIN=$APP/src/com/ainiang/chat/MainActivity.java
TOOLS=/root/workspace/ainiang/tools
SDK=/usr/lib/android-sdk/build-tools/29.0.3
PASS=0; FAIL=0; WARN=0

ok()   { PASS=$((PASS+1)); printf '  \033[32mOK\033[0m   %s\n' "$1"; }
bad()  { FAIL=$((FAIL+1)); printf '  \033[31mFAIL\033[0m %s\n' "$1"; }
warn() { WARN=$((WARN+1)); printf '  \033[33mWARN\033[0m %s\n' "$1"; }
h()    { printf '\n[%s]\n' "$1"; }

h "1. 工具链"
for c in node python3 keytool javac java; do
  command -v $c >/dev/null 2>&1 && ok "$c 在" || bad "$c 缺失（apt-get install -y $c）"
done
[ -f $TOOLS/obf.js ] && ok "混淆脚本 tools/obf.js" || bad "缺 tools/obf.js（混淆会没法做）"
( cd $TOOLS && node -e 'require("terser")' 2>/dev/null ) && ok "terser 可用" || bad "terser 缺失：cd $TOOLS && npm i terser"
( cd $TOOLS && node -e 'require("jsdom")' 2>/dev/null ) && ok "jsdom 可用" || warn "jsdom 缺失：cd $TOOLS && npm i jsdom（页面加载测试会跳过）"
for t in aapt zipalign apksigner; do
  [ -x $SDK/$t ] && ok "$t" || bad "$SDK/$t 缺失"
done
for j in /root/workspace/ainiang/android-33-full.jar /root/workspace/clicker/sdk35/android-35/android.jar /root/workspace/clicker/r8.jar; do
  [ -f "$j" ] && ok "$(basename $j)" || bad "缺少 $j（打包必需）"
done

h "2. 签名（最不能出错的一项）"
if [ -f $APP/ks.jks ]; then
  KS_PASS=$(grep -o 'PASS=.*' ~/.dsh/ainiang_ks.conf 2>/dev/null | cut -d= -f2)
  if [ -z "$KS_PASS" ]; then
    warn "找不到签名密码（~/.dsh/ainiang_ks.conf），跳过指纹比对"
    FP=""; EXP_DATE=""
  else
    ok "ks.jks 在（密码读自 ~/.dsh/ainiang_ks.conf，别名 dsh）"
    FP=$(keytool -list -v -keystore $APP/ks.jks -storepass "$KS_PASS" 2>/dev/null | grep -i sha256 | head -1 | sed 's/.*SHA256: *//' | tr -d ':' | tr 'A-Z' 'a-z')
  fi
  EXP=$(grep -o '[a-f0-9]\{64\}' $MAIN | head -1)
  if [ -z "$FP" ]; then :
  elif [ "$FP" = "$EXP" ]; then ok "证书指纹与 Java 里的期望值一致"
  else bad "指纹不一致！keystore=$FP java=$EXP（换过证书的话包会自己退出）"; fi
else
  bad "ks.jks 丢失 —— 老用户再也收不到更新，去找备份 /sdcard/Download/DSH-Go/签名证书备份-ks.jks"
fi

h "3. 源码状态"
if [ -f $IDX ]; then
  SZ=$(stat -c%s $IDX); ok "index.html 存在（$((SZ/1024)) KB）"
  CMT=$(grep -c '/\* =====' $IDX)
  [ "$CMT" -gt 25 ] && ok "源码是未混淆版（$CMT 个注释块）" || bad "只有 $CMT 个注释块 → 源码可能是混淆版！从 .src_backup.html 还原"
  # 弹层的层叠顺序：二级页面必须排在触发它的页面之后，否则会被盖住（8.22.5 踩过这个坑）
  python3 - "$IDX" <<'PY2'
import io, re, sys
s = io.open(sys.argv[1], encoding="utf-8").read()
# 每个 sheet 的 id 和起始位置
sheets = [(m.group(1), m.start()) for m in re.finditer(r'<div class="sheet" id="([^"]+)"', s)]
pos = dict(sheets)
opens = {}
for m in re.finditer(r'data-open="([^"]+)"', s):
    t = m.group(1)
    if t not in opens: opens[t] = m.start()
bad = []
for target, trig in opens.items():
    if target not in pos: continue
    # 触发点在某个 sheet 内部吗
    owner = None
    for name, start in sheets:
        if start < trig:
            owner = name
    if owner and owner != target and pos[target] < pos.get(owner, 0):
        bad.append((owner, target))
if bad:
    for o, t in bad:
        print("  \033[31mFAIL\033[0m  「%s」的页面在「%s」前面，打开会被盖住" % (t, o))
    sys.exit(1)
else:
    print("  \033[32mOK\033[0m   弹层层叠顺序正常（二级页面都在触发者之后）")
PY2
  [ $? -ne 0 ] && FAIL=$((FAIL+1))
  python3 - "$IDX" <<'PY'
import io, re, sys
s = io.open(sys.argv[1], encoding="utf-8").read()
blocks = re.findall(r"<script[^>]*>(.*?)</script>", s, re.S)
io.open("/tmp/_sc.js", "w", encoding="utf-8").write(blocks[0] if blocks else "")
pass
PY
  node --check /tmp/_sc.js 2>/dev/null && ok "JS 语法通过（node --check）" || bad "JS 语法错误！node --check 见下：$(node --check /tmp/_sc.js 2>&1 | head -3)"
  for fn in sysPrompt groupPrompt moderate updateAffection likeHit yandStage isBuiltin askDanger callAIStream exportAllData; do
    grep -q "function $fn" $IDX || bad "函数 $fn 不见了（被改名或删掉？）"
  done
  ok "核心函数齐全检查完毕"
else
  bad "缺 $IDX"
fi

h "4. 页面加载（jsdom 真跑）"
if [ -d $TOOLS/node_modules/jsdom ]; then
  OUT=$(cd $TOOLS && node loadcheck.js /root/workspace/ainiang/$IDX 2>/dev/null)
  echo "  $OUT"
  echo "$OUT" | grep -q '"cards":[1-9]' && ok "角色卡片渲染出来了" || bad "卡片没渲染 → 会白屏（看第 6 节坑 1）"
  echo "$OUT" | grep -q '"errCount":0' && ok "无 JS 运行错误" || bad "有 JS 运行错误，见上面 errs"
else
  warn "跳过（jsdom 没装）"
fi

h "5. 正式版安装包"
if [ -f "/sdcard/Download/DSH-Go/AIniang.apk" ]; then
  ok "AIniang.apk 在（$(stat -c%s "/sdcard/Download/DSH-Go/AIniang.apk" | awk '{printf "%.1fMB",$1/1048576}')）"
else
  warn "AIniang.apk 还没打出来（bash app/build-prod.sh）"
fi
python3 - <<'PYX'
import zipfile
def cnt(p):
    try:
        return zipfile.ZipFile(p).read("assets/index.html").decode("utf-8","ignore").count("SaveBox")
    except Exception:
        return None
b = cnt("/sdcard/Download/DSH-Go/AIniang.apk")
if b is not None:
    print("  正式版 SaveBox=%d %s" % (b, "OK（干净）" if b == 0 else "FAIL（会露馅！）"))
PYX

h "5b. 弹层层级（从哪点开就得压在上面）"
if [ -f tools/layercheck.py ]; then
  python3 tools/layercheck.py "$PWD/app/assets/index.html" || FAIL=$((FAIL+1))
fi

h "5c. 结构分层（领域逻辑不该碰 DOM）"
if [ -f tools/structcheck.py ]; then
  python3 tools/structcheck.py "$PWD/app/assets/index.html" || true
fi

h "5d. 存储键是否都走了 KEY 表"
python3 - "$PWD/app/assets/index.html" <<'PYX'
import io, re, sys
s = io.open(sys.argv[1], encoding="utf-8").read()
blocks = re.findall(r"<script[^>]*>(.*?)</script>", s, re.S)
code = max(blocks, key=len) if blocks else ""
# 剩下的字面量键（KEY 表本身那几行不算）
bare = re.findall(r'localStorage\.(?:getItem|setItem|removeItem)\(\s*"([a-z_]+)"', code)
bare = [b for b in bare if b not in ("vclone",)]
used_key = len(re.findall(r"localStorage\.(?:getItem|setItem|removeItem)\(\s*KEY\.", code))
print("  走 KEY 表的调用 %d 处" % used_key)
if bare:
    print("  \033[33mWARN\033[0m 还有 %d 处写字面量：%s" % (len(bare), ", ".join(sorted(set(bare))[:8])))
else:
    print("  \033[32mOK\033[0m   没有漏网的字面量键")
PYX

h "6. 版本号"
VN=$(grep -o 'versionName="[^"]*"' $APP/AndroidManifest.xml | head -1 | cut -d'"' -f2)
VC=$(grep -o 'versionCode="[^"]*"' $APP/AndroidManifest.xml | head -1 | cut -d'"' -f2)
ok "自用版 versionName=$VN versionCode=$VC"
VJ=$(grep -c 'android:versionName' /root/workspace/ainiang/publish/gh_publish.py 2>/dev/null)
[ "${VJ:-0}" -ge 1 ] && ok "gh_publish.py 会自动从 manifest 读版本号（不用手改 version.json）" || warn "gh_publish.py 里看不到 versionName 读取逻辑，发版前确认一下"

h "7. 代码规模（防屎山）"
python3 /root/workspace/ainiang/tools/codecheck.py "$PWD/app/assets/index.html" || true

h "8. 版本号防错"
VN=$(grep -o 'versionName="[^"]*"' $APP/AndroidManifest.xml | head -1 | cut -d'"' -f2)
VC=$(grep -o 'versionCode="[^"]*"' $APP/AndroidManifest.xml | head -1 | cut -d'"' -f2)
python3 - "$VN" "$VC" <<'PYEOF'
import json, sys, io
vn, vc = sys.argv[1], sys.argv[2]
bad = []
try:
    q = [int(x) for x in vn.split(".")] + [0, 0, 0]
    f1 = q[0] * 10000 + q[1] * 100 + q[2]              # 一代：8.1.4 = 80104
    f2 = q[0] * 1000000 + q[1] * 1000 + q[2]           # 二代：8.1.4 = 8001004
    f3 = 900000000 + q[0] * 10000 + q[1] * 100 + q[2]  # 三代：8.2.1 = 900080201
    vc_i = int(vc)
    want = f3 if vc_i >= 900000000 else (f2 if vc_i >= 8000000 else f1)
except Exception:
    want = -1
if want > 0 and int(vc) != want:
    bad.append("versionCode=%s 和 versionName=%s 对不上，按规则应该是 %d" % (vc, vn, want))
else:
    print("  OK   版本号成对：%s = %s" % (vn, vc))
try:
    hist = json.load(io.open("/root/workspace/ainiang/version-history.json", encoding="utf-8"))
    known = dict((r["code"], r["version"]) for r in hist["releases"])
    mx = max(known.keys())
    if int(vc) in known:
        print("  OK   %s 是已发布过的版本（台账 v%s）" % (vc, known[int(vc)]))
    elif int(vc) > mx:
        print("  OK   %s 比台账最大值 %d 大，是新版本" % (vc, mx))
    else:
        bad.append("versionCode=%s 比台账最大值 %d 小、又不在台账里，装机会提示「已安装更高版本」" % (vc, mx))
except Exception as e:
    print("  WARN 读不到 version-history.json：%s" % e)
for b in bad:
    print("  FAIL " + b)
sys.exit(2 if bad else 0)
PYEOF
if [ $? -eq 0 ]; then PASS=$((PASS+1)); else FAIL=$((FAIL+1)); fi

printf '\n================ 结果 ================\n'
printf '通过 %d  警告 %d  失败 %d\n' $PASS $WARN $FAIL
if [ $FAIL -gt 0 ]; then
  printf '\033[31m有 %d 项失败，先修好再改代码/打包。\033[0m\n' $FAIL
  exit 1
fi
printf '\033[32m全部通过，可以放心改。\033[0m\n'
exit 0
