@echo off
rem Project-local JDK 21 wrapper (primary entry; cmd.exe is not affected by
rem the PowerShell execution policy). Usage: scripts\mvn21.cmd -q test
setlocal
set "JAVA_HOME=C:\Program Files\Java\jdk-21"
set "PATH=%JAVA_HOME%\bin;%PATH%"
call mvn %*
exit /b %ERRORLEVEL%
