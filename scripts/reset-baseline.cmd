@echo off
rem Reset local DB to baseline state (no end-user accounts; keep platform accounts, merchant, products, ads).
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0reset-baseline.ps1" %*
