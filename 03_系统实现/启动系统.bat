@echo off
chcp 936 >nul
setlocal
title 选题库副本 · 本地模型字段抽取（8081 / 5174）

cd /d "%~dp0"
if errorlevel 1 goto nodir

echo ============================================================
echo   这是 07_本地模型字段抽取 副本，不是正式系统。
echo   后端端口 8081，前端端口 5174
echo   数据库文件：backend\data\topic_system_extract
echo   从源码启动，不会运行旧 jar，也不会占用 8080。
echo   请不要打开 http://localhost:8080 当作本副本。
echo ============================================================
echo.

set "TOOLS=%~dp0..\..\.tools"
if not exist "%TOOLS%\jdk\jdk-17.0.21+9\bin\java.exe" goto nojava
if not exist "%TOOLS%\maven\apache-maven-3.9.16\bin\mvn.cmd" goto nomvn
if not exist "%TOOLS%\node\node-v22.12.0-win-x64\node.exe" goto nonode

netstat -ano | findstr "LISTENING" | findstr ":8080 " >nul
if not errorlevel 1 (
  echo [提示] 本机 8080 正在监听。本副本不会去占用它，请继续使用 5174 / 8081。
  echo.
)

echo 即将打开两个窗口：后端 8081、前端 5174。
echo 首次启动后端可能需要编译，请等到窗口出现 Started 后再登录。
echo 关闭那两个窗口即可停止本副本。
echo.

start "选题库副本-后端8081" cmd /c "%~dp0启动后端_8081.bat"
start "选题库副本-前端5174" cmd /c "%~dp0启动前端_5174.bat"

echo 已发出启动命令。约 20 秒后会尝试打开 http://localhost:5174
echo 若页面未就绪，请稍后再刷新，不要改去打开 8080。
echo.
timeout /t 20 >nul
start http://localhost:5174
pause
exit /b 0

:nodir
echo [错误] 无法进入当前目录，请确认脚本位于 07_本地模型字段抽取\03_系统实现。
pause
exit /b 1

:nojava
echo [错误] 未找到便携 JDK：
echo        %TOOLS%\jdk\jdk-17.0.21+9
echo 请确认 01_毕设\.tools\jdk 目录完整。本副本不使用旧 jar 启动。
pause
exit /b 1

:nomvn
echo [错误] 未找到便携 Maven：
echo        %TOOLS%\maven\apache-maven-3.9.16\bin\mvn.cmd
echo 请确认 01_毕设\.tools\maven 目录完整。
pause
exit /b 1

:nonode
echo [错误] 未找到便携 Node.js：
echo        %TOOLS%\node\node-v22.12.0-win-x64
echo 请确认 01_毕设\.tools\node 目录完整。
pause
exit /b 1
