@echo off
rem Wrapper: runs verify-db.ps1 with a per-process execution-policy bypass.
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0verify-db.ps1" %*
exit /b %ERRORLEVEL%
