source demo/http/_state/auth.env
curl -sS -i -X POST "http://localhost:80/api/v1/experiments/{{EXPERIMENT_ID_REVIEW}}/reviews" \
  -H "Authorization: Bearer $APPROVER_TOKEN" \
  -H "Content-Type: application/json" \
  --data '{
  "decision": "APPROVED",
  "comment": "ok"
}'
