source demo/http/_state/auth.env
curl -sS -i -X PATCH "http://localhost:80/api/v1/feature-flags/{{FLAG_KEY}}" \
  -H "Authorization: Bearer $EXPERIMENTER_TOKEN" \
  -H "Content-Type: application/json" \
  --data '{
  "defaultValue": "patched-default"
}'
