import subprocess

def extendDisk(extend=False):
  """Extends /dev/sda partition to use all available space

  Parameters:
  extend (bool): Whether to extend disk
  """
  if not extend:
    print('Skipping extending disk')
    return
  print("Extending disk")
  process = subprocess.run(['./extend-disk.sh'])
  if process.returncode != 0:
    raise RuntimeError(
      'Extending disk failed. ' +
      'Process exited with code "{}"'.format(
        process.returncode
      )
    )
