@echo off
rem Print the per-release deploy parameters (jar sha256 / front dists / migrations).
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0deploy-prepare.ps1" %*
