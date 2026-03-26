source demo/http/_state/auth.env
curl -sS -i -X POST "http://localhost:80/api/v1/learnings" \
  -H "Authorization: Bearer $EXPERIMENTER_TOKEN" \
  -H "Content-Type: application/json" \
  --data '{
  "experimentId": "{{EXPERIMENT_ID_LEARNING_CREATE}}",
  "hypothesis": "new hyp",
  "notes": "new notes",
  "tags": [
    "demo"
  ]
}'
