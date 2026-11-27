@echo off
chcp 936 >nul
setlocal
title 选题库副本-前端5174

cd /d "%~dp0frontend"
if errorlevel 1 (
  echo [错误] 无法进入 frontend 目录。
  pause
  exit /b 1
)

set "NODE_DIR=%~dp0..\..\.tools\node\node-v22.12.0-win-x64"
set "PATH=%NODE_DIR%;%PATH%"

if not exist "%NODE_DIR%\node.exe" (
  echo [错误] 未找到 Node.js：%NODE_DIR%
  pause
  exit /b 1
)

echo ============================================================
echo   选题库副本前端（开发模式）
echo   地址：http://localhost:5174
echo   接口代理到：http://localhost:8081
echo   不要打开 http://localhost:8080 或 5173
echo ============================================================
echo.

netstat -ano | findstr "LISTENING" | findstr ":5174 " >nul
if not errorlevel 1 (
  echo [提示] 5174 已经在监听，不再重复启动。
  echo 请直接打开 http://localhost:5174
  pause
  exit /b 0
)

call npm run dev
set "CODE=%ERRORLEVEL%"
echo.
if not "%CODE%"=="0" echo [提示] 前端已退出，返回码 %CODE%。
echo 前端已停止。
pause
exit /b %CODE%
