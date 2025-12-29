@REM Maven Wrapper for StockAI
@echo off
setlocal

set "MAVEN_HOME=%USERPROFILE%\.m2\wrapper\dists\apache-maven-3.9.6"
set "MAVEN_URL=https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/3.9.6/apache-maven-3.9.6-bin.zip"

if not exist "%MAVEN_HOME%\bin\mvn.cmd" (
    echo Downloading Maven 3.9.6...
    powershell -Command "& {[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12; $ProgressPreference = 'SilentlyContinue'; $zip = Join-Path $env:TEMP 'maven.zip'; (New-Object System.Net.WebClient).DownloadFile('%MAVEN_URL%', $zip); if(!(Test-Path '%MAVEN_HOME%')) { New-Item -ItemType Directory -Force -Path '%MAVEN_HOME%' | Out-Null }; Add-Type -AssemblyName System.IO.Compression.FileSystem; $extract = Join-Path $env:TEMP 'maven-extract'; [System.IO.Compression.ZipFile]::ExtractToDirectory($zip, $extract); Copy-Item -Path (Join-Path $extract 'apache-maven-3.9.6\*') -Destination '%MAVEN_HOME%' -Recurse -Force; Remove-Item $zip -Force; Remove-Item $extract -Recurse -Force}"
    if errorlevel 1 (
        echo Failed to download Maven
        exit /b 1
    )
    echo Maven downloaded successfully.
)

set "PATH=%MAVEN_HOME%\bin;%PATH%"
call mvn.cmd %*
