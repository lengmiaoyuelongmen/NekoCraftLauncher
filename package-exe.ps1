param(
    [string]$JavaHome = "C:\Program Files\Java\jdk-21.0.11",
    [string]$AppVersion = "1.0.0",
    [switch]$SkipBuild
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $root
$env:JAVA_HOME = $JavaHome

if (-not $SkipBuild) { & .\mvnw.cmd -q clean package }

$stage = Join-Path $root "target\jpackage-input"
if (Test-Path $stage) { Remove-Item $stage -Recurse -Force }
New-Item -ItemType Directory -Path $stage | Out-Null
Copy-Item "target\mc-launcher.jar" $stage

$dest = Join-Path $root "release\exe"
if (Test-Path $dest) { Remove-Item $dest -Recurse -Force }
New-Item -ItemType Directory -Path $dest | Out-Null

$args = @(
    "--type", "app-image",
    "--name", "NekoCraftLauncher",
    "--app-version", $AppVersion,
    "--vendor", "Neko Craft Launcher",
    "--dest", $dest,
    "--input", $stage,
    "--main-jar", "mc-launcher.jar",
    "--main-class", "com.example.demo.Launcher",
    "--java-options", "-Dfile.encoding=UTF-8",
    # 启动阶段用 C1 编译：实测首帧 3723ms -> 3082ms（约 -640ms）。
    # 启动器本身以 UI 与 IO 为主，C2 的长期优化在这里收益很小。
    "--java-options", "-XX:TieredStopAtLevel=1"
)
$icon = Join-Path $root "src\main\resources\icon.ico"
if (Test-Path $icon) { $args += @("--icon", $icon) }

& "$JavaHome\bin\jpackage.exe" @args
if ($LASTEXITCODE -ne 0) { throw "jpackage failed with exit code $LASTEXITCODE" }

# 版本守卫：打包产物自报版本必须与代码一致（2.39.0 事故的教训）
& powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $root "scripts\check-version.ps1") -AppDir (Join-Path $dest "NekoCraftLauncher") -Expected $AppVersion
if ($LASTEXITCODE -ne 0) { throw "版本不一致，停止打包" }

$exe = Join-Path $dest "NekoCraftLauncher\NekoCraftLauncher.exe"
$zip = Join-Path $root "release\NekoCraftLauncher-exe.zip"
if (Test-Path $zip) { Remove-Item $zip -Force }
Compress-Archive -Path (Join-Path $dest "NekoCraftLauncher\*") -DestinationPath $zip -CompressionLevel Optimal
Write-Host "EXE ready: $exe"
Write-Host "ZIP ready: $zip"
Write-Host "game\ and config.json will be created next to NekoCraftLauncher.exe on first run."
Write-Host "For an .exe installer, install WiX Toolset 3.x and use --type exe."
