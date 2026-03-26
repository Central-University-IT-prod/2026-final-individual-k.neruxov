source demo/http/_state/auth.env
curl -sS -i -X POST "http://localhost:80/api/v1/metrics/{{METRIC_KEY_ARCHIVE}}/archive" \
  -H "Authorization: Bearer $EXPERIMENTER_TOKEN"
