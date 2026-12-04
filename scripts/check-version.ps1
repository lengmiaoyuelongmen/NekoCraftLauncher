# 版本一致性守卫：确保「代码里的版本号」与「打包后的 cfg」一致。
#
# 背景：2.39.0 那次事故里 jpackage 用的是 -AppVersion 2.59.0，而 AppVersion.CURRENT
# 还停在 2.39.0，导致界面显示的版本号是错的。这个脚本把这件事变成硬校验：
#   1) 读 src/main/java/.../AppVersion.java 里的 CURRENT；
#   2) 读打包产物 app/NekoCraftLauncher.cfg 里的 app-version 与 -Djpackage.app-version；
#   3) 三者必须相同，否则退出码 1。
param(
    [string]$AppDir = "release\exe\NekoCraftLauncher",
    [string]$Expected = ""
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
Push-Location $root
try {
    $versionFile = "src\main\java\com\example\demo\core\app\AppVersion.java"
    if (-not (Test-Path $versionFile)) { throw "找不到 $versionFile" }
    $match = [regex]::Match((Get-Content $versionFile -Raw), 'CURRENT\s*=\s*"([^"]+)"')
    if (-not $match.Success) { throw "AppVersion.java 里没有 CURRENT 常量" }
    $codeVersion = $match.Groups[1].Value

    if (-not [string]::IsNullOrWhiteSpace($Expected) -and $Expected -ne $codeVersion) {
        Write-Host ("FAIL: 目标版本 {0} 与代码版本 {1} 不一致" -f $Expected, $codeVersion) -ForegroundColor Red
        exit 1
    }

    $cfg = Join-Path $AppDir "app\NekoCraftLauncher.cfg"
    if (-not (Test-Path $cfg)) {
        Write-Host ("SKIP: 没找到打包产物 {0}（先跑 package-exe.ps1）" -f $cfg) -ForegroundColor Yellow
        exit 0
    }
    $text = Get-Content $cfg -Raw
    $cfgVersion = ([regex]::Match($text, 'app-version=([^\r\n]+)')).Groups[1].Value.Trim()
    $optVersion = ([regex]::Match($text, '-Djpackage\.app-version=([^\r\n]+)')).Groups[1].Value.Trim()

    $problems = @()
    if ($cfgVersion -and $cfgVersion -ne $codeVersion) { $problems += "cfg 的 app-version=$cfgVersion" }
    if ($optVersion -and $optVersion -ne $codeVersion) { $problems += "cfg 的 -Djpackage.app-version=$optVersion" }

    if ($problems.Count -gt 0) {
        Write-Host ("FAIL: 代码版本 {0}，但 {1}" -f $codeVersion, ($problems -join "；")) -ForegroundColor Red
        exit 1
    }
    Write-Host ("PASS: 代码与打包产物版本一致（{0}）" -f $codeVersion) -ForegroundColor Green
} finally {
    Pop-Location
}
