import os
import os.path
import requests
import pandas as pd

token = os.getenv('RADAR_TOKEN', None)
assert token is not None, "Provide auth token as env var RADAR_TOKEN."

if not os.path.exists('cache'):
    os.makedirs('cache')

if not os.path.exists('cache/radar'):
    os.makedirs('cache/radar')

print('Getting list of images...')
response = requests.get(
    'https://radar-dev.orbit.corp.entsec.com:8080/v1/api/dockerImage/images?productName=',
    headers={
        'Authorization': f'Bearer {token}'
    }
)
response.raise_for_status()
data = response.json()
images = list(map(lambda x: x['Image'], data))
df = pd.DataFrame(images)
df.columns = ['Image']
df.sort_values('Image', inplace=True)
df.to_csv('cache/radar/prod-images.csv', index=False)
