import os
import os.path
import pandas as pd
import requests

username = os.getenv('ARTIFACTORY_USERNAME', None)
assert username is not None, "Provide username as env var ARTIFACTORY_USERNAME."
password = os.getenv('ARTIFACTORY_PASSWORD', None)
assert password is not None, "Provide password as env var ARTIFACTORY_PASSWORD."

if not os.path.exists('cache'):
    os.makedirs('cache')

if not os.path.exists('cache/artifactory'):
    os.makedirs('cache/artifactory')

BASE_URL = 'http://artifactory.trellix.com/artifactory/api/storage/orbit-docker-local/'

print('Getting root folder...')
response = requests.get(BASE_URL, auth=(username, password))
response.raise_for_status()
data = response.json()
folders = list(map(lambda i: i['uri'], filter(lambda i: i['folder'] and i['uri'] != '/.jfrog', data['children'])))
print(f'Received {len(folders)} folders.')

for folder in folders:
    csv_file = f'cache/artifactory{folder}.csv'
    if os.path.isfile(csv_file):
        print(f'Already have "{csv_file}".')
    else:
        print(f'Downloading data for folder "{folder}".')
        response = requests.get(f'{BASE_URL}{folder}?list&deep=1', auth=(username, password))
        response.raise_for_status()
        data = response.json()
        files = data['files']
        df = pd.DataFrame(files)
        if not df.empty:
            df.drop(columns=['sha1', 'sha2', 'lastModified', 'folder'], inplace=True)
            df.to_csv(csv_file)
