<#
.SYNOPSIS
  Assert Aldhani version strings stay in sync.

.DESCRIPTION
  Reads the version from build.ps1 and checks feature.xml, MANIFEST.MF,
  McpProtocol.VERSION, and the README version line and jar paths.
  Used by CI verify and before a release tag.
#>
$ErrorActionPreference = "Stop"
$RepoRoot = Split-Path $PSScriptRoot -Parent

$buildLine = Select-String -Path (Join-Path $RepoRoot "build.ps1") -Pattern '^\$version = "([^"]+)"' |
  Select-Object -First 1
if (-not $buildLine) {
  throw "No `$version assignment found in build.ps1"
}
$version = $buildLine.Matches.Groups[1].Value
if ($version -notmatch '^\d+\.\d+\.\d+$') {
  throw "build.ps1 version must be X.Y.Z, got $version"
}

Write-Host "build.ps1=$version"

$protocol = Join-Path $RepoRoot "src\main\java\se\infoware\domino\aldhani\McpProtocol.java"
if (-not (Select-String -Path $protocol -SimpleMatch -Pattern "static final String VERSION = `"$version`"")) {
  throw "McpProtocol.VERSION is not $version"
}

$manifest = Join-Path $RepoRoot "src\main\resources\META-INF\MANIFEST.MF"
if (-not (Select-String -Path $manifest -SimpleMatch -Pattern "Bundle-Version: $version")) {
  throw "MANIFEST.MF Bundle-Version is not $version"
}

$feature = Join-Path $RepoRoot "src\main\resources\feature.xml"
$featureText = Get-Content -Path $feature -Raw
$featureVersions = [regex]::Matches($featureText, '(?m)^\s+version="(\d+\.\d+\.\d+)"') | ForEach-Object { $_.Groups[1].Value }
if ($featureVersions.Count -lt 2) {
  throw "feature.xml must declare the feature version and the plugin version"
}
foreach ($found in $featureVersions) {
  if ($found -ne $version) {
    throw "feature.xml version $found does not match $version"
  }
}

$readme = Join-Path $RepoRoot "README.md"
$needles = @(
  "Version $version.",
  "| **Version** | $version |",
  "Shipped in $version.",
  "infoware-aldhani-$version.jar",
  "target\infoware-aldhani-$version.jar",
  "plugins\se.infoware.domino.aldhani_$version.jar",
  "features\se.infoware.domino.aldhani.feature_$version\"
)
foreach ($needle in $needles) {
  if (-not (Select-String -Path $readme -SimpleMatch -Pattern $needle)) {
    throw "README.md missing version text: $needle"
  }
}

$bugTemplate = Join-Path $RepoRoot ".github\ISSUE_TEMPLATE\bug_report.yml"
if (-not (Select-String -Path $bugTemplate -SimpleMatch -Pattern "placeholder: `"$version`"")) {
  throw "bug_report.yml placeholder is not $version"
}

foreach ($name in @("LICENSE", "SECURITY.md", "PUBLIC_STANDARDS.md", "CODING_STANDARDS.md", "CONTRIBUTING.md")) {
  $path = Join-Path $RepoRoot $name
  if (-not (Test-Path $path)) {
    throw "Missing $name"
  }
}

Write-Host "Version sync OK ($version)" -ForegroundColor Green
exit 0
