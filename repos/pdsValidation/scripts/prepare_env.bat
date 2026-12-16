@echo off
echo "Setting up environment for scripts executions..."
set var=%1
setx PYTHONPATH %var%;%PYTHONPATH%
echo %PYTHONPATH%
echo "Setting up environment completed!"
