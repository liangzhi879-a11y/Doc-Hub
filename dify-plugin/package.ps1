# 打包 Dify 插件为 .difypkg 格式
# 用法: powershell -File package.ps1 [output_dir]

$ErrorActionPreference = "Stop"
$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$OutputDir = if ($args[0]) { $args[0] } else { $ScriptDir }

Write-Host "打包 DocHub Dify 插件..."

# .difypkg 本质上是 zip 格式
$OutputFile = Join-Path $OutputDir "document-generator.difypkg"

# 使用 .NET ZipFile 类打包
Add-Type -AssemblyName System.IO.Compression.FileSystem

# 删除已有文件
if (Test-Path $OutputFile) { Remove-Item $OutputFile }

$zip = [System.IO.Compression.ZipFile]::Open($OutputFile, "Create")

$items = @(
    "manifest.yaml",
    "provider",
    "tools",
    "_assets"
)

foreach ($item in $items) {
    $fullPath = Join-Path $ScriptDir $item
    if (Test-Path $fullPath -PathType Container) {
        # 目录
        Get-ChildItem -Path $fullPath -Recurse -File | ForEach-Object {
            $relativePath = $_.FullName.Substring($ScriptDir.Length + 1)
            $relativePath = $relativePath.Replace("\", "/")
            [System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip, $_.FullName, $relativePath, [System.IO.Compression.CompressionLevel]::Optimal) | Out-Null
            Write-Host "  添加: $relativePath"
        }
    } elseif (Test-Path $fullPath -PathType Leaf) {
        # 文件
        [System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip, $fullPath, $item, [System.IO.Compression.CompressionLevel]::Optimal) | Out-Null
        Write-Host "  添加: $item"
    }
}

$zip.Dispose()
Write-Host "打包完成: $OutputFile"
Write-Host "文件大小: $((Get-Item $OutputFile).Length) bytes"
