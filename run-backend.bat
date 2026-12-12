@echo off
title BlueMoon Backend Server
cd /d "%~dp0backend"

:: 1. Uu tien dung JDK va Maven co san trong may (System PATH)
:: 2. Neu chua co trong System PATH, thu tim tai D:\Tools
if not defined JAVA_HOME (
    if exist "D:\Tools\jdk21\bin\java.exe" (
        set "JAVA_HOME=D:\Tools\jdk21"
        set "Path=D:\Tools\jdk21\bin;D:\Tools\apache-maven\bin;%Path%"
    )
)

:: Kiem tra Java
where java >nul 2>nul
if %ERRORLEVEL% neq 0 (
    echo [LOI] Khong tim thay Java tren may!
    echo Vui long cai dat JDK 21 va them vao bien moi truong PATH.
    echo Xem huong dan cai dat chi tiet tai file README.md
    echo.
    pause
    exit /b 1
)

:: Kiem tra Maven
where mvn >nul 2>nul
if %ERRORLEVEL% neq 0 (
    if exist "D:\Tools\apache-maven\bin\mvn.cmd" (
        set "Path=D:\Tools\apache-maven\bin;%Path%"
    ) else (
        echo [LOI] Khong tim thay Apache Maven!
        echo Vui long cai dat Maven 3.9+ va them vao PATH hoac xem file README.md.
        echo.
        pause
        exit /b 1
    )
)

echo ========================================================
echo   Dang khoi dong BlueMoon Backend (Port 8080)...
echo   Moi truong: H2 In-Memory + Nap du lieu mau (demo-seed.sql)
echo   Tai khoan demo san sang (khong can doi mat khau):
echo   - ADMIN           : admin  / Admin@12345
echo   - RESIDENT_MANAGER: quanly / Demo@12345
echo   - ACCOUNTANT      : ketoan / Demo@12345
echo   Khi server chay xong:
echo   - Chay run-desktop.bat de mo giao dien JavaFX
echo   - Hoac mo trinh duyet: http://localhost:8080
echo ========================================================
echo.
call mvn spring-boot:run "-Dspring-boot.run.arguments=--app.demo-seed.enabled=true"
pause
