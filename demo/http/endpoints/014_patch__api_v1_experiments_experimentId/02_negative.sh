curl -sS -i -X PATCH "http://localhost:80/api/v1/experiments/{{EXPERIMENT_ID_PATCH}}" \
  -H "Content-Type: application/json" \
  --data '{
  "description": "patched again"
}'
