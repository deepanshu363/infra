from requests import *
import requests as _original_requests
import atexit

# This file exposes the `requests` library, but through
# a session object, so that the connection pool is persisted
# between each request.

_session = _original_requests.Session()

get = _session.get
post = _session.post
put = _session.put
delete = _session.delete
patch = _session.patch
head = _session.head
options = _session.options

def _close_session():
    _session.close()

atexit.register(_close_session)
