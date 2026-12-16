#!/bin/bash

echo "Setting up environment for scripts executions..."
echo "PYTHONPATH=$1" >> /home/orbit/.bashrc
echo "export PYTHONPATH" >> /home/orbit/.bashrc
source /home/orbit/.bashrc
echo $PYTHONPATH
echo "Setting up environment completed!"