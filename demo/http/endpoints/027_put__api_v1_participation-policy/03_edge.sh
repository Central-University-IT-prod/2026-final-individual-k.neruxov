source demo/http/_state/auth.env
curl -sS -i -X PUT "http://localhost:80/api/v1/participation-policy" \
  -H "Authorization: Bearer $ADMIN_TOKEN" \
  -H "Content-Type: application/json" \
  --data '{
  "maxConcurrentExperiments": 0,
  "cooldownSeconds": 60,
  "prioritizationStrategy": "OLDEST"
}'
