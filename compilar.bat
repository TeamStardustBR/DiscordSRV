@echo off
setlocal
cd /d "%~dp0"
title Compilar DiscordSRV (fork multi-servidor)
set "LOG=compilar-log.txt"

echo ==================================================
echo   Compilando o DiscordSRV (fork multi-servidor)
echo ==================================================
echo.

rem --- avisa se foi aberto de dentro do ZIP (o Windows extrai para a pasta Temp)
echo %~dp0 | findstr /i "Temp1_" >nul
if not errorlevel 1 (
    echo [AVISO] Parece que voce abriu este arquivo de dentro do ZIP.
    echo Extraia a pasta inteira primeiro: botao direito no ZIP, "Extrair tudo...".
    echo Depois abra o compilar.bat na pasta extraida.
    echo.
    goto :fim
)

rem --- confere o Java
where java >nul 2>nul
if errorlevel 1 goto :semjava

set "JV="
for /f "tokens=3" %%v in ('java -version 2^>^&1 ^| findstr /c:" version "') do set "JV=%%~v"
if not defined JV goto :semjava

for /f "tokens=1 delims=." %%m in ("%JV%") do set "JMAJOR=%%m"
if %JMAJOR% LSS 21 goto :javavelho

echo Java encontrado: %JV%
echo Pasta: %CD%
echo.

rem --- cabecalho do registro (ajuda a descobrir problemas)
> "%LOG%" echo Compilacao iniciada em %DATE% %TIME%
>> "%LOG%" echo Pasta: %CD%
>> "%LOG%" echo JAVA_HOME: %JAVA_HOME%
java -version >> "%LOG%" 2>&1
>> "%LOG%" echo.

echo Etapa 1/2: verificando o Gradle ^(na primeira vez ele baixa uns 150 MB^)...
powershell -NoProfile -ExecutionPolicy Bypass -Command "cmd /c 'gradlew.bat --version --console=plain 2>&1' | Tee-Object -FilePath '%LOG%' -Append; exit $LASTEXITCODE"
if errorlevel 1 goto :falhou

echo.
echo Etapa 2/2: compilando. NAO FECHE ESTA JANELA.
echo Na primeira vez pode ficar de 5 a 15 minutos sem mostrar nada,
echo porque o Gradle esta baixando as dependencias. Isso e normal.
echo Inicio: %TIME%
echo.
powershell -NoProfile -ExecutionPolicy Bypass -Command "cmd /c 'gradlew.bat shadowJar --no-daemon --stacktrace --console=plain 2>&1' | Tee-Object -FilePath '%LOG%' -Append; exit $LASTEXITCODE"
set "ERR=%ERRORLEVEL%"
echo.
echo Fim: %TIME%  ^(codigo de saida: %ERR%^)
>> "%LOG%" echo Fim: %TIME% - codigo de saida: %ERR%
if not "%ERR%"=="0" goto :falhou

set "FOUND=0"
echo.
echo ==================================================
echo   PRONTO! O plugin foi gerado aqui:
echo ==================================================
for %%f in (build\libs\*.jar) do (
    echo %%~nf | findstr /i /c:"-original" /c:"-sources" /c:"-javadoc" >nul
    if errorlevel 1 (
        echo   %%~ff
        set "FOUND=1"
    )
)
if "%FOUND%"=="0" goto :falhou
echo.
echo Copie esse .jar para a pasta plugins do servidor.
start "" explorer "%~dp0build\libs"
goto :fim

:semjava
echo [ERRO] O Java nao foi encontrado.
echo Instale o JDK 21 ^(por exemplo o Temurin: https://adoptium.net/^)
echo e abra este arquivo de novo.
goto :fim

:javavelho
echo [ERRO] Seu Java e a versao %JV%, mas o projeto precisa do JDK 21 ou mais novo.
echo Instale o JDK 21 ^(por exemplo o Temurin: https://adoptium.net/^)
echo e abra este arquivo de novo.
goto :fim

:falhou
echo.
echo [ERRO] A compilacao falhou ou nao gerou o .jar.
echo.
echo ---------- ultimas linhas do registro ----------
powershell -NoProfile -Command "Get-Content '%LOG%' -Tail 40"
echo ------------------------------------------------
echo.
echo O registro completo esta em: %LOG%
echo Envie esse arquivo para quem esta te ajudando.
echo Se o erro falar de "download", "connect" ou "timeout", o Gradle precisa de internet
echo ^(libere no firewall/antivirus^) para baixar as dependencias.

:fim
echo.
pause
endlocal
