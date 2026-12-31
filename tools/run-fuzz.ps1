<#
.SYNOPSIS
  Coverage-guided Jazzer run against Json parse and write.

.DESCRIPTION
  Compiles Json and the Jazzer target under src/fuzz. Downloads a pinned
  Jazzer 0.30.0 release tarball. Does not need Domino. Scorecard detects the
  Jazzer import in src/fuzz; src/test is ignored by that check.

.PARAMETER Seconds
  libFuzzer max_total_time. Default 30.
#>
param(
  [int]$Seconds = 30
)

$ErrorActionPreference = "Stop"
$RepoRoot = Split-Path $PSScriptRoot -Parent
$CacheDir = Join-Path $PSScriptRoot ".cache"
$OutDir = Join-Path $RepoRoot "target-fuzz"
$ClassDir = Join-Path $OutDir "classes"
$SeedCorpusDir = Join-Path $RepoRoot "src\fuzz\resources\json-corpus"
$CorpusDir = Join-Path $OutDir "corpus"
$JsonSource = Join-Path $RepoRoot "src\main\java\se\infoware\domino\aldhani\Json.java"
$Fuzzer = Join-Path $RepoRoot "src\fuzz\java\se\infoware\domino\aldhani\JsonFuzzer.java"
$JazzerVersion = "0.30.0"

if ($Seconds -lt 1) {
  throw "Seconds must be at least 1"
}
if (-not (Test-Path $JsonSource)) { throw "Missing $JsonSource" }
if (-not (Test-Path $Fuzzer)) { throw "Missing $Fuzzer" }
if (-not (Test-Path $SeedCorpusDir)) { throw "Missing $SeedCorpusDir" }

$os = [System.Runtime.InteropServices.RuntimeInformation]::OSDescription
$arch = [System.Runtime.InteropServices.RuntimeInformation]::OSArchitecture
if ($IsWindows -or $env:OS -eq "Windows_NT") {
  $asset = "jazzer-windows.tar.gz"
  $sha = "959B04D6B773C901AA2A2E367B06841A346111EB76D3437DFB8B16B574091F61"
} elseif ($IsLinux -or $os -match "Linux") {
  if ($arch -ne [System.Runtime.InteropServices.Architecture]::X64) {
    throw "Jazzer CI uses linux x86-64. This host is $arch."
  }
  $asset = "jazzer-linux-x86-64.tar.gz"
  $sha = "6EEAF0026D75599B07527D93B576593CE847CFCA8B337A579971A5A9CDF792D0"
} else {
  throw "Unsupported host for the pinned Jazzer tarball: $os $arch"
}

New-Item -ItemType Directory -Force -Path $CacheDir | Out-Null
$tarball = Join-Path $CacheDir $asset
if (-not (Test-Path $tarball)) {
  Invoke-WebRequest -Uri "https://github.com/CodeIntelligenceTesting/jazzer/releases/download/v$JazzerVersion/$asset" -OutFile $tarball
}
$actual = (Get-FileHash -Algorithm SHA256 -Path $tarball).Hash
if ($actual -ne $sha) {
  Remove-Item -Force $tarball
  throw "SHA-256 mismatch for $asset. Expected $sha, got $actual"
}

$distDir = Join-Path $CacheDir "jazzer-$JazzerVersion"
$standalone = Join-Path $distDir "jazzer_standalone.jar"
if (-not (Test-Path $standalone)) {
  if (Test-Path $distDir) {
    Remove-Item -Recurse -Force $distDir
  }
  New-Item -ItemType Directory -Force -Path $distDir | Out-Null
  tar -xzf $tarball -C $distDir
}
if (-not (Test-Path $standalone)) {
  throw "Missing $standalone after extracting $asset"
}

if (Test-Path $OutDir) {
  Remove-Item $OutDir -Recurse -Force
}
New-Item -ItemType Directory -Path $ClassDir | Out-Null
New-Item -ItemType Directory -Path $CorpusDir | Out-Null
Copy-Item -Path (Join-Path $SeedCorpusDir "*") -Destination $CorpusDir

$javac = "javac"
$java = "java"
& $javac --release 21 -encoding UTF-8 -cp $standalone -d $ClassDir $JsonSource $Fuzzer
if ($LASTEXITCODE -ne 0) {
  throw "javac could not compile the Json Jazzer target"
}

$runCp = "$ClassDir$([IO.Path]::PathSeparator)$standalone"
$target = "se.infoware.domino.aldhani.JsonFuzzer"
Write-Host "Jazzer $target for ${Seconds}s"
Push-Location $OutDir
try {
  & $java -cp $runCp com.code_intelligence.jazzer.Jazzer `
    "--target_class=$target" `
    "--cp=$ClassDir" `
    "--instrumentation_includes=se.infoware.domino.aldhani.Json" `
    $CorpusDir `
    "-max_total_time=$Seconds" `
    "-print_final_stats=1"
  if ($LASTEXITCODE -ne 0) {
    throw "Jazzer failed (exit $LASTEXITCODE)"
  }
} finally {
  Pop-Location
}

Write-Host "Jazzer OK" -ForegroundColor Green
