local function oops (message, code, page)
  ngx.log(ngx.STDERR, message)
  ngx.header['content-type'] = 'text/html'
  ngx.status = code
  ngx.print(ngx.location.capture(page).body)
  return ngx.exit(code)
end

-- to obtain the product name
-- strip the first 9 characters which are '/product/'
-- then take everything until the following slash
local product = string.sub(ngx.var.request_uri, 10)
local match = string.find(product, '/')
if match ~= nil and match > 0 then
  product = string.sub(product, 0, match - 1)
end

ngx.log(ngx.STDERR, 'Request for product ' .. product)

-- if the product name is not lowercase or contains spaces,
-- respond with a redirect to the correct version of the url
if string.lower(product) ~= product or string.find(product, '%%20') then
  local uri_tail = string.sub(ngx.var.request_uri, 10 + string.len(product))
  local canonical_product = string.gsub(string.lower(product), '%%20', '_')
  local canonical_url = '/product/' .. canonical_product .. uri_tail
  ngx.log(ngx.STDERR, 'Product not lowercase, redirecting to ' .. canonical_url)
  return ngx.redirect(canonical_url)
end

-- load memcached module and fail on error
local memcached = require 'resty.memcached'
local memc, err = memcached:new()
if not memc then
  return oops('Failed to instantiate memcached: ' .. err, 500, '/memcached_error')
end

-- set communication timeout to memcached to 1 second
memc:set_timeout(1000)

-- connect to memcached server and fail on error
local ok, err = memc:connect('memcached.service', 11211)
if not ok then
  return oops('Failed to connect to memcached: ' .. err, 500, '/memcached_error')
end

-- try to load the IP of the product from memcached
local result, flags, err = memc:get(product)
if err then
  return oops('Failed to query memcached: ' .. err, 500, '/memcached_error')
end

-- if we don't have an entry in memcached for the product,
-- we need to query radar to get the product's IP
if not result then
  ngx.log(ngx.STDERR, 'Cache miss for product ' .. product)
  -- send a request to radar
  local radar_res = ngx.location.capture('/radar')
  if radar_res.status == 200 then
    -- parse the json from the radar response
    local cjson = require('cjson')
    local json = cjson.decode(radar_res.body)
    if json.Ip == cjson.null then
      return oops('No Ip found for product ' .. product, 404, '/no_server')
    else
      result = json.Ip
      -- store the data for 4 hours (14400 seconds)
      local ok, err = memc:set(product, json.Ip, 14400)
      if not ok then
        return oops('Failed to save Ip to memcached: ' .. err, 500, '/memcached_error')
      end
    end
  elseif radar_res.status == 404 then
    return oops('Product not found ' .. product, 404, '/no_product')
  else
    return oops('Radar error while looking up product ' .. product, 500, '/radar_error')
  end
end

-- set the keepalive, so that the memcached
-- connection can be reused again later
local ok, err = memc:set_keepalive(10000, 100)
if not ok then
  return oops('Failed to set keepalive for memcached: ' .. err, 500, '/memcached_error')
end

-- set the nginx variable with the target IP address
-- this will be picked up by proxy_pass directive in proxy.conf
ngx.var.target_ip = result
