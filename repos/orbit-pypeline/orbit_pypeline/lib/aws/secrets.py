import boto3
import logging

logger = logging.getLogger('orbit-pypeline.aws')


def get_secret(secret_name):
    client = boto3.client("secretsmanager")
    get_secret_value_response = client.get_secret_value(
                SecretId=secret_name,
    )

    describe_secret_response = client.describe_secret(SecretId=secret_name)
    tags = describe_secret_response.get('Tags', [])
    username_tag_value = next((tag['Value'] for tag in tags if tag['Key'] == 'jenkins:credentials:username'), None)
    if not username_tag_value:
        raise ValueError(f"The username has no value or is missing.")
    return username_tag_value, get_secret_value_response["SecretString"]