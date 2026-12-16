from orbit_pypeline.lib.common import auth
from orbit_pypeline.lib.aws import secrets
import logging

logger = logging.getLogger('orbit-pypeline.artifactory')


def get(credentialId, instance_name):
    credentials = {}
    logger.info("Checking if product has the necessary credentials in Secrets manager")
    try:
        awsUsername, awsPassword = secrets.get_secret(credentialId)
        credentials['awsCredentials'] = (awsUsername, awsPassword)
        logger.info(f"Obtained user {awsUsername}")
    except Exception as e:
        logger.warning("Could not obtain product credential from AWS Secrets manager")

        logger.error(e)

    username, password = auth.get_credentials_from_environment(f"ARTIFACTORY_USERNAME_{instance_name}", f"ARTIFACTORY_PASSWORD_{instance_name}")
    credentials['orbitCredentials'] = (username, password)

    return credentials

    