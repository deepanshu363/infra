from orbit_pypeline.lib.common import config

def get_url(endpoint):
    url = config.get_env_or_value('SIGNING_SERVICE_API_BASE')
    return f"{url}/{endpoint}"
