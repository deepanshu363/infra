from mock_jenkins.counter import get_jenkins_hits, reset_jenkins_hits
from mock_jenkins.server import MockJenkinsServer
from mock_radar.counter import get_radar_hits, reset_radar_hits
from mock_radar.server import MockRadarServer, setRadarResponse
import requests
import unittest
import urllib3


def make_request(url, headers={}):
  urllib3.disable_warnings(urllib3.exceptions.InsecureRequestWarning)
  return requests.get(url, allow_redirects=False, headers=headers, verify=False)

#allow redirect to correct url if url contains spaces
def make_request_with_redirects(url, headers={}):
  urllib3.disable_warnings(urllib3.exceptions.InsecureRequestWarning)
  return requests.get(url, allow_redirects=True, headers=headers, verify=False)

# All the tests in this class expect a successful response from the proxy
class SuccessProxyTests(unittest.TestCase):
  def setUp(self):
    reset_jenkins_hits()
    reset_radar_hits()
    setRadarResponse(200, '{"Ip":"test_container"}')

  def test_that_proxy_hits_both_radar_and_jenkins(self):
    # basic request
    # expecting a hit to resolve ip from radar and a hit to forwarded machine
    response = make_request('https://jenkins.orbit.corp.entsec.com/product/simple/trailing/garbage')
    self.assertEqual(response.status_code, 200, 'proxy should respond with 200 OK')
    self.assertEqual(get_radar_hits(), 1, 'should have 1 radar hit')
    self.assertEqual(get_jenkins_hits(), 1, 'should have 1 jenkins hit')

  def test_that_caching_works_as_expected(self):
    # expecting cache miss here
    response = make_request('https://jenkins.orbit.corp.entsec.com/product/caching/trailing/garbage')
    self.assertEqual(response.status_code, 200, 'proxy should respond with 200 OK')
    self.assertEqual(get_radar_hits(), 1, 'should have 1 radar hit')
    self.assertEqual(get_jenkins_hits(), 1, 'should have 1 jenkins hit')
    # cache should be primed
    # expecting a cache hit here
    response = make_request('https://jenkins.orbit.corp.entsec.com/product/caching/trailing/garbage')
    self.assertEqual(response.status_code, 200, 'proxy should respond with 200 OK')
    self.assertEqual(get_radar_hits(), 1, 'should still have 1 radar hit')
    self.assertEqual(get_jenkins_hits(), 2, 'should now have 2 jenkins hits')
    # flush the cache
    response = make_request('https://jenkins.orbit.corp.entsec.com:9999/all', headers={'authorization': 'DUMMY_FLUSH_TOKEN'})
    self.assertEqual(response.status_code, 200, 'proxy should respond with 200 OK')
    # expecting cache miss here as we flushed it
    response = make_request('https://jenkins.orbit.corp.entsec.com/product/caching/trailing/garbage')
    self.assertEqual(response.status_code, 200, 'proxy should respond with 200 OK')
    self.assertEqual(get_radar_hits(), 2, 'should have 2 radar hits')
    self.assertEqual(get_jenkins_hits(), 3, 'should have 3 jenkins hits')
    # cache should be primed again
    # expecting a cache hit here
    response = make_request('https://jenkins.orbit.corp.entsec.com/product/caching/trailing/garbage')
    self.assertEqual(response.status_code, 200, 'proxy should respond with 200 OK')
    self.assertEqual(get_radar_hits(), 2, 'should still have 2 radar hits')
    self.assertEqual(get_jenkins_hits(), 4, 'should now have 4 jenkins hit')

  def test_that_evicting_one_product_from_cache_works(self):
    # expecting cache miss here
    response = make_request('https://jenkins.orbit.corp.entsec.com/product/my_product/trailing/garbage')
    self.assertEqual(response.status_code, 200, 'proxy should respond with 200 OK')
    self.assertEqual(get_radar_hits(), 1, 'should have 1 radar hit')
    self.assertEqual(get_jenkins_hits(), 1, 'should have 1 jenkins hit')
    # cache should be primed
    # expecting a cache hit here
    response = make_request('https://jenkins.orbit.corp.entsec.com/product/my_product/trailing/garbage')
    self.assertEqual(response.status_code, 200, 'proxy should respond with 200 OK')
    self.assertEqual(get_radar_hits(), 1, 'should still have 1 radar hit')
    self.assertEqual(get_jenkins_hits(), 2, 'should now have 2 jenkins hits')
    # flush the cache for wrong product
    response = make_request('https://jenkins.orbit.corp.entsec.com:9999/product/wrong_product', headers={'authorization': 'DUMMY_FLUSH_TOKEN'})
    self.assertEqual(response.status_code, 200, 'proxy should respond with 200 OK')
    # cache should be still primed
    # expecting a cache hit here
    response = make_request('https://jenkins.orbit.corp.entsec.com/product/my_product/trailing/garbage')
    self.assertEqual(response.status_code, 200, 'proxy should respond with 200 OK')
    self.assertEqual(get_radar_hits(), 1, 'should still have 1 radar hit')
    self.assertEqual(get_jenkins_hits(), 3, 'should now have 2 jenkins hits')
    # flush the cache for wrong product
    response = make_request('https://jenkins.orbit.corp.entsec.com:9999/product/my_product', headers={'authorization': 'DUMMY_FLUSH_TOKEN'})
    self.assertEqual(response.status_code, 200, 'proxy should respond with 200 OK')
    # expecting cache miss here as we evicted the product
    response = make_request('https://jenkins.orbit.corp.entsec.com/product/my_product/trailing/garbage')
    self.assertEqual(response.status_code, 200, 'proxy should respond with 200 OK')
    self.assertEqual(get_radar_hits(), 2, 'should have 2 radar hits')
    self.assertEqual(get_jenkins_hits(), 4, 'should have 4 jenkins hits')
    # cache should be primed again
    # expecting a cache hit here
    response = make_request('https://jenkins.orbit.corp.entsec.com/product/my_product/trailing/garbage')
    self.assertEqual(response.status_code, 200, 'proxy should respond with 200 OK')
    self.assertEqual(get_radar_hits(), 2, 'should still have 2 radar hits')
    self.assertEqual(get_jenkins_hits(), 5, 'should now have 5 jenkins hit')

  def test_that_evicting_one_product_from_cache_works_with_spaces(self):
    # expecting cache miss here
    response = make_request_with_redirects('https://jenkins.orbit.corp.entsec.com/product/product with spaces')
    self.assertEqual(response.status_code, 200, 'proxy should respond with 200 OK')
    self.assertEqual(get_radar_hits(), 1, 'should have 1 radar hit')
    self.assertEqual(get_jenkins_hits(), 1, 'should have 1 jenkins hit')
    # cache should be primed
    # expecting a cache hit here
    response = make_request_with_redirects('https://jenkins.orbit.corp.entsec.com/product/product with spaces')
    self.assertEqual(response.status_code, 200, 'proxy should respond with 200 OK')
    self.assertEqual(get_radar_hits(), 1, 'should still have 1 radar hit')
    self.assertEqual(get_jenkins_hits(), 2, 'should now have 2 jenkins hits')
    # flush the cache for product
    response = make_request('https://jenkins.orbit.corp.entsec.com:9999/product/product with spaces', headers={'authorization': 'DUMMY_FLUSH_TOKEN'})
    self.assertEqual(response.status_code, 200, 'proxy should respond with 200 OK')
    # expecting cache miss here as we evicted the product
    response = make_request_with_redirects('https://jenkins.orbit.corp.entsec.com/product/product with spaces')
    self.assertEqual(response.status_code, 200, 'proxy should respond with 200 OK')
    self.assertEqual(get_radar_hits(), 2, 'should have 2 radar hits')
    self.assertEqual(get_jenkins_hits(), 3, 'should have 3 jenkins hits')
    # cache should be primed again
    # expecting a cache hit here
    response = make_request_with_redirects('https://jenkins.orbit.corp.entsec.com/product/product with spaces')
    self.assertEqual(response.status_code, 200, 'proxy should respond with 200 OK')
    self.assertEqual(get_radar_hits(), 2, 'should still have 2 radar hits')
    self.assertEqual(get_jenkins_hits(), 4, 'should now have 4 jenkins hit')

# All the tests in this class expect a redirect response from the proxy
class RedirectProxyTests(unittest.TestCase):
  def setUp(self):
    reset_jenkins_hits()
    reset_radar_hits()

  def test_that_proxy_adds_trailing_slash(self):
    response = make_request('https://jenkins.orbit.corp.entsec.com/product')
    self.assertEqual(response.status_code, 301, 'proxy should respond with 301 Moved permanently')
    self.assertEqual(
      response.headers['Location'],
      'https://jenkins.orbit.corp.entsec.com/product/',
      'proxy should add trailing slash'
    )
    self.assertEqual(get_radar_hits(), 0, 'should have no radar hits')
    self.assertEqual(get_jenkins_hits(), 0, 'should now have no jenkins hits')

  def test_that_proxy_redirects_on_non_normalised_products(self):
    response = make_request('https://jenkins.orbit.corp.entsec.com/product/Oh La%20La/trailing/garbage')
    self.assertEqual(response.status_code, 302, 'proxy should respond with 302 Found')
    self.assertEqual(
      response.headers['Location'],
      '/product/oh_la_la/trailing/garbage',
      'proxy should redirect to https location'
    )
    self.assertEqual(get_radar_hits(), 0, 'should have no radar hits')
    self.assertEqual(get_jenkins_hits(), 0, 'should now have no jenkins hits')

  def test_that_proxy_redirects_on_non_https_requests(self):
    response = make_request('http://jenkins.orbit.corp.entsec.com/product/dummy/trailing/garbage')
    self.assertEqual(response.status_code, 301, 'proxy should respond with 301 Moved permanently')
    self.assertEqual(
      response.headers['Location'],
      'https://jenkins.orbit.corp.entsec.com/product/dummy/trailing/garbage',
      'proxy should redirect to https location'
    )
    self.assertEqual(get_radar_hits(), 0, 'should have no radar hits')
    self.assertEqual(get_jenkins_hits(), 0, 'should now have no jenkins hits')


# All the tests in this class expect an error response from the proxy
class ErrorProxyTests(unittest.TestCase):
  def setUp(self):
    reset_jenkins_hits()
    reset_radar_hits()

  def test_that_proxy_errors_when_radar_errors(self):
    setRadarResponse(401, '{}')
    response = make_request('https://jenkins.orbit.corp.entsec.com/product/irrelevant/trailing/garbage')
    self.assertEqual(response.status_code, 500, 'proxy should respond with 500 Internal server error')
    self.assertEqual(get_radar_hits(), 1, 'should have 1 radar hit')
    self.assertEqual(get_jenkins_hits(), 0, 'should now have no jenkins hits')

  def test_that_proxy_errors_when_product_not_found_in_radar(self):
    setRadarResponse(404, '{}')
    response = make_request('https://jenkins.orbit.corp.entsec.com/product/non-existent/trailing/garbage')
    self.assertEqual(response.status_code, 404, 'proxy should respond with 404 Not found')
    self.assertEqual(get_radar_hits(), 1, 'should have 1 radar hit')
    self.assertEqual(get_jenkins_hits(), 0, 'should now have no jenkins hits')

  def test_that_proxy_errors_when_product_doesnt_have_server_in_radar(self):
    setRadarResponse(404, '{"Ip":null}')
    response = make_request('https://jenkins.orbit.corp.entsec.com/product/non-configured/trailing/garbage')
    self.assertEqual(response.status_code, 404, 'proxy should respond with 404 Not found')
    self.assertEqual(get_radar_hits(), 1, 'should have 1 radar hit')
    self.assertEqual(get_jenkins_hits(), 0, 'should now have no jenkins hits')


# Fire up the mock servers and run the tests
if __name__ == '__main__':
  MockJenkinsServer()
  MockRadarServer()
  unittest.main()
