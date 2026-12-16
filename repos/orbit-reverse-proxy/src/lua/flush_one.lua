local function oops (message, err)
  local cjson = require("cjson")
  ngx.log(ngx.STDERR, message, '. ', err)
  ngx.status = 500
  ngx.say(cjson.encode({
    message = message,
    error = err
  }))
  return ngx.exit(500)
end

local auth = ngx.req.get_headers()["Authorization"]

if auth ~= '${FLUSH_TOKEN}' then
  ngx.status = 401
  ngx.say('{"error":"unauthorised"}')
  return ngx.exit(401)
end

-- to obtain the product name
-- strip the first 9 characters which are "/product/"
-- then take everything until the following slash
local product = string.sub(ngx.var.request_uri, 10)
local match = string.find(product, '/')
if match ~= nil and match > 0 then
  product = string.sub(product, 0, match - 1)
end
-- replace spaces with underscores
product = string.gsub(product, '%%20', '_')

ngx.log(ngx.STDERR, 'Request to flush for product ' .. product)

local memcached = require "resty.memcached"
local memc, err = memcached:new()
if not memc then
  return oops("Failed to instantiate memcached", err)
end

memc:set_timeout(1000)

local ok, err = memc:connect("memcached.service", 11211)
if not ok then
  return oops("Failed to connect to memcached", err)
end

local ok, err = memc:delete(product)
if not ok and err ~= 'NOT_FOUND' then
  return oops("Failed to flush product", err)
end

ngx.log(ngx.STDERR, 'Flushed cache for product ' .. product)
ngx.status = 200
ngx.say('{}')
return ngx.exit(200)
