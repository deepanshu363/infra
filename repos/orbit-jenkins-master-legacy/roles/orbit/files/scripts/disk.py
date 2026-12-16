import subprocess
from .payload import options

def extendDisk():
  """Extends /dev/sda partition to use all available space
  """
  if options.extend_disk:
    print("Extending disk")
    process = subprocess.run(['./extend-disk.sh'])
    if process.returncode != 0:
      raise RuntimeError(
        'Extending disk failed. ' +
        'Process exited with code "{}"'.format(
          process.returncode
        )
      )
  else:
    print('Skipping extending disk')
