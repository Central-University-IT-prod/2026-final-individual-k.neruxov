curl -sS -i -X PATCH "http://localhost:80/api/v1/metrics/{{METRIC_KEY}}" \
  -H "Content-Type: application/json" \
  --data '{
  "name": "patched metric"
}'
