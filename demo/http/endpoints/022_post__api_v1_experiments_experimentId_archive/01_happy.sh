source demo/http/_state/auth.env
curl -sS -i -X POST "http://localhost:80/api/v1/experiments/{{EXPERIMENT_ID_ARCHIVE}}/archive" \
  -H "Authorization: Bearer $EXPERIMENTER_TOKEN"
