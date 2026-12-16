from orbit_pypeline.lib.radar.configuration import build_configuration
import os

values = None
def get_value(key):
    global values
    if values is None:
        values = build_configuration.get_values_for_group('ORBIT_PYPELINE')
    if not key in values:
        raise IndexError(f"Configuration value '{key}' not found in Radar.")
    return values[key]


def get_env_or_value(key: str):
    return os.environ[key] if os.getenv(key, False) else get_value(key)