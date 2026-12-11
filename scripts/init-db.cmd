@echo off
rem Wrapper: runs init-db.ps1 with a per-process execution-policy bypass,
rem because this machine's RemoteSigned policy rejects unsigned .ps1 files.
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0init-db.ps1" %*
exit /b %ERRORLEVEL%
