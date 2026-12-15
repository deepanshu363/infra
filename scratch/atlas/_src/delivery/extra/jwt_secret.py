import os
import base64

# Use this script to generate a jwt secret
# for the group_vars/*/secrets.yml files.
random_bytes = os.urandom(256)
encoded_bytes = base64.b64encode(random_bytes)
print(encoded_bytes.decode('utf-8'))
