param([Parameter(Mandatory=$true)][string]$Root,[Parameter(Mandatory=$true)][string]$Work,[Parameter(Mandatory=$true)][string]$OldVersion,[Parameter(Mandatory=$true)][string]$NewVersion,[Parameter(Mandatory=$true)][int]$ParentPid)
$ErrorActionPreference='Stop'
$log=Join-Path $Work 'update.log'
function Log([string]$message) { Add-Content -LiteralPath $log -Value "$(Get-Date -Format o) $message" -Encoding UTF8 }
function Assert-NoLink([string]$path) {
 while ($path) {
  if (Test-Path -LiteralPath $path) { if ((Get-Item -LiteralPath $path -Force).Attributes -band [IO.FileAttributes]::ReparsePoint) { throw "Reparse point: $path" } }
  $parent=Split-Path -Parent $path; if (!$parent -or $parent -eq $path) { break }; $path=$parent
 }
}
function Hash([string]$path) { (Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash.ToLowerInvariant() }
$backup=$null; $stage=$null; $swapped=$false; $oldMoved=$false; $lock=$null; $parentExited=$false
try {
 if ($OldVersion -notmatch '^\d+\.\d+\.\d+$' -or $NewVersion -notmatch '^\d+\.\d+\.\d+$' -or [version]$NewVersion -le [version]$OldVersion) { throw 'Invalid versions' }
 $Root=[IO.Path]::GetFullPath($Root); $app=Join-Path $Root 'app'; $exe=Join-Path $Root 'FocusFlow.exe'
 Assert-NoLink $Root; Assert-NoLink $Work; Assert-NoLink $app; Assert-NoLink $exe
 if (!(Test-Path -LiteralPath $exe -PathType Leaf)) { throw 'Launcher missing' }
 $process=Get-Process -Id $ParentPid -ErrorAction SilentlyContinue
 if ($process -and !$process.WaitForExit(60000)) { throw 'FocusFlow did not exit; no files changed' }
 $parentExited=$true
 $lock=[IO.File]::Open((Join-Path $Root '.focusflow-update.lock'),'OpenOrCreate','ReadWrite','None')
 $oldJar="focusflow-$OldVersion.jar"; $newJar="focusflow-$NewVersion.jar"
 $hashes=@(Get-Content -LiteralPath (Join-Path $Work 'payload.sha256'))
 if ($hashes.Count -ne 4) { throw 'Missing payload hashes' }
 $paths=@((Join-Path $Work $newJar),(Join-Path $Work 'FocusFlow.cfg'),(Join-Path $app $oldJar),(Join-Path $app 'FocusFlow.cfg'))
 for ($i=0;$i -lt 4;$i++) { Assert-NoLink $paths[$i]; if ((Hash $paths[$i]) -cne $hashes[$i]) { throw 'Payload or installed files changed' } }
 $id=[guid]::NewGuid().ToString('N'); $stage=Join-Path $Root "app.next.$id"; $backup=Join-Path $Root "app.backup.$OldVersion.$id"
 New-Item -ItemType Directory -Path $stage | Out-Null
 foreach ($file in Get-ChildItem -LiteralPath $app -Force) {
  if ($file.PSIsContainer -or ($file.Attributes -band [IO.FileAttributes]::ReparsePoint)) { throw 'Unexpected installed app entry' }
  if ($file.Name -cnotmatch '^focusflow-(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.jar$' -and $file.Name -ne 'FocusFlow.cfg') { Copy-Item -LiteralPath $file.FullName -Destination $stage }
 }
 Copy-Item -LiteralPath $paths[0],$paths[1] -Destination $stage
 if ((Hash (Join-Path $stage $newJar)) -cne $hashes[0] -or (Hash (Join-Path $stage 'FocusFlow.cfg')) -cne $hashes[1]) { throw 'Staging verification failed' }
 Log "Backup: $backup"
 [IO.Directory]::Move($app,$backup); $oldMoved=$true
 [IO.Directory]::Move($stage,$app); $swapped=$true
 $p=Start-Process -FilePath $exe -WorkingDirectory $Root -PassThru
 if ($p.WaitForExit(7000)) { throw "New launcher exited early: $($p.ExitCode)" }
 Log "Installed $NewVersion; backup retained. Process running (not a UI health check)."
} catch {
 Log "ERROR: $($_.Exception.Message)"
 try {
  if ($swapped) { [IO.Directory]::Move($app,(Join-Path $Root ('app.failed.'+[guid]::NewGuid().ToString('N')))) }
  if ($oldMoved) { [IO.Directory]::Move($backup,$app) }
  if ($parentExited -and $lock -and (Test-Path -LiteralPath $app -PathType Container)) { Start-Process -FilePath $exe -WorkingDirectory $Root; Log 'Previous app restarted' }
 } catch { Log "RECOVERY REQUIRED: $($_.Exception.Message). Backup: $backup" }
 try { Add-Type -AssemblyName System.Windows.Forms; [void][System.Windows.Forms.MessageBox]::Show("FocusFlow update failed. See log: $log`nBackup: $backup", "FocusFlow") } catch {}
 exit 1
} finally { if ($lock) { $lock.Dispose() }; if ($stage -and (Test-Path -LiteralPath $stage)) { Remove-Item -LiteralPath $stage -Recurse -Force -ErrorAction SilentlyContinue } }
