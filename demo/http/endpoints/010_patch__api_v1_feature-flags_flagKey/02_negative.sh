curl -sS -i -X PATCH "http://localhost:80/api/v1/feature-flags/{{FLAG_KEY}}" \
  -H "Content-Type: application/json" \
  --data '{
  "defaultValue": "patched-default"
}'
