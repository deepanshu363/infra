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
  ngx.say('{"error":"401", "message":"unauthorised"}')
  return ngx.exit(401)
end

ngx.log(ngx.STDERR, 'Flushing cache...')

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

local ok, err = memc:flush_all()
if not ok then
  return oops("Failed to flush all", err)
end

ngx.log(ngx.STDERR, 'Flushed cache...')
ngx.status = 200
ngx.say('{}')
return ngx.exit(200)
