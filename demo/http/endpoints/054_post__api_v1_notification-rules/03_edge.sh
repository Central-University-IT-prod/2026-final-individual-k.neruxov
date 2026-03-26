source demo/http/_state/auth.env
curl -sS -i -X POST "http://localhost:80/api/v1/notification-rules" \
  -H "Authorization: Bearer $ADMIN_TOKEN" \
  -H "Content-Type: application/json" \
  --data '{
  "name": "{{NEW_RULE_NAME}}-bad",
  "triggerEvents": [],
  "channelIds": [
    "{{CHANNEL_ID}}"
  ]
}'
