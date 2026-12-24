@echo off
chcp 65001 >nul
setlocal

if not defined JAVA_HOME (
    echo Укажите JAVA_HOME (нужен JDK 17) или запустите mvn из окружения с JDK 17.
    exit /b 1
)

call mvn -B clean package
if errorlevel 1 (
    echo Сборка не удалась.
    exit /b 1
)

echo.
echo Готово: target\ChatFormatter-1.0.0.jar
endlocal
