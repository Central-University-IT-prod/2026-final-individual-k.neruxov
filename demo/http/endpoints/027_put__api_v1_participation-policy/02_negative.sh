curl -sS -i -X PUT "http://localhost:80/api/v1/participation-policy" \
  -H "Content-Type: application/json" \
  --data '{
  "maxConcurrentExperiments": 3,
  "cooldownSeconds": 60,
  "prioritizationStrategy": "OLDEST"
}'
