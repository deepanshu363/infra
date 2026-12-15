call "C:\program files (x86)\microsoft visual studio 14.0\vc\bin\vcvars32.bat"
mkdir buildsub
cd buildsub
cl /EHsc "%WORKSPACE%\main.cpp" /Fe"%WORKSPACE%\main.exe"
