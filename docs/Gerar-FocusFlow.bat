@echo off
setlocal
cd /d "%~dp0.."
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0Gerar-FocusFlow.ps1"
set "RESULT=%ERRORLEVEL%"
if not "%RESULT%"=="0" echo Falha na geracao. Confira as mensagens acima.
pause
exit /b %RESULT%
