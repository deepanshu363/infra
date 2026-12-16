import logging, requests, os, time
import urllib.parse
from urllib3.exceptions import IncompleteRead
from requests.exceptions import ConnectionError, HTTPError, ChunkedEncodingError

logger = logging.getLogger('orbit-pypeline.avscan')


def upload(artifactoryRepoUrl, fileLocation, credentials, retries=3):
    urlWithBasename = artifactoryRepoUrl + "/" + os.path.basename(fileLocation)
    logger.info("Uploading " + fileLocation + " to " + urlWithBasename)
    uploadFile = open(fileLocation, 'rb')
    exception = None
    for Key, (username, password) in credentials.items():
        retry_count = 0
        while retry_count <= retries:
            try:
                logger.info(f"Trying to upload with user {username}")
                r = requests.put(urlWithBasename, data=uploadFile, auth=(username, password))
                r.raise_for_status()
                logger.debug("File " + fileLocation + " uploaded to " + urlWithBasename)
                return
            except Exception as e:
                logger.error(e)
                logger.info(f"Failed to upload with user {username}")
                exception = e
                if (isinstance(e, HTTPError)) and str(e.response.status_code).startswith('5'):
                    logger.warning(f"Retrying due to {e.response.status_code} Error")
                elif isinstance(e, ConnectionError):
                    logger.warning("Retrying due to IncompleteRead or Connection Error...")
                else:
                    break
                retry_count+=1
                time.sleep(3*retry_count) # Exponential Backoff strategy  
    raise exception
            
def download(artifactory_server, artifact_path, folder_location, credentials, retries=3):
    fileName = artifact_path.split("/")[-1]
    target = os.path.abspath(os.path.join(folder_location, fileName))
    url = artifactory_server.rstrip('/') + '/' + urllib.parse.quote(artifact_path).lstrip('/')
    logger.info("Downloading " + url + " to " + target)
    exception = None
    for Key, (username, password) in credentials.items():
        retry_count = 0
        while retry_count < retries:
            try:
                r = requests.get(url, auth=(username, password))
                r.raise_for_status()
                with open(target, 'wb') as f:
                    for chunk in r.iter_content(chunk_size=8192):
                        f.write(chunk)
                logger.debug("File " + fileName + " downloaded from " + url)
                return target
            except Exception as e:
                logger.error(e)
                logger.info(f"Failed to download with user {username}")
                exception = e
                if (isinstance(e, HTTPError)) and str(e.response.status_code).startswith('5'):
                    logger.warning(f"Retrying due to {e.response.status_code} Error")
                elif isinstance(e, (ConnectionError, IncompleteRead, ChunkedEncodingError)):
                    logger.warning(f"Retrying due to {str(type(e))} : {str(e)}")
                else:
                    break
                retry_count+=1
                time.sleep(3*retry_count) # Exponential Backoff strategy
    raise exception
