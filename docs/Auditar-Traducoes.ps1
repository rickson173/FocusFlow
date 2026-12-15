# Busca heuristica de textos diretamente em controles JavaFX; revisar manualmente.
$root = Join-Path $PSScriptRoot '..\src\main\java'
Get-ChildItem $root -Recurse -Filter *.java | Select-String -Pattern '(?:new (?:Label|Button|Tooltip|CheckBox|ToggleButton)\(|\.set(?:Text|Title|PromptText|AccessibleText)\()\s*"[^"\r\n]*[^\x00-\x7F][^"\r\n]*"' | Select-Object Path,LineNumber,Line
