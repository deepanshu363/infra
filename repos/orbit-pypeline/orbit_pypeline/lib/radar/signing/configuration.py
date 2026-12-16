from orbit_pypeline.lib.radar.common import request


def get_all():
    return request.get('signing/all')


def get_certificate_from_name(name):
    return request.get('signing/certificate?Name=' + name, None)


def get_service_from_type(sign_type):
    return request.get('signing/service?Type=' + sign_type, None)


def get_sign_type(sign_type):
    return request.get('signing/type?Name=' + sign_type, None)


def get_signing_configuration_values(sign_type, config, custom_cert=None):
    payload = {
        "Type" : sign_type,
        "Config" : config
    }
    if custom_cert:
        payload['CustomCert'] = custom_cert
    return request.get('signing/configuration', payload)
