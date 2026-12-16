param([Parameter(Mandatory=$true)][string]$Version)
$ErrorActionPreference='Stop'
if ($Version -notmatch '^\d+\.\d+\.\d+$') { throw 'Invalid version' }
$dist=(Resolve-Path 'target/dist').Path
$full=Join-Path $dist "FocusFlow-$Version-Windows.zip"
$patch=Join-Path $dist "FocusFlow-$Version-Update.zip"
$temp=Join-Path ([IO.Path]::GetTempPath()) ('ff-patch-'+[guid]::NewGuid().ToString('N'))
try {
 Expand-Archive -LiteralPath $full -DestinationPath $temp
 $root=Join-Path $temp 'FocusFlow'; $app=Join-Path $root 'app'; $jar="focusflow-$Version.jar"
 $payload=Join-Path $temp 'payload'; New-Item -ItemType Directory -Path $payload | Out-Null
 Copy-Item -LiteralPath (Join-Path $app $jar),(Join-Path $app 'FocusFlow.cfg') -Destination $payload
 $lines=@('format=1',"version=$Version")
 $runtime=Get-Content -LiteralPath (Join-Path $root 'runtime/release')
 foreach ($key in @('JAVA_VERSION','MODULES','JAVA_RUNTIME_VERSION','IMPLEMENTOR','OS_ARCH')) {
  $entry=@($runtime | Where-Object { $_.StartsWith("$key=") })
  if ($entry.Count -eq 0 -and $key -notin @('JAVA_VERSION','MODULES')) { continue }
  if ($entry.Count -ne 1) { throw "Runtime property missing or duplicated: $key" }
  $lines+="runtime.$($entry[0])"
 }
 foreach ($file in Get-ChildItem -LiteralPath $app -Force) {
  if ($file.Name -eq $jar -or $file.Name -eq 'FocusFlow.cfg' -or $file.Name -eq '.jpackage.xml') { continue }
  if ($file.Name -cmatch '^focusflow-\d+\.\d+\.\d+\.jar$') { throw "Unexpected extra application JAR: $($file.Name)" }
  if ($file.PSIsContainer -or $file.Name -notmatch '^[A-Za-z0-9_.-]+$') { throw "Unsupported app entry: $($file.Name)" }
  $lines+="file.$($file.Name)=$((Get-FileHash -LiteralPath $file.FullName -Algorithm SHA256).Hash.ToLowerInvariant())"
 }
 $lines | Set-Content -LiteralPath (Join-Path $payload 'update.properties') -Encoding ascii
 Compress-Archive -Path (Join-Path $payload '*') -DestinationPath $patch -CompressionLevel Optimal -Force
 $sums=foreach ($file in @($full,$patch)) { "$((Get-FileHash -LiteralPath $file -Algorithm SHA256).Hash.ToLowerInvariant())  $([IO.Path]::GetFileName($file))" }
 $sums | Set-Content -LiteralPath (Join-Path $dist 'SHA256SUMS.txt') -Encoding ascii
 Write-Host "Incremental package: $patch ($((Get-Item -LiteralPath $patch).Length) bytes)"
} finally { if (Test-Path -LiteralPath $temp) { Remove-Item -LiteralPath $temp -Recurse -Force } }
