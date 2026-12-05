@echo off
title BlueMoon Desktop Client (JavaFX)
cd /d "%~dp0desktop-client"

if not defined JAVA_HOME (
    if exist "D:\Tools\jdk21\bin\java.exe" (
        set "JAVA_HOME=D:\Tools\jdk21"
        set "Path=D:\Tools\jdk21\bin;D:\Tools\apache-maven\bin;%Path%"
    )
)

where java >nul 2>nul
if %ERRORLEVEL% neq 0 (
    echo [LOI] Khong tim thay Java JDK 21 tren may!
    pause
    exit /b 1
)

where mvn >nul 2>nul
if %ERRORLEVEL% neq 0 (
    if exist "D:\Tools\apache-maven\bin\mvn.cmd" (
        set "Path=D:\Tools\apache-maven\bin;%Path%"
    ) else (
        echo [LOI] Khong tim thay Apache Maven!
        pause
        exit /b 1
    )
)

echo ========================================================
echo   Dang khoi dong BlueMoon JavaFX Desktop Client...
echo   Ket noi Backend mac dinh: http://localhost:8080
echo   (Dam bao ban da chay run-backend.bat truoc)
echo ========================================================
echo.
call mvn javafx:run
pause
