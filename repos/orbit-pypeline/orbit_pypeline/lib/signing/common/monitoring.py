from orbit_pypeline.lib.radar.common import request


def add_signing(build_record_id, certificate_identity, tool, timestamp_server, file_name, build_node, status, message=None):
    return request.post('buildsigning/create', {
        'BuildRecordId': build_record_id,
        'CertificateIdentity': certificate_identity,
        'Tool': tool,
        'TimestampServer': timestamp_server,
        'FileName': file_name,
        'BuildNode': build_node,
        'Status': status,
        'Message': message,
    })
