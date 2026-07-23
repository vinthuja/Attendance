@echo off

echo ======================================
echo    Attendance Import Started
echo ======================================
echo.

java -cp .;mysql-connector-j-9.7.0.jar AttendanceImporter

echo.
echo ======================================
echo    Import Completed
echo ======================================

pause