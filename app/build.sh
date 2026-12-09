#!/bin/bash
set -e
cd "$(dirname "$0")"

AAPT=/usr/lib/android-sdk/build-tools/29.0.3/aapt
ALIGN=/usr/lib/android-sdk/build-tools/29.0.3/zipalign
APKSIGNER=/usr/lib/android-sdk/build-tools/29.0.3/apksigner
AJ=/root/workspace/ainiang/android-33-full.jar
AJAVAC=/root/workspace/clicker/sdk35/android-35/android.jar
R8=/root/workspace/clicker/r8.jar
OUT="out/AI娘聊天.apk"

TOOLS=/root/workspace/ainiang/tools
SRC_BAK="$PWD/.src_backup.html"

if [ "$OBF" = "1" ]; then
  # 混淆工具必须是项目内的，不能用 /tmp（重启会消失导致静默不混淆）
  if [ ! -f "$TOOLS/obf.js" ]; then
    echo "错误：找不到 $TOOLS/obf.js，拒绝在 OBF=1 时静默跳过混淆" >&2
    echo "重建方法见交接文档 5.7 ②" >&2
    exit 1
  fi
  cp assets/index.html "$SRC_BAK"
  # 无论后面成功失败（set -e / Ctrl+C / 打包中断），退出时一定还原源码
  trap 'if [ -f "$SRC_BAK" ]; then cp "$SRC_BAK" assets/index.html; rm -f "$SRC_BAK"; n=$(grep -c "/\* =====" assets/index.html); echo "[恢复] 源码已还原（注释块 $n 个）"; [ "$n" -gt 25 ] || echo "警告：还原后注释块只有 $n 个，源码可能被污染" >&2; fi' EXIT
  node "$TOOLS/obf.js" assets/index.html
fi

rm -rf obj dex out
mkdir -p obj dex out

echo "[1/6] 编译资源"
# gallery 里是给 README 用的截图，不该打进安装包
mkdir -p /tmp/_assets_stage
rm -rf /tmp/_assets_stage/*
cp -r assets/* /tmp/_assets_stage/ 2>/dev/null
rm -rf /tmp/_assets_stage/gallery
$AAPT package -f -M AndroidManifest.xml -S res -A /tmp/_assets_stage -I $AJ -F out/base.apk

echo "[2/6] 编译 Java"
javac -encoding UTF-8 -source 8 -target 8 -bootclasspath $AJAVAC -d obj \
    src/com/ainiang/chat/MainActivity.java

echo "[3/6] 生成 dex"
java -cp $R8 com.android.tools.r8.D8 --min-api 24 --lib $AJAVAC --release \
    --output dex $(find obj -name '*.class')

echo "[4/6] 打包 dex"
python3 - <<'PY'
import zipfile, shutil
shutil.copy("out/base.apk", "out/raw.apk")
z = zipfile.ZipFile("out/raw.apk", "a")
z.write("dex/classes.dex", "classes.dex")
z.close()
PY

echo "[5/6] 对齐"
$ALIGN -f -p 4 out/raw.apk out/aligned.apk

echo "[6/6] 签名"
if [ ! -f ks.jks ]; then
  keytool -genkeypair -keystore ks.jks -storepass "$(grep -o 'PASS=.*' ~/.dsh/ainiang_ks.conf | cut -d= -f2)" -keypass "$(grep -o 'PASS=.*' ~/.dsh/ainiang_ks.conf | cut -d= -f2)" \
    -alias dsh -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=AI-Niang, O=DSH"
fi
$APKSIGNER sign --ks ks.jks --ks-pass pass:"$(grep -o 'PASS=.*' ~/.dsh/ainiang_ks.conf | cut -d= -f2)" --key-pass pass:"$(grep -o 'PASS=.*' ~/.dsh/ainiang_ks.conf | cut -d= -f2)" \
    --v1-signing-enabled true --v2-signing-enabled true --out "$OUT" out/aligned.apk

echo "完成: $OUT"
ls -la "$OUT"
