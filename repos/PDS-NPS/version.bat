@ECHO OFF
for /d %%D in (%~dp0\tempDir*) do rmdir /S /Q "%%~fD" > NUL 2> NUL

SET destDir=%~dp0\tempDir%RANDOM%
%~dp0\appLayer\7-Zip\7z.exe x "%~dp0\NodeProv.zip" -o"%destDir%" -r -y -bd > NUL 2> NUL
if exist %destDir% (
  cd %destDir%
  java.exe -cp %~dp0\NodeProv.jar com.mcafee.mis.aasdk.ProvJob --task getVersionJson
  if NOT %ERRORLEVEL% == 0 (
    echo {"version": "Error"}
  )
  cd ../
  rmdir /S /Q %destDir% > NUL 2> NUL
  if exist %destDir% (
    rmdir /S /Q %destDir% > NUL 2> NUL
  )
) else (
  echo {"version": "Unknown"}
)

for /d %%D in (%~dp0\tempDir*) do rmdir /S /Q "%%~fD" > NUL 2> NUL
