#!/bin/bash
# DocHub 性能压测启动脚本
# 用法: bash run_perf_test.sh [base_url] [api_key] [template_id]

set -e

BASE_URL="${1:-http://localhost:8080}"
API_KEY="${2:-$(cat .api-key 2>/dev/null || echo '')}"
TEMPLATE_ID="${3:-}"

if [ -z "$API_KEY" ]; then
    echo "错误：请提供 API Key（第二个参数或在 .api-key 文件中）"
    exit 1
fi

if [ -z "$TEMPLATE_ID" ]; then
    echo "错误：请提供模板 ID（第三个参数）"
    exit 1
fi

echo "=========================================="
echo "DocHub 性能压测"
echo "=========================================="
echo "服务地址: $BASE_URL"
echo "API Key: ${API_KEY:0:8}..."
echo "模板 ID: $TEMPLATE_ID"
echo "=========================================="

# Word 生成压测
echo ""
echo "[1/3] Word 生成压测（100 并发）"
python3 "$(dirname "$0")/perf_test.py" \
    --base-url "$BASE_URL" \
    --api-key "$API_KEY" \
    --template-id "$TEMPLATE_ID" \
    --concurrency 100 \
    --total-requests 100 \
    --output-format docx

# Excel 生成压测
echo ""
echo "[2/3] Excel 生成压测（100 并发）"
python3 "$(dirname "$0")/perf_test.py" \
    --base-url "$BASE_URL" \
    --api-key "$API_KEY" \
    --template-id "$TEMPLATE_ID" \
    --concurrency 100 \
    --total-requests 100 \
    --output-format xlsx

# PDF 生成压测
echo ""
echo "[3/3] PDF 生成压测（50 并发，PDF 转换较慢）"
python3 "$(dirname "$0")/perf_test.py" \
    --base-url "$BASE_URL" \
    --api-key "$API_KEY" \
    --template-id "$TEMPLATE_ID" \
    --concurrency 50 \
    --total-requests 50 \
    --output-format pdf

echo ""
echo "=========================================="
echo "压测完成"
echo "=========================================="
