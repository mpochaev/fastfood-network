@echo off
rem Запуск проекта одной командой: базы данных и приложение.
chcp 65001 > nul
cd /d "%~dp0"
rem Проекту нужна Java 21. Если JAVA_HOME указывает на другую версию, берём JDK 21 из стандартной папки.
for /d %%d in ("%ProgramFiles%\Eclipse Adoptium\jdk-21*") do set "JAVA_HOME=%%d"
docker compose up -d --wait
if errorlevel 1 (
    echo Не удалось поднять базы данных. Проверьте, что запущен Docker Desktop.
    pause
    exit /b 1
)
echo Приложение будет доступно по адресу http://localhost:8080 (остановка - Ctrl+C)
call "%~dp0mvnw.cmd" spring-boot:run
