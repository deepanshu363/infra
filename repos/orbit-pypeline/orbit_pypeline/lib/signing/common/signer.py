import bsdiff4
import subprocess
import os
import requests
import logging
import errno
import math
import time
import uuid
from http import HTTPStatus
from requests.auth import HTTPBasicAuth
from requests.exceptions import HTTPError, ChunkedEncodingError
from orbit_pypeline.lib.common.auth import get_credentials_from_environment
from orbit_pypeline.lib.common.proxy_exceptions import no_proxy, use_proxy
from orbit_pypeline.lib.signing.common import monitoring, config
from orbit_pypeline.lib.signing.common.exceptions import SigningError


logger = logging.getLogger('orbit-pypeline')


FAILED_SIGNING_STATUS_LIST = [
    'failed', 'error'
]
SIGNING_STATUS_LIST = [
    'complete', 'queued', *FAILED_SIGNING_STATUS_LIST
]


def filesExist(files):
    """Checks if a list of files exists on the system

    :param files: The list of files
    :type files: List
    """

    for file in files:
        logger.debug("Checking if location exists and is a file: " + file)
        if not os.path.exists(file) or not os.path.isfile(file):
            raise FileNotFoundError(errno.ENOENT, os.strerror(errno.ENOENT), file)


def executeCmd(commands):
    success = False
    process = None
    for command in commands:
        logger.debug("Executing command: " + command["Command"])
        process = subprocess.run(command["Command"], shell=True)
        if process.returncode == 0:
            success = True
            for file in command["FileName"]:
                monitoring.add_signing(command["BuildRecordId"], command["CertificateIdentity"], command["Tool"], command["TimestampServer"], file, command["BuildNode"], "Success")
            break
        logger.info("Failed to sign files. Exit code: " + str(process.returncode))

    if not success and process:
        failure_message = "Failed to sign files. The process returned exit code " + str(process.returncode)
        for command in commands:
            for file in command["FileName"]:
                monitoring.add_signing(command["BuildRecordId"], command["CertificateIdentity"], command["Tool"], command["TimestampServer"], file, command["BuildNode"], "Failure", failure_message)
        raise RuntimeError(failure_message)

    logger.info("Successfully signed files.")


def get_signing_server_credentials():
    """Fetches the Signing Server credentials from the environment

    :returns: a tuple with username and password for the Orbit Signing Service
    """
    return get_credentials_from_environment('SIGNING_SERVICE_USERNAME', 'SIGNING_SERVICE_PASSWORD')


def upload_part(url, data, retry_count=3):
    retries = 0
    while retries < retry_count:
        response = requests.put(url, data=data, proxies=use_proxy())
        if response.status_code == HTTPStatus.OK:
            return response
        else:
            retries+=1
    raise SigningError("Error Uploading File Part", status_code=response.status_code, resp_content=str(response.content))


def finalize_upload(upload_id: str, key: str, parts_info: dict) -> object:
    """Finalizes And Completes the Multipart Upload Process for a given file being uploaded to S3

    :param upload_id: The Upload ID returned by the CreateMultiPartUpload Call to an AWS S3 bucket
    :param key: The key at which the object is being uploaded to the S3 bucket
    :param parts_info: The list of object consisting of part number and their ETags
    :returns: a Requests response object
    """
    username, password = get_signing_server_credentials()
    url = config.get_url(f'finalize/{upload_id}')
    body = {
        'parts_info' : parts_info,
        'key' : key
    }
    logger.debug(f"Finalizing Upload with body : {str(body)}")
    return requests.post(url, json=body, proxies=no_proxy(), headers={"Content-Type": "application/json"}, auth=HTTPBasicAuth(username, password))


def upload_file(upload_dict: dict, file: str) -> object:
    """Uploads the given file to a URL

    :param upload_dict: The dictionary variable containing the upload information.
    :param file: The file to upload
    :returns: a Requests response object
    """
    logger.debug(f"Upload object : {str(upload_dict)}")
    presigned_urls = upload_dict['Parts']
    sorted_urls = sorted(presigned_urls, key = lambda x : x['partNumber'])
    parts_info = {'Parts': []}
    with open(file, 'rb') as f:
        part_index = 1
        while True:
            data = f.read(5 * 1024 * 1024)  # 5 MB chunks
            if not data:
                break
            part_presigned_url = sorted_urls[part_index - 1]['signedUrl']
            response = upload_part(url=part_presigned_url, data=data)
            parts_info['Parts'].append({
                'PartNumber': part_index,
                'ETag': response.headers['ETag']
            })
            part_index += 1
    return finalize_upload(upload_id=upload_dict['UploadId'], key=upload_dict['Key'], parts_info=parts_info)


def create_signing_request(sign_type: str, sign_cert: str, files: list, build_record_id: str, build_node: str, remove_existing_signatures: bool=False) -> dict:
    """Creates a group signing request and uploads all the files to the signing service to be signed

    :param sign_type: The type of Signing to do
    :param sign_cert: The Certifacte to use to Sign
    :param files: The list of files to be signed
    :param build_record_id: The Build Record ID of the build
    :param build_node: The build node id

    :returns: A dict object with the group id and the files with their respective ids
    """
    group = "new"
    return_val = {
        'files' : []
    }
    username, password = get_signing_server_credentials()
    for file in files:
        filename = os.path.basename(file)
        filepath = os.path.abspath(file)
        file_size = os.path.getsize(filepath)
        number_of_parts = math.ceil(file_size / (5 * 1024 * 1024)) # 5 MB chunks
        url = config.get_url(f"create/{group}/{sign_type}/{sign_cert}")
        headers = {
            'BuildRecordId' : str(build_record_id),
            'BuildNode'     : str(build_node)
        }
        body = {
            "filename" : filename,
            "parts" : number_of_parts,
            "removeExistingSignatures": remove_existing_signatures,
        }
        logger.info(f"Creating signing request for {file} using {sign_type} signing with the {sign_cert} certificate.")
        create_response = requests.put(url, proxies=no_proxy(), headers=headers, json=body, verify=True, auth=HTTPBasicAuth(username, password))
        if create_response.status_code == HTTPStatus.OK:
            data = create_response.json()
            group = data['group']
            upload_dict = data['upload']
            logger.debug(f"Uploading {file} in {number_of_parts} parts.")
            upload_response = upload_file(upload_dict, file)
            if upload_response.status_code!=HTTPStatus.OK:
                raise SigningError(f"Failed to upload file : {file}", status_code=upload_response.status_code, resp_content=str(upload_response.content))
            if not return_val.get('group'):
                return_val['group'] = group
            return_val['file_difference'] = data['file_difference']
            return_val['files'].append({ 'filename': filename, 'filepath': filepath, 'id' : data['id']})
        else:
            logger.error("Status code : %s" % create_response.status_code)
            logger.error("Received response = %s" % create_response.content)
            raise SigningError("Error Creating Signing Request", status_code=create_response.status_code,  resp_content=str(create_response.content))
    return return_val


def request_with_retry_on_timeout(url, proxies=None, auth=None, headers=None, timeout=10, max_retries=5, backoff_factor=1):
    for attempt in range(1, max_retries + 1):
        try:
            response = requests.get(url, timeout=timeout, proxies=proxies, auth=auth, headers=headers)
            return response  # Success
        except requests.exceptions.Timeout:
            if attempt == max_retries:
                logger.warning(f"{url} : Max retries reached. Request timed out.")
                raise
            wait = backoff_factor * (2 ** (attempt - 1))
            logger.debug(f"Timeout on attempt {attempt}. Retrying in {wait} seconds...")
            time.sleep(wait)
        except Exception as e:
            logger.error(f"Non-timeout error: {e}")
            raise


def get_signing_status(group: str) -> tuple:
    """Get the status of the signing request using the group id

    :param group: The group id
    :returns: the overall status of the group and the status of individual files in the group
    :rtype: str, list of objects
    """

    url = config.get_url(f"status/{group}")
    username, password = get_signing_server_credentials()
    response = request_with_retry_on_timeout(url, proxies=no_proxy(), auth=HTTPBasicAuth(username, password), backoff_factor=2, max_retries=15)
    if response.status_code == HTTPStatus.OK:
        return response.json()['status'].lower(), response.json()['requests']
    else:
        logger.error("Status code : %s" % response.status_code)
        logger.error("Received response = %s" % response.content)
        raise SigningError("Error getting Signing Request status", status_code=response.status_code,  resp_content=response.content)



def download_signed_file(url:str, filepath:str, file_difference:bool, retries:int=3) -> str:
    """Downloads a signed file from the Signing Service

    :param url: The url of the file to be downloaded.
    :param filepath: The download location
    :param file_difference: Boolean value ot check if are downloading the entire file or a difference
    :returns: the path of the downloaded file.
    :rtype: str
    """

    retry_count = 0
    r = None
    patch_file = 'file_delta_'+str(uuid.uuid4())
    while retry_count < retries:
        try:
            r = requests.get(url, proxies=use_proxy())
            r.raise_for_status()
            try:
                if file_difference:
                    with open(patch_file, 'wb') as f:
                        f.write(r.content)
                    bsdiff4.file_patch_inplace(filepath, patch_file)
                else:
                    with open(filepath, 'wb') as f:
                        for chunk in r.iter_content(chunk_size=8192):
                            f.write(chunk)
                return filepath
            except Exception as e:
                raise e
            finally:
                if os.path.exists(patch_file):
                    os.remove(patch_file)
        except Exception as e:
            logger.error(e)
            if (isinstance(e, HTTPError)) and str(e.response.status_code).startswith('5'):
                logger.warning(f"Retrying due to {e.response.status_code} Error")
            elif isinstance(e, (ConnectionError, ChunkedEncodingError)):
                logger.warning(f"Retrying due to {str(type(e))} : {str(e)}")
            else:
                break
            retry_count+=1
            time.sleep(3*retry_count) # Exponential Backoff strategy
    raise SigningError("Error Downloading Signed File", status_code=r.status_code,  resp_content=r.content)
