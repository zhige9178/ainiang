#!/bin/bash
set -e
cd "$(dirname "$0")"
TMP=/tmp/ainiang-clean
rm -rf "$TMP"
mkdir -p "$TMP"
cp -r AndroidManifest.xml res src assets ks.jks build.sh "$TMP"/
python3 - "$TMP" <<'PY'
import io, re, os, sys
d = sys.argv[1]

# ---------- 1. index.html 去掉存档同步 ----------
p = d + "/assets/index.html"
s = io.open(p, encoding="utf-8").read()
s = s.replace('''        <button class="ghost-btn" id="permBtn">开启存档同步（给修改器用）</button>
        <p class="hint">开了之后，好感度这些会同步写进手机里的一个存档文件，配套的「AI娘修改器」才能改。不授权也不影响聊天。</p>
''', '')
s = re.sub(r'\nif\(\$\("permBtn"\)\).*?\n\}\);\n', '\n', s, flags=re.S)
s = re.sub(r'\nif\(window\.SaveBox\)\{.*?\n\}\n', '\n', s, flags=re.S)
s = re.sub(r'/\* =+ 自动备份（防丢） =+ \*/.*?/\* =+ 声音克隆 =+ \*/',
           '/* ====================== 声音克隆 ====================== */', s, flags=re.S)
s = s.replace('  restoreAll();\n', '')
s = s.replace('    backupAll();\n', '')
s = s.replace('    try{ if(window.SaveBox && SaveBox.canWrite()) SaveBox.writeFile("backup.json", "{}"); }catch(e){}\n', '')
s = s.replace('  pullStats();\n', '')
s = s.replace('  pushStats();\n', '')
io.open(p, "w", encoding="utf-8").write(s)

# ---------- 2. manifest 去权限 ----------
p = d + "/AndroidManifest.xml"
s = io.open(p, encoding="utf-8").read()
for perm in ["MANAGE_EXTERNAL_STORAGE", "READ_EXTERNAL_STORAGE", "WRITE_EXTERNAL_STORAGE"]:
    s = re.sub(r'\s*<uses-permission android:name="android\.permission\.%s" />\n' % perm, '\n', s)
io.open(p, "w", encoding="utf-8").write(s)

# ---------- 3. java 去 SaveBridge ----------
p = d + "/src/com/ainiang/chat/MainActivity.java"
s = io.open(p, encoding="utf-8").read()
s = s.replace('        webView.addJavascriptInterface(new SaveBridge(), "SaveBox");\n', '')
s = re.sub(r'\n    public class SaveBridge \{.*?\n    \}\n\n    public class VoiceBridge \{',
           '\n    public class VoiceBridge {', s, flags=re.S)
io.open(p, "w", encoding="utf-8").write(s)

# ---------- 4. 换包名，和自用版共存 ----------
p = d + "/AndroidManifest.xml"
s = io.open(p, encoding="utf-8").read()
s = s.replace('package="com.ainiang.chat"', 'package="com.ainiang.chat.share"')
s = s.replace('android:authorities="com.ainiang.chat.updater"', 'android:authorities="com.ainiang.chat.share.updater"')
s = s.replace('android:label="AI娘·测试"', 'android:label="AI娘"')
io.open(p, "w", encoding="utf-8").write(s)

os.makedirs(d + "/src/com/ainiang/chat/share", exist_ok=True)
java = io.open(d + "/src/com/ainiang/chat/MainActivity.java", encoding="utf-8").read()
java = java.replace("package com.ainiang.chat;", "package com.ainiang.chat.share;")
io.open(d + "/src/com/ainiang/chat/share/MainActivity.java", "w", encoding="utf-8").write(java)
os.remove(d + "/src/com/ainiang/chat/MainActivity.java")

bs = io.open(d + "/build.sh", encoding="utf-8").read()
bs = bs.replace("src/com/ainiang/chat/MainActivity.java", "src/com/ainiang/chat/share/MainActivity.java")
io.open(d + "/build.sh", "w", encoding="utf-8").write(bs)
print("已清理并换包名 com.ainiang.chat.share")
PY

TOOLS=/root/workspace/ainiang/tools
# 留一份没混淆的分享版源码快照，方便审阅/备份
SNAP=/root/workspace/ainiang/share-src
rm -rf "$SNAP"
mkdir -p "$SNAP"
cp -r "$TMP"/AndroidManifest.xml "$TMP"/res "$TMP"/src "$SNAP"/
mkdir -p "$SNAP/assets"
cp "$TMP"/assets/index.html "$SNAP/assets/"
cp -r "$TMP"/assets/fonts "$SNAP/assets/" 2>/dev/null || true
echo "[快照] 分享版源码已存到 $SNAP"

echo "[混淆]"
if [ ! -f "$TOOLS/obf.js" ]; then
  echo "错误：找不到 $TOOLS/obf.js，拒绝在对外版里静默跳过混淆" >&2
  exit 1
fi
node "$TOOLS/obf.js" "$TMP/assets/index.html"

cd "$TMP"
# 保留日志：以前用 >/dev/null 吞掉错误，构建失败时完全看不到原因
if ! bash build.sh > build.log 2>&1; then
  echo "错误：分享版构建失败，日志如下（临时目录 $TMP）" >&2
  tail -25 build.log >&2
  exit 1
fi
cp out/AI娘聊天.apk /root/workspace/ainiang/app/out/AI娘聊天-干净版.apk

# 自动校验"干净度"——这几项漏一个就露馅，不通过直接失败
python3 - "out/AI娘聊天.apk" <<'PY'
import sys, zipfile, subprocess
apk = sys.argv[1]
z = zipfile.ZipFile(apk)
h = z.read("assets/index.html").decode("utf-8", "ignore")
bad = {}
for name in ["SaveBox", "permBtn", "backupAll", "restoreAll"]:
    n = h.count(name)
    if n:
        bad[name] = n
# pushStats/pullStats 是顶层函数，混淆后名字已被 mangle，不能用字符串计数判断
# 包名在 AXML 里是 UTF-16 编码，不能直接按 UTF-8 字节找，用 aapt 读
badging = subprocess.run(["/usr/lib/android-sdk/build-tools/29.0.3/aapt", "dump", "badging", apk],
                         capture_output=True, text=True).stdout
if "com.ainiang.chat.share" not in badging:
    bad["包名未换成 chat.share"] = 1
if bad:
    print("分享版不干净：", bad, file=sys.stderr)
    sys.exit(1)
print("分享版校验通过：SaveBox/permBtn/backupAll/restoreAll 均为 0，包名 chat.share")
PY
echo "分享版: $(stat -c%s /root/workspace/ainiang/app/out/AI娘聊天-干净版.apk) 字节"
