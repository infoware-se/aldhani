<#
.SYNOPSIS
  Run SpotBugs with Find Security Bugs on compiled Aldhani classes.

.DESCRIPTION
  Pins SpotBugs 4.9.3 and Find Security Bugs 1.14.0 by version and SHA-256.
  Compiles main sources against ALDHANI_SERVLET_JAR or the CI servlet download.
  Fails when a remaining security finding is in the fail list below.

.PARAMETER SkipCompile
  Reuse classes already compiled under target/classes.
#>
param(
  [switch]$SkipCompile
)

$ErrorActionPreference = "Stop"
$RepoRoot = Split-Path $PSScriptRoot -Parent
$CacheDir = Join-Path $PSScriptRoot ".cache"
$Exclude = Join-Path $PSScriptRoot "spotbugs-exclude.xml"
$Classes = Join-Path $RepoRoot "target\classes"
$ReportDir = Join-Path $RepoRoot "target"
$XmlPath = Join-Path $ReportDir "spotbugsXml.xml"

$SpotBugsVersion = "4.9.3"
$SpotBugsZipName = "spotbugs-$SpotBugsVersion.zip"
$SpotBugsSha256 = "3B2DCF86F97D701700121CEE4BD22305D4B54FD9ED7666FA0F53933A4AB92251"
$SpotBugsUrl = "https://github.com/spotbugs/spotbugs/releases/download/$SpotBugsVersion/$SpotBugsZipName"
$FindSecBugsVersion = "1.14.0"
$FindSecBugsJarName = "findsecbugs-plugin-$FindSecBugsVersion.jar"
$FindSecBugsSha256 = "6FA340344FA433FF46C2985DAB1010E8BC739F9395C983594A5240095E92ABC8"
$FindSecBugsUrl = "https://repo1.maven.org/maven2/com/h3xstream/findsecbugs/findsecbugs-plugin/$FindSecBugsVersion/$FindSecBugsJarName"

$FailTypes = @(
  "XXE_DOCUMENT",
  "XXE_DTD_TRANSFORM_FACTORY",
  "XXE_XSLT_TRANSFORM_FACTORY",
  "XXE_XMLSTREAMREADER",
  "POTENTIAL_XML_INJECTION",
  "PATH_TRAVERSAL_IN",
  "PATH_TRAVERSAL_OUT",
  "COMMAND_INJECTION",
  "SQL_INJECTION",
  "SQL_INJECTION_JDBC",
  "LDAP_INJECTION",
  "XPATH_INJECTION",
  "SCRIPT_ENGINE_INJECTION",
  "OBJECT_DESERIALIZATION",
  "CRLF_INJECTION_LOGS",
  "REDOS"
)

function Get-PinnedFile {
  param(
    [string]$Url,
    [string]$OutFile,
    [string]$ExpectedSha256
  )
  if (-not (Test-Path $OutFile)) {
    Invoke-WebRequest -Uri $Url -OutFile $OutFile
  }
  $actual = (Get-FileHash -Algorithm SHA256 -Path $OutFile).Hash
  if ($actual -ne $ExpectedSha256) {
    Remove-Item -Force $OutFile
    throw "SHA-256 mismatch for $OutFile. Expected $ExpectedSha256, got $actual"
  }
}

function Resolve-ServletJar {
  if ($env:ALDHANI_SERVLET_JAR -and (Test-Path $env:ALDHANI_SERVLET_JAR)) {
    return $env:ALDHANI_SERVLET_JAR
  }
  & (Join-Path $PSScriptRoot "download-servlet-api.ps1")
  if (-not $env:ALDHANI_SERVLET_JAR -or -not (Test-Path $env:ALDHANI_SERVLET_JAR)) {
    throw "Servlet API was not found. Set ALDHANI_SERVLET_JAR or run tools/download-servlet-api.ps1"
  }
  return $env:ALDHANI_SERVLET_JAR
}

function Resolve-Javac {
  $dominoJavac = "C:\Domino\jvm\bin\javac.exe"
  if (Test-Path $dominoJavac) { return $dominoJavac }
  return "javac"
}

New-Item -ItemType Directory -Force -Path $CacheDir, $ReportDir | Out-Null
$servlet = Resolve-ServletJar

if (-not $SkipCompile) {
  if (Test-Path $Classes) {
    Remove-Item -Recurse -Force $Classes
  }
  New-Item -ItemType Directory -Force -Path $Classes | Out-Null
  $main = @(Get-ChildItem (Join-Path $RepoRoot "src\main\java") -Filter *.java -Recurse | ForEach-Object FullName)
  $javac = Resolve-Javac
  & $javac --release 21 -encoding UTF-8 -cp $servlet -d $Classes @main
  if ($LASTEXITCODE -ne 0) { throw "compile failed" }
}

if (-not (Test-Path $Classes)) {
  throw "Missing $Classes. Compile first or omit -SkipCompile."
}

$zipPath = Join-Path $CacheDir $SpotBugsZipName
$pluginJar = Join-Path $CacheDir $FindSecBugsJarName
Get-PinnedFile -Url $SpotBugsUrl -OutFile $zipPath -ExpectedSha256 $SpotBugsSha256
Get-PinnedFile -Url $FindSecBugsUrl -OutFile $pluginJar -ExpectedSha256 $FindSecBugsSha256

$distDir = Join-Path $CacheDir "spotbugs-$SpotBugsVersion"
$spotbugsJar = Join-Path $distDir "lib\spotbugs.jar"
if (-not (Test-Path $spotbugsJar)) {
  if (Test-Path $distDir) {
    Remove-Item -Recurse -Force $distDir
  }
  Expand-Archive -Path $zipPath -DestinationPath $CacheDir -Force
}
if (-not (Test-Path $spotbugsJar)) {
  throw "Missing $spotbugsJar after extracting $SpotBugsZipName"
}

Write-Host "=== SpotBugs + Find Security Bugs ===" -ForegroundColor Cyan
if (Test-Path $XmlPath) {
  Remove-Item -Force $XmlPath
}
& java -jar $spotbugsJar -textui -effort:max -low `
  -pluginList $pluginJar `
  -exclude $Exclude `
  -auxclasspath $servlet `
  -xml:withMessages `
  -output $XmlPath `
  $Classes
if (-not (Test-Path $XmlPath)) {
  throw "Missing $XmlPath"
}

[xml]$report = Get-Content $XmlPath
$bugs = @($report.BugCollection.BugInstance)
$failing = @($bugs | Where-Object { $FailTypes -contains $_.type })
Write-Host ("SpotBugs findings: {0}; security fail-list: {1}" -f $bugs.Count, $failing.Count)
if ($failing.Count -gt 0) {
  $failing | ForEach-Object {
    $src = $_.SourceLine
    if ($src -is [array]) { $src = $src[0] }
    Write-Host ("{0} {1}:{2}" -f $_.type, $src.sourcepath, $src.start)
  }
  throw "SpotBugs security findings remain. See target/spotbugsXml.xml"
}

Write-Host "SpotBugs OK" -ForegroundColor Green
