curl -sS -i -X POST "http://localhost:80/api/v1/experiments/{{EXPERIMENT_ID_COMPLETE}}/complete" \
  -H "Content-Type: application/json" \
  --data '{
  "outcome": "NO_EFFECT",
  "comment": "done"
}'
