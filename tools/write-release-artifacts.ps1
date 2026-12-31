<#
.SYNOPSIS
  Write the release JAR SHA-256 and CycloneDX SBOM next to the built JAR.

.DESCRIPTION
  Needs the packaged JAR at target/infoware-aldhani-<version>.jar. Writes:
    target/infoware-aldhani-<version>.jar.sha256
    target/infoware-aldhani-<version>.cdx.json
  The SBOM lists Aldhani and the compile-only servlet API. The servlet API is
  not packed in the plugin JAR. GitHub artifact attestation signs the JAR.
#>
param(
  [Parameter(Mandatory = $true)]
  [string]$Version,
  [Parameter(Mandatory = $true)]
  [string]$JarPath
)

$ErrorActionPreference = "Stop"
if ($Version -notmatch '^\d+\.\d+\.\d+$') {
  throw "Version must be X.Y.Z, got $Version"
}
if (-not (Test-Path $JarPath)) {
  throw "Missing release JAR $JarPath"
}

$outDir = Split-Path $JarPath -Parent
$hash = (Get-FileHash -Algorithm SHA256 -Path $JarPath).Hash.ToLowerInvariant()
$shaPath = Join-Path $outDir "infoware-aldhani-$Version.jar.sha256"
Set-Content -Path $shaPath -Value "$hash  infoware-aldhani-$Version.jar" -Encoding ascii -NoNewline
Add-Content -Path $shaPath -Value "" -Encoding ascii
Write-Host "SHA-256: $hash"

$serial = [guid]::NewGuid().Guid
$bom = [ordered]@{
  bomFormat    = "CycloneDX"
  specVersion  = "1.5"
  serialNumber = "urn:uuid:$serial"
  version      = 1
  metadata    = @{
    timestamp = [DateTime]::UtcNow.ToString("yyyy-MM-ddTHH:mm:ssZ")
    component = @{
      type    = "application"
      name    = "infoware-aldhani"
      version = $Version
      licenses = @(
        @{ license = @{ id = "Apache-2.0" } }
      )
    }
  }
  components  = @(
    @{
      type    = "library"
      name    = "javax.servlet-api"
      group   = "javax.servlet"
      version = "3.1.0"
      scope   = "excluded"
      purl    = "pkg:maven/javax.servlet/javax.servlet-api@3.1.0"
      description = "Compile-only servlet API. The Domino HTTP task supplies javax.servlet at runtime. This jar is not packed in the Aldhani plugin."
    }
  )
}
$bomOut = Join-Path $outDir "infoware-aldhani-$Version.cdx.json"
$json = $bom | ConvertTo-Json -Depth 8
$utf8 = New-Object System.Text.UTF8Encoding $false
[System.IO.File]::WriteAllText($bomOut, $json + [Environment]::NewLine, $utf8)
Write-Host "SBOM: $bomOut"
Write-Host "SHA file: $shaPath"
