import os

# ensure netrc is unset. this stops `requests` from making unexpected calls to `fs.open()`.
os.environ['NETRC'] = ''
