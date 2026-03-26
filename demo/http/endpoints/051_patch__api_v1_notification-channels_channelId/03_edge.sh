source demo/http/_state/auth.env
curl -sS -i -X PATCH "http://localhost:80/api/v1/notification-channels/{{UNKNOWN_UUID}}" \
  -H "Authorization: Bearer $ADMIN_TOKEN" \
  -H "Content-Type: application/json" \
  --data '{
  "enabled": false
}'
