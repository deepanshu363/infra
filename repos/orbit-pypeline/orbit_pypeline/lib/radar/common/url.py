from orbit_pypeline.lib.common import env


def geturl(endpoint = ''):
    e = env.getenv()
    if e in ('prd', 'prod'):
        return 'https://radar.orbit.corp.entsec.com:8080/v1/api/' + endpoint
    elif e == 'dev' or e == 'qa':
        return 'https://radar-' + e + '.orbit.corp.entsec.com:8080/v1/api/' + endpoint
    else:
        raise ValueError(
            'Unsupported Radar environment. ' +
            'Must be one of "dev", "qa" or "prod" but found "{}".'.format(e)
        )
