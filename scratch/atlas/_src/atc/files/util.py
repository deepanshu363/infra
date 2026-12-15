import glob
import grp
import json
import os
import pwd
import re
import shutil


def parseTokens(filename):
  """Loads and parses a JSON file.
  This is used to load dictionaries of placeholder
  and secret key/value pairs.

  Parameters:
  filename (str): The name of file to read and parse

  Returns:
  object: The parsed content of the file
  """
  with open(filename, 'r') as f:
    return json.load(f)


def replaceInFiles(pattern, tokens, separator='%', regex=False):
  """Replaces placeholders with values in
  all files that match the provided glob pattern.

  Parameters:
  pattern (str):   The glob used to find files
  tokens (dict):   The dictionary used for replacements
  separator (str): The separator used for delimiting the placeholders
  regex (bool):    Whether to treat token keys as regular expressions
  """
  for filename in glob.glob(pattern):
    replaceInFile(filename, tokens, separator, regex)


def replaceInFile(filename, tokens, separator='%', regex=False):
  """Replaces placeholders with values in a file.

  Parameters:
  filename (str):  The file in which to perform text replacements
  tokens (dict):   The dictionary used for replacements
  separator (str): The separator used for delimiting the placeholders
  regex (bool):    Whether to treat token keys as regular expressions
  """
  with open(filename, 'r') as file:
      text = file.read()
  text = replaceInText(text, tokens, separator, regex)
  with open(filename, 'w') as file:
    file.write(text)


def replaceInText(text, tokens, separator='%', regex=False):
  """Replaces placeholders with values in a string.

  Parameters:
  text (str):      The text in which to perform the replacements
  tokens (dict):   The dictionary used for replacements
  separator (str): The separator used for delimiting the placeholders
  regex (bool):    Whether to treat token keys as regular expressions

  Returns:
  str: The string with replaced values
  """
  for key, value in tokens.items():
    if regex:
      text = re.sub(separator + key + separator, value, text)
    else:
      text = text.replace(separator + key + separator, value)
  return text


def copyFiles(pattern, targetPath):
  """Copies all files that match the provided
  glob pattern to the target path.

  Parameters:
  pattern (str):    The glob used to find files
  targetPath (str): The destination path to copy matched files to
  """
  for sourcePath in glob.glob(pattern):
    shutil.copy(sourcePath, targetPath)


def lockPermissionsOnFiles(pattern):
  """Update permissions files
  to be read only for user and group
  """
  uid = pwd.getpwnam("jenkins").pw_uid
  gid = grp.getgrnam("jenkins").gr_gid
  for filename in glob.glob(pattern):
    os.chmod(filename, 0o440)
    os.chown(filename, uid, gid)
