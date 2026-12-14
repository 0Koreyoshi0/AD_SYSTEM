@echo off
rem Smoke-test a deployed environment (default http://43.142.11.3:8002).
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0check-cloud.ps1" %*
