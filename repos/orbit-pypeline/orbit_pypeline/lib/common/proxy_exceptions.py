def no_proxy():
    proxies = {
        "http": None,
        "https": None,
        "HTTP": None,
        "HTTPS": None
    }
    return proxies


def use_proxy():
    proxies = {
        "http": "http://proxy.ess.gslb.entsec.com:9090",
        "https": "http://proxy.ess.gslb.entsec.com:9090",
        "HTTP": "http://proxy.ess.gslb.entsec.com:9090",
        "HTTPS": "http://proxy.ess.gslb.entsec.com:9090"
    }
    return proxies
