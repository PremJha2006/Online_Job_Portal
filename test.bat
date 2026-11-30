@echo off
echo ===================================================
echo   Running CareerPulse JUnit 5 Automated Tests
echo ===================================================
powershell -ExecutionPolicy Bypass -File "%~dp0test.ps1"
