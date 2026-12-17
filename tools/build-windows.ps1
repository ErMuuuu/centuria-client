# Build on Windows x64 with JDK 21. No admin rights or installer toolset required.
[CmdletBinding()]
param([string]$Version = '1.2.1')
$ErrorActionPreference = 'Stop'
if ($env:OS -ne 'Windows_NT') { throw 'Build this package on Windows.' }
if ($Version -notmatch '^\d+\.\d+\.\d+$') { throw 'Version must be major.minor.patch.' }
Push-Location (Split-Path $PSScriptRoot -Parent)
try {
    & .\gradlew.bat :launcher:jpackage --configure-on-demand --console=plain "-PappVersion=$Version"
    if ($LASTEXITCODE -ne 0) { throw "Gradle failed ($LASTEXITCODE)." }
} finally { Pop-Location }
