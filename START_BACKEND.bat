@echo off
echo ============================================================
echo SmartEdu-Platform 后端启动脚本
echo ============================================================
echo.
echo 正在启动后端服务（需要 JDK 17+ 与 Maven）...
echo.

cd /d "%~dp0smartedu-backend"

call mvn spring-boot:run

echo.
echo 后端服务已停止
pause
