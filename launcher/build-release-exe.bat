@echo off
setlocal
set "ROOT=%~dp0.."
if not defined JAVA_HOME (
    if exist "D:\Tools\jdk21\bin\java.exe" (
        set "JAVA_HOME=D:\Tools\jdk21"
        set "Path=D:\Tools\jdk21\bin;D:\Tools\apache-maven\bin;%Path%"
    )
)

set "CSC=C:\Windows\Microsoft.NET\Framework64\v4.0.30319\csc.exe"
if not exist "%CSC%" set "CSC=C:\Windows\Microsoft.NET\Framework\v4.0.30319\csc.exe"

set "STAGE=%ROOT%\dist\staging"
set "PAYLOAD_ZIP=%ROOT%\dist\BlueMoon.payload.zip"
set "STANDALONE_EXE=%ROOT%\dist\BlueMoon-v2.0.1-Windows-x64.exe"
set "PORTABLE_ZIP=%ROOT%\dist\BlueMoon-v2.0.1-Windows-x64-Portable.zip"

if exist "%STAGE%" rmdir /s /q "%STAGE%"
if exist "%PAYLOAD_ZIP%" del /q "%PAYLOAD_ZIP%"
if exist "%STANDALONE_EXE%" del /q "%STANDALONE_EXE%"
if exist "%PORTABLE_ZIP%" del /q "%PORTABLE_ZIP%"
mkdir "%STAGE%\app\libs"

echo [1/5] Dong goi Backend JAR (neu chua co)...
if not exist "%ROOT%\backend\target\bluemoon-backend-1.0.0-SNAPSHOT.jar" (
    pushd "%ROOT%\backend"
    call mvn -B -ntp -DskipTests package
    if errorlevel 1 exit /b 1
    popd
)
copy /y "%ROOT%\backend\target\bluemoon-backend-1.0.0-SNAPSHOT.jar" "%STAGE%\app\bluemoon-backend.jar" >nul

echo [2/5] Dong goi JavaFX Desktop Client...
pushd "%ROOT%\desktop-client"
call mvn -B -ntp -DskipTests package dependency:copy-dependencies "-DincludeScope=runtime" "-DoutputDirectory=target/runtime-libs"
if errorlevel 1 exit /b 1
popd
copy /y "%ROOT%\desktop-client\target\bluemoon-desktop-1.0.0-SNAPSHOT.jar" "%STAGE%\app\bluemoon-desktop.jar" >nul
copy /y "%ROOT%\desktop-client\target\runtime-libs\*.jar" "%STAGE%\app\libs\" >nul

echo [3/5] Tao Custom Java 21 Runtime toi gian bang jlink...
"%JAVA_HOME%\bin\jlink.exe" ^
    --add-modules java.se,jdk.crypto.ec,jdk.crypto.mscapi,jdk.localedata,jdk.unsupported,jdk.zipfs ^
    --strip-debug --no-man-pages --no-header-files --compress=zip-9 ^
    --include-locales=en,vi ^
    --output "%STAGE%\runtime"
if errorlevel 1 exit /b 1

echo [4/5] Nen payload va tao goi Portable ZIP...
call "%~dp0build-launcher.bat"
if errorlevel 1 exit /b 1
copy /y "%ROOT%\BlueMoon.exe" "%STAGE%\BlueMoon.exe" >nul

powershell -NoProfile -Command "Compress-Archive -Path '%STAGE%\runtime','%STAGE%\app' -DestinationPath '%PAYLOAD_ZIP%' -CompressionLevel Optimal"
if errorlevel 1 exit /b 1

powershell -NoProfile -Command "Compress-Archive -Path '%STAGE%\*' -DestinationPath '%PORTABLE_ZIP%' -CompressionLevel Optimal"
if errorlevel 1 exit /b 1

echo [5/5] Bien dich 1-file Standalone Offline EXE (cho GitHub Release Asset)...
"%CSC%" /nologo /target:winexe /optimize+ /utf8output ^
    /out:"%STANDALONE_EXE%" ^
    /r:System.dll /r:System.Drawing.dll /r:System.Windows.Forms.dll ^
    /r:System.IO.Compression.dll /r:System.IO.Compression.FileSystem.dll ^
    /resource:"%PAYLOAD_ZIP%",BlueMoon.payload.zip ^
    "%~dp0BlueMoonLauncher.cs"
if errorlevel 1 exit /b 1

del /q "%PAYLOAD_ZIP%"
rmdir /s /q "%STAGE%"
echo [OK] Hoan tat dong goi Release Asset tai: %STANDALONE_EXE%
