@echo off
title BlueMoon Backend Server
set "JAVA_HOME=D:\Tools\jdk21"
set "Path=D:\Tools\jdk21\bin;D:\Tools\apache-maven\bin;%Path%"
cd /d "%~dp0backend"
echo ========================================================
echo   Dang khoi dong BlueMoon Backend (Port 8080)...
echo   Che do: H2 In-Memory (Khong can cai MySQL)
echo   Khi server chay xong, mo file test-portal.html de test!
echo ========================================================
call mvn spring-boot:run
pause
