@echo off
echo ===================================================
echo   Compiling and Starting CareerPulse (Java GUI)
echo ===================================================
powershell -ExecutionPolicy Bypass -File "%~dp0run.ps1" %*
