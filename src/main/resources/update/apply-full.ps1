param([Parameter(Mandatory=$true)][string]$Root,[Parameter(Mandatory=$true)][string]$Work,[Parameter(Mandatory=$true)][string]$OldVersion,[Parameter(Mandatory=$true)][string]$NewVersion,[Parameter(Mandatory=$true)][int]$ParentPid)
$ErrorActionPreference='Stop'
$log=Join-Path $Work 'update.log'
function Log([string]$message){Add-Content -LiteralPath $log -Value "$(Get-Date -Format o) $message" -Encoding UTF8}
function Assert-NoLink([string]$path){while($path){if(Test-Path -LiteralPath $path){if((Get-Item -LiteralPath $path -Force).Attributes -band [IO.FileAttributes]::ReparsePoint){throw "Reparse point: $path"}};$parent=Split-Path -Parent $path;if(!$parent -or $parent -eq $path){break};$path=$parent}}
function Hash([string]$path){(Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash.ToLowerInvariant()}
function Move-Entry([string]$from,[string]$to){if(Test-Path -LiteralPath $from -PathType Container){[IO.Directory]::Move($from,$to)}else{[IO.File]::Move($from,$to)}}
$stage=$null;$backup=$null;$lock=$null;$oldMoved=@();$newMoved=@();$started=$null;$parentExited=$false
try {
 if($OldVersion -notmatch '^\d+\.\d+\.\d+$' -or $NewVersion -notmatch '^\d+\.\d+\.\d+$' -or [version]$NewVersion -le [version]$OldVersion){throw 'Invalid versions'}
 $Root=[IO.Path]::GetFullPath($Root);$source=Join-Path $Work 'full';$exe=Join-Path $Root 'FocusFlow.exe'
 Assert-NoLink $Root;Assert-NoLink $Work;Assert-NoLink $source
 foreach($n in @('app','runtime','FocusFlow.exe')){Assert-NoLink (Join-Path $Root $n);if(!(Test-Path -LiteralPath (Join-Path $Root $n))){throw "Installed entry missing: $n"}}
 $process=Get-Process -Id $ParentPid -ErrorAction SilentlyContinue
 if($process -and !$process.WaitForExit(60000)){throw 'FocusFlow did not exit; no files changed'}
 $parentExited=$true
 $lock=[IO.File]::Open((Join-Path $Root '.focusflow-update.lock'),'OpenOrCreate','ReadWrite','None')
 $installed=@(Get-Content -LiteralPath (Join-Path $Work 'installed.sha256'))
 if($installed.Count -ne 2){throw 'Missing installed hashes'}
 $oldPaths=@((Join-Path $Root "app/focusflow-$OldVersion.jar"),(Join-Path $Root 'app/FocusFlow.cfg'))
 for($i=0;$i -lt 2;$i++){Assert-NoLink $oldPaths[$i];if((Hash $oldPaths[$i]) -cne $installed[$i]){throw 'Installed files changed'}}
 $id=[guid]::NewGuid().ToString('N');$stage=Join-Path $Root "full.next.$id";$backup=Join-Path $Root "full.backup.$OldVersion.$id"
 New-Item -ItemType Directory -Path $stage,$backup | Out-Null
 $seen=@{}
 foreach($line in Get-Content -LiteralPath (Join-Path $Work 'full.sha256')){
  if($line -cnotmatch '^([a-f0-9]{64})  ((?:app/|runtime/)[A-Za-z0-9_. +()@/-]+|FocusFlow\.exe|LICENSE|USUARIO\.txt)$'){throw 'Invalid payload manifest'}
  $wanted=$Matches[1];$rel=$Matches[2];if($seen.ContainsKey($rel) -or ($rel.Split('/') | Where-Object {$_ -eq '..' -or $_ -eq '.' -or $_ -eq ''})){throw 'Unsafe payload path'};$seen[$rel]=$true
  $from=Join-Path $source $rel;$to=Join-Path $stage $rel;Assert-NoLink $from
  if((Hash $from) -cne $wanted){throw "Payload changed: $rel"}
  New-Item -ItemType Directory -Force -Path (Split-Path -Parent $to) | Out-Null
  Copy-Item -LiteralPath $from -Destination $to
  if((Hash $to) -cne $wanted){throw "Staging verification failed: $rel"}
 }
 foreach($required in @('FocusFlow.exe','app/FocusFlow.cfg',"app/focusflow-$NewVersion.jar",'runtime/release','runtime/bin/server/jvm.dll')){if(!$seen.ContainsKey($required)){throw "Missing payload: $required"}}
 $entries=@('app','runtime','FocusFlow.exe');foreach($n in @('LICENSE','USUARIO.txt')){if(Test-Path -LiteralPath (Join-Path $stage $n)){$entries+=$n}}
 Log "Backup: $backup"
 foreach($n in $entries){$dest=Join-Path $Root $n;Assert-NoLink $dest;if(Test-Path -LiteralPath $dest){Move-Entry $dest (Join-Path $backup $n);$oldMoved+=,$n}}
 foreach($n in $entries){Move-Entry (Join-Path $stage $n) (Join-Path $Root $n);$newMoved+=,$n}
 $started=Start-Process -FilePath $exe -WorkingDirectory $Root -PassThru
 if($started.WaitForExit(7000)){throw "New launcher exited early: $($started.ExitCode)"}
 Log "Installed $NewVersion; backup retained. Process running (not a UI health check)."
} catch {
 Log "ERROR: $($_.Exception.Message)"
 try {
  foreach($n in $newMoved){Move-Entry (Join-Path $Root $n) (Join-Path $stage $n)}
  foreach($n in $oldMoved){Move-Entry (Join-Path $backup $n) (Join-Path $Root $n)}
  if($parentExited -and $lock -and (Test-Path -LiteralPath $exe -PathType Leaf)){Start-Process -FilePath $exe -WorkingDirectory $Root;Log 'Previous app restarted'}
 } catch {Log "RECOVERY REQUIRED: $($_.Exception.Message). Backup: $backup"}
 try {Add-Type -AssemblyName System.Windows.Forms;[void][System.Windows.Forms.MessageBox]::Show("FocusFlow update failed. See log: $log`nBackup: $backup",'FocusFlow')}catch{}
 exit 1
} finally {if($lock){$lock.Dispose()};if($stage -and (Test-Path -LiteralPath $stage)){Remove-Item -LiteralPath $stage -Recurse -Force -ErrorAction SilentlyContinue}}
