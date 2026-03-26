curl -sS -i -X POST "http://localhost:80/api/v1/sessions" \
  -H "Content-Type: application/json" \
  --data '{
  "email": "user@example.com",
  "password": "lotty_rules123"
}'
