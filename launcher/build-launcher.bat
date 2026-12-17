@echo off
setlocal
set "ROOT=%~dp0.."
set "CSC=C:\Windows\Microsoft.NET\Framework64\v4.0.30319\csc.exe"
if not exist "%CSC%" set "CSC=C:\Windows\Microsoft.NET\Framework\v4.0.30319\csc.exe"
if not exist "%CSC%" (
    echo [ERROR] Khong tim thay trinh bien dich C# tren Windows: %CSC%
    exit /b 1
)

echo Dang bien dich BlueMoon.exe...
"%CSC%" /nologo /target:winexe /optimize+ /utf8output ^
    /out:"%ROOT%\BlueMoon.exe" ^
    /r:System.dll /r:System.Drawing.dll /r:System.Windows.Forms.dll ^
    /r:System.IO.Compression.dll /r:System.IO.Compression.FileSystem.dll ^
    "%~dp0BlueMoonLauncher.cs"

if %ERRORLEVEL% neq 0 (
    echo [ERROR] Bien dich BlueMoon.exe that bai!
    exit /b 1
)
echo [OK] Da tao thanh cong: %ROOT%\BlueMoon.exe
