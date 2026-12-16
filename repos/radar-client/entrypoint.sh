#!/bin/sh

# Load the `.env` file and iterate over all VITE_ variables.
# If an envronment variable with this name exists use its value.
# Otherwise use the default from the `.env` file.
# Serialize all the key value pairs as JSON to `index.html`.
OUTPUT='{'
for LINE in $(cat .env | grep VITE_); do
  NAME=$(echo $LINE | sed 's/=.*$//')
  VALUE=$(echo $LINE | sed 's/^.*=//')
  OVERRIDE=$(eval echo \$$NAME)
  if [ -n "$OVERRIDE" ]; then
    VALUE="$OVERRIDE"
  fi
  OUTPUT=$OUTPUT"\"$NAME\":\"$VALUE\","
done
OUTPUT=$(echo "$OUTPUT" | sed 's/,$//')
OUTPUT="$OUTPUT}"

# Substitute the placeholder with the computed configuration
sed -i "s@\"import_meta_env_placeholder\"@$OUTPUT@" index.html

# Call the entrypoint from the parent
# nginx image to start the server
/docker-entrypoint.sh "$@"
