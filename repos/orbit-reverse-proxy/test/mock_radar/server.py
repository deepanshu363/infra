from http.server import BaseHTTPRequestHandler, HTTPServer
import threading
from .counter import hit


# Mock Radar server
# Runs in background thread
# Listens on port 8888


status = 200
content = '{}'
def setRadarResponse(s, c):
  """Sets the content with which mock Radar server
    will respond to subsequent requests

    Parameters:
    s (int): The status code to respond with
    c (str): The JSON content to respond with
   """
  global status, content
  status = s
  content = c


class MockRadarHandler(BaseHTTPRequestHandler):
  def do_GET(self):
    global content
    self.send_response(status)
    self.send_header("Content-type", "application/json")
    self.end_headers()
    self.wfile.write(content.encode("utf8"))
    hit()


class MockRadarServer(object):
  def __init__(self):
    thread = threading.Thread(target=self.run, args=())
    thread.daemon = True
    thread.start()

  def run(self):
    httpd = HTTPServer(('', 8888), MockRadarHandler)
    httpd.serve_forever()
