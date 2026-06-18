#!/bin/bash
# 打包 Dify 插件为 .difypkg 格式
# 用法: bash package.sh [output_dir]

set -e

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
OUTPUT_DIR="${1:-$SCRIPT_DIR}"

echo "打包 DocHub Dify 插件..."

cd "$SCRIPT_DIR"

# .difypkg 本质上是 zip 格式
OUTPUT_FILE="$OUTPUT_DIR/document-generator.difypkg"
zip -r "$OUTPUT_FILE" \
  manifest.yaml \
  provider/ \
  tools/ \
  _assets/ \
  -x "*.DS_Store" "*__MACOSX*"

echo "打包完成: $OUTPUT_FILE"
ls -lh "$OUTPUT_FILE"
