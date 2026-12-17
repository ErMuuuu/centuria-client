param([switch]$MenuOnly)
$ErrorActionPreference = 'Stop'
$exe = Join-Path $PSScriptRoot 'app\Centuria Launcher.exe'
if (-not (Test-Path -LiteralPath $exe -PathType Leaf)) { throw 'Extract the entire Centuria ZIP before installing shortcuts.' }
# The shortcut and running process share one stable, version-independent AppUserModelID.
if (-not ('CenturiaShortcutIdentity' -as [type])) {
Add-Type -TypeDefinition @'
using System;
using System.Runtime.InteropServices;
public static class CenturiaShortcutIdentity {
 [StructLayout(LayoutKind.Sequential, Pack=4)] public struct Key { public Guid format; public uint id; }
 [StructLayout(LayoutKind.Explicit, Size=24)] public struct Value {
  [FieldOffset(0)] public ushort type; [FieldOffset(8)] public IntPtr text;
 }
 [ComImport, Guid("886D8EEB-8CF2-4446-8D02-CDBA1DBDCF99"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
 interface Store {
  uint GetCount(); void GetAt(uint index, out Key key); void GetValue(ref Key key, out Value value);
  void SetValue(ref Key key, ref Value value); void Commit();
 }
 [DllImport("shell32.dll", CharSet=CharSet.Unicode, PreserveSig=false)]
 static extern void SHGetPropertyStoreFromParsingName(string path, IntPtr context, uint flags, ref Guid iid, [MarshalAs(UnmanagedType.Interface)] out Store store);
 public static void Set(string path) {
  Guid iid = typeof(Store).GUID; Store store;
  SHGetPropertyStoreFromParsingName(path, IntPtr.Zero, 2, ref iid, out store);
  var key = new Key { format=new Guid("9F4C2855-9F79-4B39-A8D0-E1D42DE1D5F3"), id=5 };
  var value = new Value { type=31, text=Marshal.StringToCoTaskMemUni("CenturiaClient") };
  try { store.SetValue(ref key, ref value); store.Commit(); }
  finally { Marshal.FreeCoTaskMem(value.text); Marshal.FinalReleaseComObject(store); }
 }
}
'@
}
$programs = [Environment]::GetFolderPath('Programs')
$targets = @((Join-Path $programs 'Centuria Client.lnk'))
if (-not $MenuOnly) { $targets += Join-Path ([Environment]::GetFolderPath('DesktopDirectory')) 'Centuria Client.lnk' }
$shell = New-Object -ComObject WScript.Shell
try {
 foreach ($target in $targets) {
  New-Item -ItemType Directory -Force -Path (Split-Path -Parent $target) | Out-Null
  $link = $shell.CreateShortcut($target)
  try {
   $link.TargetPath = $exe
   $link.WorkingDirectory = $PSScriptRoot
   $link.Description = 'Centuria Minecraft launcher'
   $link.IconLocation = "$exe,0"
   $link.Save()
  } finally { [void][Runtime.InteropServices.Marshal]::FinalReleaseComObject($link) }
  [CenturiaShortcutIdentity]::Set($target)
 }
} finally { [void][Runtime.InteropServices.Marshal]::FinalReleaseComObject($shell) }
Write-Output 'Centuria Client was added to the Start menu. You can pin its shortcut to the taskbar.'
