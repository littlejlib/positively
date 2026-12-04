@echo off
rem Builds the GraalVM shared library (positively.dll, with jr_main) into build\native\.
rem GraalVM 25.4 and the MSVC toolchain are set for this process only (never globally).
rem   build-native.cmd                          -O2, the one to ship
rem   build-native.cmd -Dnative.optimization=b  quicker, while iterating
rem The rest of the line is taken whole: a batch file splits -Dname=value at "=".
rem GRAALVM_25_4 (an Oracle GraalVM 25.4 folder) and VS_DEVCMD (a script that sets INCLUDE, LIB and the MSVC PATH)
rem come from the environment, or from build-native.local.cmd beside this file (not in git).
setlocal
set REST=
for /f "tokens=*" %%a in ("%*") do set REST=%%a
if exist "%~dp0build-native.local.cmd" call "%~dp0build-native.local.cmd"
if "%GRAALVM_25_4%"=="" (echo set GRAALVM_25_4 to an Oracle GraalVM 25.4 folder & exit /b 1)
if "%VS_DEVCMD%"=="" (echo set VS_DEVCMD to a script that sets up MSVC & exit /b 1)
call "%VS_DEVCMD%" || exit /b 1
set GRAALVM_HOME=%GRAALVM_25_4%
set JAVA_HOME=%GRAALVM_HOME%
set PATH=%GRAALVM_HOME%\bin;%PATH%
cd /d "%~dp0" || exit /b 1
call mvn.cmd -B -Pnative -DskipTests clean package %REST% || exit /b 1
if not exist build\native mkdir build\native
copy /y target\positively.dll build\native\positively.dll >nul || exit /b 1
echo built build\native\positively.dll
