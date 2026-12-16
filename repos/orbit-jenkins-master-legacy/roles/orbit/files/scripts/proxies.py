
def no_proxy():
    return {
        "http": "",
        "https": "",
    }

def use_proxy():
    return {
        "http": "http://proxy.ess.gslb.entsec.com:9090",
        "https": "http://proxy.ess.gslb.entsec.com:9090",
    }
