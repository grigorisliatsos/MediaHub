@echo off
rem Μεταγλώττιση και εκτέλεση των tests (χωρίς εξωτερικές βιβλιοθήκες).
rem Χρήση:  run-tests.bat            (όλα)
rem         run-tests.bat FmtTest    (μία κλάση)
chcp 65001 >nul
if exist build\test rmdir /s /q build\test
mkdir build\test
javac -encoding UTF-8 -d build\test src\*.java test\*.java || exit /b 1
java -Djava.awt.headless=true -Dstdout.encoding=UTF-8 -cp build\test TestRunner %*
