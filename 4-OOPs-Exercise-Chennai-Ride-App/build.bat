@echo off
chcp 65001 > nul
if not exist out mkdir out
powershell -NoProfile -Command "Get-ChildItem -Path src -Recurse -Filter *.java | ForEach-Object { '\"' + ($_.FullName -replace '\\', '/') + '\"' }" > sources.txt
javac --release 17 -encoding UTF-8 -d out @sources.txt
del sources.txt
if %errorlevel% neq 0 exit /b %errorlevel%

java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dsun.stdout.encoding=UTF-8 -cp out com.ridehailing.check.SelfCheck > output.txt
echo. >> output.txt
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dsun.stdout.encoding=UTF-8 -cp out com.ridehailing.app.ChennaiRideApp >> output.txt
type output.txt
