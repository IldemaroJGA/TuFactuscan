@echo off
REM ==================================================================
REM TuFactuScan - Conecta el emulador o la tablet con el backend local
REM
REM Uso: doble clic en este archivo despues de arrancar el emulador
REM (o de conectar la tablet por USB). Redirige el puerto 8080 del
REM dispositivo al puerto 8080 de este ordenador, donde corre el backend.
REM Hay que repetirlo cada vez que se reinicia el emulador.
REM ==================================================================
set ADB=%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe
"%ADB%" reverse tcp:8080 tcp:8080
if %errorlevel%==0 (
    echo.
    echo Listo: el dispositivo ya puede conectar con el backend en http://localhost:8080
) else (
    echo.
    echo ERROR: comprueba que el emulador esta arrancado o la tablet conectada por USB.
)
echo.
"%ADB%" reverse --list
pause
