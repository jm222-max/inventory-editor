#requires -Version 5.1
<#
.SYNOPSIS
    构建 Inventory Editor for Minecraft 26.1.2 / NeoForge 26.1.2.130。

.DESCRIPTION
    当前网络无法访问 maven.neoforged.net，且 bmclapi 镜像里没有 neoform 26.1.2-1
    （ModDevGradle 生成 minecraft-patched 所需的 NeoForm 数据），因此这里不使用 Gradle：
    直接用 PCL2 本地已安装的 26.1.2.130 运行库作编译 classpath，再用 javac 编译 + jar 打包。

    编译 classpath = minecraft-client-patched-26.1.2.130.jar（Mojang 名、含 NeoForge 补丁）
                   + neoforge-26.1.2.130-universal.jar（NeoForge API）
                   + 该版本 JSON 中列出的全部库（取 libraries/ 下已存在的 jar）

    26.1.2 的 AbstractContainerScreen 提供 public getLeftPos()/getTopPos()，
    所以源码改用 getter，不再需要 access transformer（已移除 accesstransformer.cfg）。

.PARAMETER PclMcDir
    PCL2 的 .minecraft 目录，例如 D:\PCL2\.minecraft

.PARAMETER VersionId
    版本实例目录名（versions\ 下的文件夹名）。留空时自动查找
    --fml.neoForgeVersion 等于 -NeoForgeVersion 的实例。

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File .\build.ps1

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File .\build.ps1 -PclMcDir 'E:\PCL2\.minecraft'
#>
param(
    [string]$PclMcDir = 'D:\PCL2\.minecraft',
    [string]$VersionId = '',
    [string]$NeoForgeVersion = '26.1.2.130',
    [string]$ModVersion = '1.3.0',
    [string]$JdkHome = ''
)

$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot

# ── 定位 JDK ────────────────────────────────────────────────────────────────
if (-not $JdkHome) {
    if ($env:JAVA_HOME) { $JdkHome = $env:JAVA_HOME }
    else {
        $cand = Get-ChildItem 'C:\Program Files\Java' -Directory -Filter 'jdk-25*' -ErrorAction SilentlyContinue |
                Sort-Object Name -Descending | Select-Object -First 1
        if ($cand) { $JdkHome = $cand.FullName }
    }
}
$javac = if ($JdkHome) { Join-Path $JdkHome 'bin\javac.exe' } else { 'javac' }
$jar   = if ($JdkHome) { Join-Path $JdkHome 'bin\jar.exe' }   else { 'jar' }
if (-not (Get-Command $javac -ErrorAction SilentlyContinue)) {
    throw "找不到 javac（可传 -JdkHome 指定 JDK 25 目录）: $javac"
}

# ── 定位版本实例 ────────────────────────────────────────────────────────────
if (-not $VersionId) {
    $versionsDir = Join-Path $PclMcDir 'versions'
    if (Test-Path $versionsDir) {
        foreach ($d in Get-ChildItem $versionsDir -Directory) {
            $jf = Join-Path $d.FullName ($d.Name + '.json')
            if (-not (Test-Path $jf)) { continue }
            try { $vj = Get-Content $jf -Raw -Encoding UTF8 | ConvertFrom-Json } catch { continue }
            $ga = @($vj.arguments.game | Where-Object { $_ -is [string] })
            for ($i = 0; $i -lt $ga.Count - 1; $i++) {
                if ([string]$ga[$i] -eq '--fml.neoForgeVersion' -and [string]$ga[$i + 1] -eq $NeoForgeVersion) {
                    $VersionId = $d.Name
                    break
                }
            }
            if ($VersionId) { break }
        }
    }
    if (-not $VersionId) {
        throw "在 $PclMcDir\versions 下找不到 NeoForge $NeoForgeVersion 的版本实例，请用 -VersionId 手动指定"
    }
    Write-Host "[build] 自动检测到版本实例: $VersionId"
}

# ── 版本信息 ────────────────────────────────────────────────────────────────
$versionDir  = Join-Path $PclMcDir "versions\$VersionId"
$versionJson = Join-Path $versionDir "$VersionId.json"
if (-not (Test-Path $versionJson)) { throw "找不到版本 JSON: $versionJson" }

$libRoot = Join-Path $PclMcDir 'libraries'
$patched   = Join-Path $libRoot "net\neoforged\minecraft-client-patched\$NeoForgeVersion\minecraft-client-patched-$NeoForgeVersion.jar"
$universal = Join-Path $libRoot "net\neoforged\neoforge\$NeoForgeVersion\neoforge-$NeoForgeVersion-universal.jar"
if (-not (Test-Path $patched))   { throw "找不到 patched client jar: $patched" }
if (-not (Test-Path $universal)) { throw "找不到 NeoForge universal jar: $universal" }

Write-Host "[build] 读取版本 JSON: $versionJson"
$j = Get-Content -Path $versionJson -Raw -Encoding UTF8 | ConvertFrom-Json

$cp = New-Object System.Collections.Generic.List[string]
$cp.Add($patched)
$cp.Add($universal)
foreach ($lib in $j.libraries) {
    $artifact = $lib.downloads.artifact
    if ($null -eq $artifact -or -not $artifact.path) { continue }
    $p = Join-Path $libRoot ($artifact.path -replace '/', '\')
    if (Test-Path $p) { $cp.Add($p) }
}
$classpath = ($cp -join ';')
Write-Host "[build] classpath 条目: $($cp.Count)"

# ── 编译 ────────────────────────────────────────────────────────────────────
$classes = Join-Path $root 'build\classes'
$stage   = Join-Path $root 'build\jar-stage'
$libs    = Join-Path $root 'build\libs'
if (Test-Path $classes) { Remove-Item -Recurse -Force $classes }
if (Test-Path $stage)   { Remove-Item -Recurse -Force $stage }
New-Item -ItemType Directory -Force $classes, $stage, $libs | Out-Null

$sources = @(Get-ChildItem -Recurse -File (Join-Path $root 'java') -Filter '*.java' |
             ForEach-Object { $_.FullName })
Write-Host "[build] 编译 $($sources.Count) 个源文件 ..."
& $javac -encoding UTF-8 -proc:none -d $classes -cp $classpath $sources
if ($LASTEXITCODE -ne 0) { throw "javac 编译失败 (exit $LASTEXITCODE)" }

# ── 组装 jar ────────────────────────────────────────────────────────────────
Copy-Item -Recurse (Join-Path $classes '*') $stage
Copy-Item -Recurse (Join-Path $root 'resources\*') $stage
# 用当前 ModVersion 重写 mods.toml 中的版本号
$tomlPath = Join-Path $stage 'META-INF\neoforge.mods.toml'
$toml = Get-Content -Path $tomlPath -Raw -Encoding UTF8
$toml = $toml -replace 'version="[^"]*"', "version=`"$ModVersion`""
# 必须写无 BOM 的 UTF-8：TOML 解析器会把 BOM 当成键名的一部分（Invalid bare key: '?license'）
[System.IO.File]::WriteAllText($tomlPath, $toml, (New-Object System.Text.UTF8Encoding($false)))

$outJar = Join-Path $libs "inveditor-$ModVersion-mc26.1.2.jar"
if (Test-Path $outJar) { Remove-Item -Force $outJar }
& $jar cf $outJar -C $stage .
if ($LASTEXITCODE -ne 0) { throw "jar 打包失败 (exit $LASTEXITCODE)" }

Write-Host "[build] 完成: $outJar"
Get-Item $outJar | Select-Object Name, Length, LastWriteTime
