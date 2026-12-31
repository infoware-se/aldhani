<#
.SYNOPSIS
  Download the pinned javax.servlet-api jar used by hosted CI builds.

.DESCRIPTION
  Writes deps/javax.servlet-api-3.1.0.jar after a SHA-256 check. Sets
  ALDHANI_SERVLET_JAR in the current process and, on GitHub Actions, in
  GITHUB_ENV. Local lab builds can keep using the Domino PVC servlet jar.
#>
$ErrorActionPreference = "Stop"
$RepoRoot = Split-Path $PSScriptRoot -Parent
$Version = "3.1.0"
$FileName = "javax.servlet-api-$Version.jar"
$ExpectedSha256 = "AF456B2DD41C4E82CF54F3E743BC678973D9FE35BD4D3071FA05C7E5333B8482"
$Url = "https://repo1.maven.org/maven2/javax/servlet/javax.servlet-api/$Version/$FileName"
$DepsDir = Join-Path $RepoRoot "deps"
$OutFile = Join-Path $DepsDir $FileName

New-Item -ItemType Directory -Force -Path $DepsDir | Out-Null
if (-not (Test-Path $OutFile)) {
  Invoke-WebRequest -Uri $Url -OutFile $OutFile
}
$actual = (Get-FileHash -Algorithm SHA256 -Path $OutFile).Hash
if ($actual -ne $ExpectedSha256) {
  Remove-Item -Force $OutFile
  throw "SHA-256 mismatch for $FileName. Expected $ExpectedSha256, got $actual"
}

$env:ALDHANI_SERVLET_JAR = $OutFile
if ($env:GITHUB_ENV) {
  "ALDHANI_SERVLET_JAR=$OutFile" | Out-File -FilePath $env:GITHUB_ENV -Append -Encoding utf8
}
Write-Host "ALDHANI_SERVLET_JAR=$OutFile"
