<#
.SYNOPSIS
  Print the servlet API jar used to compile Aldhani.

.DESCRIPTION
  Prefers ALDHANI_SERVLET_JAR when that path exists. Otherwise picks the newest
  Domino PVC servlet jar under C:\Domino\osgi\rcp\eclipse\plugins.
#>
$ErrorActionPreference = "Stop"

if ($env:ALDHANI_SERVLET_JAR) {
  if (-not (Test-Path -LiteralPath $env:ALDHANI_SERVLET_JAR)) {
    throw "ALDHANI_SERVLET_JAR was set but not found: $($env:ALDHANI_SERVLET_JAR)"
  }
  Write-Output $env:ALDHANI_SERVLET_JAR
  return
}

$plugins = "C:\Domino\osgi\rcp\eclipse\plugins"
if (Test-Path -LiteralPath $plugins) {
  $found = Get-ChildItem -LiteralPath $plugins -Filter "com.ibm.pvc.servlet_*.jar" |
    Sort-Object LastWriteTime -Descending |
    Select-Object -First 1
  if ($found) {
    Write-Output $found.FullName
    return
  }
}

throw "Servlet API was not found. Set ALDHANI_SERVLET_JAR or run tools/download-servlet-api.ps1"
