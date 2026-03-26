curl -sS -i -X PATCH "http://localhost:80/api/v1/users/{{USER_ID}}" \
  -H "Content-Type: application/json" \
  --data '{
  "displayName": "Patched Name"
}'
