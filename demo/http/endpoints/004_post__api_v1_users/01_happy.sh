source demo/http/_state/auth.env
curl -sS -i -X POST "http://localhost:80/api/v1/users" \
  -H "Authorization: Bearer $ADMIN_TOKEN" \
  -H "Content-Type: application/json" \
  --data '{
  "email": "{{NEW_USER_EMAIL}}",
  "password": "testpass123",
  "displayName": "New User",
  "role": "VIEWER"
}'
