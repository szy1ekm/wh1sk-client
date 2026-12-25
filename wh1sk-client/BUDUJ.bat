@echo off
cd /d "%~dp0"
call gradlew.bat build
if errorlevel 1 (echo BLAD - zrob screena) else (echo GOTOWE - jar jest w build\libs)
pause
