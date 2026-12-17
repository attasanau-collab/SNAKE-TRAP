@echo off
title SNAKE & TRAP — Fantasy Multiplayer Board Game
echo Starting SNAKE & TRAP...

set "JAVA_BIN=java"
if exist "C:\Users\DELL\.tools\jdk-21.0.13.1+2\bin\java.exe" (
    set "JAVA_BIN=C:\Users\DELL\.tools\jdk-21.0.13.1+2\bin\java.exe"
)

if exist "target\snake-and-trap-1.0.0.jar" (
    "%JAVA_BIN%" -jar target\snake-and-trap-1.0.0.jar
) else (
    echo JAR not found. Building project with Maven first...
    if exist "C:\Users\DELL\.tools\apache-maven-3.9.9\bin\mvn.cmd" (
        set "JAVA_HOME=C:\Users\DELL\.tools\jdk-21.0.13.1+2"
        call "C:\Users\DELL\.tools\apache-maven-3.9.9\bin\mvn.cmd" clean package -DskipTests
    ) else (
        call mvn clean package -DskipTests
    )
    "%JAVA_BIN%" -jar target\snake-and-trap-1.0.0.jar
)
pause
