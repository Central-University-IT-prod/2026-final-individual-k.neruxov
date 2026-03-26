curl -sS -i -X POST "http://localhost:80/api/v1/notification-rules" \
  -H "Content-Type: application/json" \
  --data '{
  "name": "{{NEW_RULE_NAME}}",
  "triggerEvents": [
    "EXPERIMENT_STARTED"
  ],
  "channelIds": [
    "{{CHANNEL_ID}}"
  ]
}'
