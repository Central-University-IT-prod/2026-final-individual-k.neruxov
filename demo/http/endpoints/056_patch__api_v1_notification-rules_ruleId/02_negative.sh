curl -sS -i -X PATCH "http://localhost:80/api/v1/notification-rules/{{RULE_ID}}" \
  -H "Content-Type: application/json" \
  --data '{
  "enabled": false
}'
