source demo/http/_state/auth.env
curl -sS -i -X POST "http://localhost:80/api/v1/experiments/{{EXPERIMENT_ID_IN_REVIEW}}/reviews" \
  -H "Authorization: Bearer $VIEWER_TOKEN" \
  -H "Content-Type: application/json" \
  --data '{
  "decision": "APPROVED",
  "comment": "not allowed"
}'
