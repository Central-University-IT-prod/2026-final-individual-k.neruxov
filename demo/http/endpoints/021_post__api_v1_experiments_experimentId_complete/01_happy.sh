source demo/http/_state/auth.env
curl -sS -i -X POST "http://localhost:80/api/v1/experiments/{{EXPERIMENT_ID_COMPLETE}}/complete" \
  -H "Authorization: Bearer $EXPERIMENTER_TOKEN" \
  -H "Content-Type: application/json" \
  --data '{
  "outcome": "NO_EFFECT",
  "comment": "done"
}'
