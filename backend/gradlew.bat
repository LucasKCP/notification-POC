@ECHO OFF
SET APP_HOME=%~dp0
SET WRAPPER_JAR=%APP_HOME%gradle\wrapper\gradle-wrapper.jar
IF "%GRADLE_USER_HOME%"=="" SET GRADLE_USER_HOME=%APP_HOME%..\.gradle-local

IF EXIST "%WRAPPER_JAR%" (
  java -classpath "%WRAPPER_JAR%" org.gradle.wrapper.GradleWrapperMain %*
  EXIT /B %ERRORLEVEL%
)

where gradle >NUL 2>NUL
IF %ERRORLEVEL% EQU 0 (
  gradle %*
  EXIT /B %ERRORLEVEL%
)

ECHO Gradle is not installed and gradle-wrapper.jar is missing.
ECHO Open the backend as a Gradle project in your IDE or install Gradle and run: gradle wrapper
EXIT /B 1
