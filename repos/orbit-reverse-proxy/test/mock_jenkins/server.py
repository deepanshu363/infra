from http.server import BaseHTTPRequestHandler, HTTPServer
import threading
from .counter import hit


# Mock Jenkins server
# Runs in background thread
# Listens on port 8080
# Always responds with 200 OK to all HTTP GET requests


class MockJenkinsHandler(BaseHTTPRequestHandler):
  def do_GET(self):
    self.send_response(200)
    self.send_header("Content-type", "text/plain")
    self.end_headers()
    hit()


class MockJenkinsServer(object):
  def __init__(self):
    thread = threading.Thread(target=self.run, args=())
    thread.daemon = True
    thread.start()

  def run(self):
    httpd = HTTPServer(('', 8080), MockJenkinsHandler)
    httpd.serve_forever()
