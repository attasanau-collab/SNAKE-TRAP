@echo off
title SNAKE & TRAP — Dedicated LAN Multiplayer Server
echo Starting SNAKE & TRAP Dedicated Server on Port 55555...

set "JAVA_BIN=java"
if exist "C:\Users\DELL\.tools\jdk-21.0.13.1+2\bin\java.exe" (
    set "JAVA_BIN=C:\Users\DELL\.tools\jdk-21.0.13.1+2\bin\java.exe"
)

if not exist "target\snake-and-trap-1.0.0.jar" (
    echo Building shaded JAR first...
    if exist "C:\Users\DELL\.tools\apache-maven-3.9.9\bin\mvn.cmd" (
        set "JAVA_HOME=C:\Users\DELL\.tools\jdk-21.0.13.1+2"
        call "C:\Users\DELL\.tools\apache-maven-3.9.9\bin\mvn.cmd" clean package -DskipTests
    ) else (
        call mvn clean package -DskipTests
    )
)

"%JAVA_BIN%" -cp target\snake-and-trap-1.0.0.jar com.snakeandtrap.ServerMain 55555
pause
