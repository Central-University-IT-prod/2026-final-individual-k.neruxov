source demo/http/_state/auth.env
curl -sS -i -X POST "http://localhost:80/api/v1/feature-flags" \
  -H "Authorization: Bearer $EXPERIMENTER_TOKEN" \
  -H "Content-Type: application/json" \
  --data '{
  "key": "{{NEW_FLAG_KEY}}",
  "valueType": "STRING",
  "defaultValue": "default",
  "description": "demo"
}'
