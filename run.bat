@echo off
if not exist out mkdir out
javac -d out src\main\java\HeartAsciiServer.java
if errorlevel 1 exit /b 1
if "%1"=="" (
  java -cp out HeartAsciiServer 8080
) else (
  java -cp out HeartAsciiServer %1
)
