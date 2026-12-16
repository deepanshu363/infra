@ECHO OFF
SET /A JAVA_PROC_COUNT=0
for /F "skip=2 tokens=2,3 delims=," %%i in ('wmic process where "name='java.exe' and CommandLine LIKE '%%%%NodeProv.jar%%%%' AND NOT CommandLine LIKE '%%%%getVersionJson%%%%'" get commandline^,processid /format:csv 2^> NUL') do (
  REM Prints the java process's commandline and processid
  REM echo %%i,%%j
  SET /A JAVA_PROC_COUNT=JAVA_PROC_COUNT+1
)
echo {"JobsInFlight": %JAVA_PROC_COUNT%}