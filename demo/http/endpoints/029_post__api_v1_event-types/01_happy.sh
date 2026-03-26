source demo/http/_state/auth.env
curl -sS -i -X POST "http://localhost:80/api/v1/event-types" \
  -H "Authorization: Bearer $EXPERIMENTER_TOKEN" \
  -H "Content-Type: application/json" \
  --data '{
  "key": "{{NEW_EVENT_TYPE_KEY}}",
  "name": "new event type",
  "eventKind": "BUSINESS",
  "requiresExposure": false
}'
