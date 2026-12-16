from orbit_pypeline.lib.common import command
from orbit_pypeline.lib.radar.common import request


def get(payload, silent=False):
    return request.get('CostCenter/get', payload, silent)
