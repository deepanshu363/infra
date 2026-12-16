-- to obtain the product name
-- strip the first 9 characters which are "/product/"
-- then take everything until the following slash
local product = string.sub(ngx.var.request_uri, 10)
local match = string.find(product, '/')
if match ~= nil and match > 0 then
  product = string.sub(product, 0, match - 1)
end

ngx.log(ngx.STDERR, 'Looking up product ' .. product)

-- [PDSBUIL-413] Replace underscores with spaces before querying radar
product = string.gsub(product, '_', '%%20')

-- set the nginx variable with the product name
-- this will be picked up by proxy_pass directive in proxy.conf
-- in order to send the query to radar
ngx.var.product = '${RADAR_URL}/api/product/getProductByShortName?shortName=' .. product
