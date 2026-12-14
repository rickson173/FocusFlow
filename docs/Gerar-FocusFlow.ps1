$ErrorActionPreference = 'Stop'
try {
 Set-Location -LiteralPath (Split-Path -Parent $PSScriptRoot)
 if ($env:OS -ne 'Windows_NT') { throw 'Execute no Windows.' }
 $jdkCandidates = @($env:JAVA_HOME)
 $java = Get-Command java.exe -ErrorAction SilentlyContinue
 if ($java) { $jdkCandidates += (Split-Path -Parent (Split-Path -Parent $java.Source)) }
 foreach ($dir in @("$env:USERPROFILE\.jdks", "$env:ProgramFiles\Eclipse Adoptium", "$env:ProgramFiles\Java", "$env:ProgramFiles\Microsoft")) {
   if (Test-Path -LiteralPath $dir) { $jdkCandidates += @(Get-ChildItem -LiteralPath $dir -Directory | Select-Object -ExpandProperty FullName) }
 }
 $jdk = $null
 foreach ($candidate in $jdkCandidates) {
   if (!$candidate) { continue }
   if (!(Test-Path -LiteralPath (Join-Path $candidate 'bin\jpackage.exe'))) { continue }
   $release = Join-Path $candidate 'release'
   if ((Test-Path -LiteralPath $release) -and ((Get-Content -LiteralPath $release -Raw) -match 'JAVA_VERSION="21(?:\.|\")')) { $jdk = $candidate; break }
 }
 if (!$jdk) { throw 'JDK 21 completo nao encontrado. Defina JAVA_HOME para a pasta do JDK usado no IntelliJ.' }
 $env:JAVA_HOME = $jdk
 $env:Path = "$jdk\bin;$env:Path"
 $maven = $null
 if (Test-Path -LiteralPath '.\mvnw.cmd') { $maven = (Resolve-Path '.\mvnw.cmd').Path }
 if (!$maven) { $cmd = Get-Command mvn.cmd -ErrorAction SilentlyContinue; if ($cmd) { $maven = $cmd.Source } }
 if (!$maven) {
   foreach ($base in @("$env:ProgramFiles\JetBrains", "$env:LOCALAPPDATA\Programs", "$env:LOCALAPPDATA\JetBrains\Toolbox\apps")) {
     if (!(Test-Path -LiteralPath $base)) { continue }
     $match = Get-ChildItem -LiteralPath $base -Filter mvn.cmd -Recurse -File -ErrorAction SilentlyContinue | Where-Object { $_.FullName -match 'maven3\\bin\\mvn\.cmd$' } | Select-Object -First 1
     if ($match) { $maven = $match.FullName; break }
   }
 }
 if (!$maven) { $maven = (Read-Host 'Informe o caminho completo do mvn.cmd do IntelliJ').Trim('"') }
 if (!(Test-Path -LiteralPath $maven -PathType Leaf)) { throw 'Maven nao encontrado.' }
 Write-Host "JDK: $jdk`nMaven: $maven" -ForegroundColor Cyan
 [xml]$pomXml = Get-Content -LiteralPath 'pom.xml' -Raw
 $version = $pomXml.SelectSingleNode('/*[local-name()="project"]/*[local-name()="version"]').InnerText
 if ($version -notmatch '^\d+\.\d+\.\d+$') { throw 'Versao publica invalida no pom.xml.' }
 # Run the existing test sources through compilation, then package the application.
 & $maven '-B' 'clean' 'package' 'org.apache.maven.plugins:maven-dependency-plugin:3.7.1:copy-dependencies' '-DincludeScope=runtime' '-DoutputDirectory=target/package-input'
 if ($LASTEXITCODE -ne 0) { throw 'Falha no Maven.' }
 Copy-Item -LiteralPath ("target\focusflow-$version.jar") -Destination 'target\package-input\'
 $inputDir = (Resolve-Path 'target\package-input').Path
 $native = Get-ChildItem -LiteralPath $inputDir -Filter 'javafx-graphics-*-win*.jar'
 if (!$native) { throw 'Bibliotecas JavaFX nativas do Windows nao encontradas.' }
 $out = Join-Path (Get-Location).Path 'target\dist'
 New-Item -ItemType Directory -Force -Path $out | Out-Null
 $icon = Join-Path $PSScriptRoot 'focusflow.ico'
 & (Join-Path $jdk 'bin\jpackage.exe') --type app-image --name FocusFlow --app-version $version --vendor FocusFlow --input $inputDir --main-jar "focusflow-$version.jar" --main-class io.github.dcckaue.focusflow.Launcher --dest $out --icon $icon --add-modules 'java.se,jdk.unsupported,jdk.crypto.ec,jdk.zipfs,jdk.charsets'
 if ($LASTEXITCODE -ne 0) { throw 'Falha no jpackage.' }
 $app = Join-Path $out 'FocusFlow'
 if (!(Test-Path -LiteralPath (Join-Path $app 'FocusFlow.exe'))) { throw 'Executavel nao encontrado.' }
 Copy-Item -LiteralPath 'LICENSE' -Destination $app
 Copy-Item -LiteralPath 'docs\USUARIO.txt' -Destination $app
 $zip = Join-Path $out ("FocusFlow-$version-Windows.zip")
 Compress-Archive -LiteralPath $app -DestinationPath $zip -CompressionLevel Optimal
 Write-Host "`nExecutavel: $app\FocusFlow.exe`nZIP: $zip" -ForegroundColor Green
 exit 0
} catch { Write-Host $_.Exception.Message -ForegroundColor Red; exit 1 }
