@echo off
chcp 936 >nul
setlocal
title 选题库副本-后端8081

cd /d "%~dp0backend"
if errorlevel 1 (
  echo [错误] 无法进入 backend 目录。
  pause
  exit /b 1
)

set "TOOLS=%~dp0..\..\.tools"
set "JAVA_HOME=%TOOLS%\jdk\jdk-17.0.21+9"
set "MVN=%TOOLS%\maven\apache-maven-3.9.16\bin\mvn.cmd"
set "MVN_SETTINGS=%TOOLS%\maven-settings.xml"
set "PATH=%JAVA_HOME%\bin;%PATH%"
set "PYTHONIOENCODING=utf-8"
set "PYTHONUTF8=1"
set "APP_OCR_SCRIPT=%~dp0ocr\ocr_extract.py"

if not exist "%JAVA_HOME%\bin\java.exe" (
  echo [错误] 未找到 JDK：%JAVA_HOME%
  pause
  exit /b 1
)

set "APP_OCR_PYTHON="
for /f "delims=" %%I in ('where python 2^>nul') do (
  if not defined APP_OCR_PYTHON set "APP_OCR_PYTHON=%%I"
)

echo ============================================================
echo   选题库副本后端（从源码启动）
echo   端口：8081
echo   库文件：%CD%\data\topic_system_extract
echo   识别脚本：%APP_OCR_SCRIPT%
if defined APP_OCR_PYTHON (
  echo   Python：%APP_OCR_PYTHON%
) else (
  echo   Python：未在 PATH 中找到，截图识别可能不可用
)
echo   不要在本窗口运行旧的 topic-system-1.0.0.jar
echo   不要使用 8080
echo ============================================================
echo.

netstat -ano | findstr "LISTENING" | findstr ":8081 " >nul
if not errorlevel 1 (
  echo [提示] 8081 已经在监听，不再重复启动。
  echo 请直接使用 http://localhost:5174 或检查已有后端窗口。
  pause
  exit /b 0
)

"%MVN%" -DskipTests -s "%MVN_SETTINGS%" spring-boot:run
set "CODE=%ERRORLEVEL%"
echo.
if not "%CODE%"=="0" echo [提示] 后端已退出，返回码 %CODE%。
echo 后端已停止。
pause
exit /b %CODE%
