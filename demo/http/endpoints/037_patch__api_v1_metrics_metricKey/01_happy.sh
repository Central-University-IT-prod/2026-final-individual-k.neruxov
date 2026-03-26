source demo/http/_state/auth.env
curl -sS -i -X PATCH "http://localhost:80/api/v1/metrics/{{METRIC_KEY}}" \
  -H "Authorization: Bearer $EXPERIMENTER_TOKEN" \
  -H "Content-Type: application/json" \
  --data '{
  "name": "patched metric"
}'
