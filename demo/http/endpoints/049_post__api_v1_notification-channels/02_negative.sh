curl -sS -i -X POST "http://localhost:80/api/v1/notification-channels" \
  -H "Content-Type: application/json" \
  --data '{
  "name": "{{NEW_CHANNEL_NAME}}",
  "channelType": "SLACK",
  "config": {
    "webhookUrl": "https://hooks.slack.com/services/T00/B00/new"
  }
}'
