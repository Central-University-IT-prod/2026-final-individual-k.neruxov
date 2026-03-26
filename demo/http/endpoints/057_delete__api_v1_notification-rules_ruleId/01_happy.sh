source demo/http/_state/auth.env
curl -sS -i -X DELETE "http://localhost:80/api/v1/notification-rules/{{RULE_ID_DELETE}}" \
  -H "Authorization: Bearer $ADMIN_TOKEN"
