source demo/http/_state/auth.env
curl -sS -i -X GET "http://localhost:80/api/v1/approver-groups/{{EXPERIMENTER_ID}}" \
  -H "Authorization: Bearer $ADMIN_TOKEN"
