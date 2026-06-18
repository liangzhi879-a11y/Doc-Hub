# DocHub 性能压测启动脚本（Windows）
# 用法: powershell -File run_perf_test.ps1 [base_url] [api_key] [template_id]

$ErrorActionPreference = "Stop"

$BaseUrl = if ($args[0]) { $args[0] } else { "http://localhost:8080" }
$ApiKey = if ($args[1]) { $args[1] } elseif (Test-Path .api-key) { Get-Content .api-key } else { "" }
$TemplateId = if ($args[2]) { $args[2] } else { "" }

if (-not $ApiKey) {
    Write-Host "错误：请提供 API Key（第二个参数或在 .api-key 文件中）"
    exit 1
}

if (-not $TemplateId) {
    Write-Host "错误：请提供模板 ID（第三个参数）"
    exit 1
}

$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path

Write-Host "=========================================="
Write-Host "DocHub 性能压测"
Write-Host "=========================================="
Write-Host "服务地址: $BaseUrl"
Write-Host "API Key: $($ApiKey.Substring(0, [Math]::Min(8, $ApiKey.Length)))..."
Write-Host "模板 ID: $TemplateId"
Write-Host "=========================================="

# Word 生成压测
Write-Host ""
Write-Host "[1/3] Word 生成压测（100 并发）"
python "$ScriptDir\perf_test.py" --base-url $BaseUrl --api-key $ApiKey --template-id $TemplateId --concurrency 100 --total-requests 100 --output-format docx

# Excel 生成压测
Write-Host ""
Write-Host "[2/3] Excel 生成压测（100 并发）"
python "$ScriptDir\perf_test.py" --base-url $BaseUrl --api-key $ApiKey --template-id $TemplateId --concurrency 100 --total-requests 100 --output-format xlsx

# PDF 生成压测
Write-Host ""
Write-Host "[3/3] PDF 生成压测（50 并发）"
python "$ScriptDir\perf_test.py" --base-url $BaseUrl --api-key $ApiKey --template-id $TemplateId --concurrency 50 --total-requests 50 --output-format pdf

Write-Host ""
Write-Host "=========================================="
Write-Host "压测完成"
Write-Host "=========================================="
