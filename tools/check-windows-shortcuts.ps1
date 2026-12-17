param([Parameter(Mandatory=$true)][string]$Package)
$ErrorActionPreference = 'Stop'
$target = Join-Path ([Environment]::GetFolderPath('Programs')) 'Centuria Client.lnk'
if (Test-Path -LiteralPath $target) { throw 'Run this isolated shortcut check on a clean CI runner.' }
try {
 & (Join-Path $Package 'Install-Shortcuts.ps1') -MenuOnly
 $shell = New-Object -ComObject WScript.Shell
 $link = $shell.CreateShortcut($target)
 $exe = Join-Path $Package 'app\Centuria Launcher.exe'
 if ($link.TargetPath -ne $exe) { throw 'Start menu shortcut does not point at packaged executable.' }
 if ($link.WorkingDirectory -ne $Package) { throw 'Wrong shortcut working directory.' }
 if ($link.IconLocation -ne "$exe,0") { throw 'Shortcut does not use packaged application icon.' }
 $explorer = New-Object -ComObject Shell.Application
 $item = $explorer.Namespace((Split-Path -Parent $target)).ParseName((Split-Path -Leaf $target))
 if ($item.ExtendedProperty('System.AppUserModel.ID') -ne 'CenturiaClient') { throw 'Shortcut AppUserModelID does not match native process.' }
 # Repeat to catch failures while refreshing the same menu entry after an update/move.
 & (Join-Path $Package 'Install-Shortcuts.ps1') -MenuOnly
 Write-Output 'PASS: Start menu shortcut target, icon, AppUserModelID and repeat registration'
} finally {
 if (Test-Path -LiteralPath $target) { Remove-Item -LiteralPath $target -Force }
}
