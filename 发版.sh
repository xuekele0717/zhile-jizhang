#!/usr/bin/env bash
# 一键发版：升版本 → 编译正式包 → 建 GitHub Release
# 用法：bash 发版.sh "更新说明" [版本名]
set -euo pipefail

# 工具目录（默认本机 D:\\重要文件\\Tools，可用 DSH_TOOLS 覆盖）
TOOLS="${DSH_TOOLS:-D:/重要文件/Tools}"
export JAVA_HOME="${JAVA_HOME:-$TOOLS/jdk}"
export ANDROID_HOME="${ANDROID_HOME:-$TOOLS/android-sdk}"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
export PATH="$PATH:$TOOLS/gh/bin:$TOOLS/gradle-8.13/bin:$ANDROID_HOME/platform-tools"
GRADLE="${GRADLE_BIN:-$TOOLS/gradle-8.13/bin/gradle.bat}"

NOTE="${1:-优化与修复}"
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$ROOT"

# 1) 版本号自增
VC=$(sed -n '1p' compose/version.txt | tr -d ' \r')
VN=$(sed -n '2p' compose/version.txt | tr -d ' \r')
NEWVC=$((VC + 1))
NEWVN="${2:-$VN}"
printf '%s\n%s\n' "$NEWVC" "$NEWVN" > compose/version.txt
echo "版本：b$VC -> b$NEWVC ，v$VN -> v$NEWVN"
echo "说明：$NOTE"

# 2) 编译
cd compose
timeout 600 "$GRADLE" :app:assembleRelease --console=plain -q
APK="app/build/outputs/apk/release/app-release.apk"
[ -f "$APK" ] || { echo "编译产物不存在，发版中止"; exit 1; }
cd "$ROOT"

# 3) 改名并复制到根目录
OUT="zhile-${NEWVN}-b${NEWVC}.apk"
cp "compose/$APK" "$OUT"
# 根目录只保留最近 5 个版本的 APK（zhile-<版本>-b<code>.apk），更早的删掉
ls -1 zhile-*-b*.apk 2>/dev/null | sed -E 's/.*-b([0-9]+)\.apk$/\1 &/' | sort -rn | awk 'NR>5{ $1=""; sub(/^ /,""); print }' | while read -r old; do rm -f "$old"; done
SIZE=$(stat -c%s "$OUT" 2>/dev/null || stat -f%z "$OUT")
echo "成品：$OUT（$((SIZE / 1048576)) MB）"

# 4) 建 GitHub Release 并上传 APK
TAG="v${NEWVN}"
gh release create "$TAG" "$OUT" \
  --repo xuekele0717/zhile-jizhang \
  --title "知乐记账 v${NEWVN}" \
  --notes "$NOTE
versionCode: ${NEWVC}" || {
    echo "Release 已存在，改为上传到该 tag"
    gh release upload "$TAG" "$OUT" --repo xuekele0717/zhile-jizhang --clobber
}

# 4.5) 上传到 Cloudflare R2 稳定下载桶（只保留最近 5 个版本）
PY="${PYTHON_BIN:-python}"
if command -v "$PY" >/dev/null 2>&1; then
  "$PY" "$ROOT/r2_publish.py" "$OUT" "$NEWVN" "$NEWVC" "$NOTE" || echo "⚠ R2 发布失败（不影响 GitHub Release）"
else
  echo "⚠ 未找到 python，跳过 R2 发布"
fi

echo ""
echo "已发布：https://github.com/xuekele0717/zhile-jizhang/releases/tag/${TAG}"
echo "手机端：App → 设置 → 检查更新 → 下载并安装"

# 5) 提交版本号变更
git add compose/version.txt && git commit -m "chore: bump to v${NEWVN} (b${NEWVC})" -q || true
git push -q origin main 2>/dev/null || git push -q origin master 2>/dev/null || true
