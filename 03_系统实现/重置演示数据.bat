@echo off
chcp 936 >nul
setlocal
title 重置演示数据

cd /d "%~dp0backend"
if errorlevel 1 goto nodir

echo 本操作会把当前数据库（backend\data）改名备份，
echo 下次启动时重新生成一套干净的演示数据。
echo 原有数据不会被删除，会保留在带时间戳的备份目录里，
echo 需要还原时把备份目录改回 data 即可。
echo.
choice /c YN /m "确认重置演示数据吗"
if errorlevel 2 goto cancelled

if not exist data goto nodata

for /f "tokens=1-3 delims=/- " %%a in ("%date%") do set "D=%%a%%b%%c"
set "STAMP=%TIME:~0,2%%TIME:~3,2%%TIME:~6,2%"
set "STAMP=%STAMP: =0%"
ren data "data_backup_%D%_%STAMP%"
if errorlevel 1 goto renamefail

echo 已备份为 backend\data_backup_%D%_%STAMP%
echo.
echo 重置完成，请重新运行「启动系统.bat」（会从源码启动 8081 / 5174，写入本副本的 topic_system_extract 库）。
pause
exit /b 0

:nodata
echo 当前没有数据库目录，无需备份。
echo.
echo 重置完成，请重新运行「启动系统.bat」（会从源码启动 8081 / 5174，写入本副本的 topic_system_extract 库）。
pause
exit /b 0

:cancelled
echo 已取消。
pause
exit /b 0

:renamefail
echo [错误] 备份失败，请先关闭正在运行的系统窗口再试。
pause
exit /b 1

:nodir
echo [错误] 无法进入 backend 目录，请确认「系统实现」文件夹完整。
pause
exit /b 1
