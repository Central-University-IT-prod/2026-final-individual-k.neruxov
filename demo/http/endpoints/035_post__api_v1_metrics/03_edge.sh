source demo/http/_state/auth.env
curl -sS -i -X POST "http://localhost:80/api/v1/metrics" \
  -H "Authorization: Bearer $EXPERIMENTER_TOKEN" \
  -H "Content-Type: application/json" \
  --data '{
  "key": "{{NEW_METRIC_KEY}}",
  "name": "new metric",
  "aggregation": "COUNT",
  "eventTypeKey": "{{EVENT_TYPE_KEY}}"
}'
