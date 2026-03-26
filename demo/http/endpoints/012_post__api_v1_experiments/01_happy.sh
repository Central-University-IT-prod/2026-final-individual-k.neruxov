source demo/http/_state/auth.env
curl -sS -i -X POST "http://localhost:80/api/v1/experiments" \
  -H "Authorization: Bearer $EXPERIMENTER_TOKEN" \
  -H "Content-Type: application/json" \
  --data '{
  "flagKey": "{{NEW_FLAG_EXP_KEY}}",
  "name": "exp-create-395c2740",
  "audiencePercentage": 1.0,
  "variants": [
    {
      "name": "control",
      "value": "control",
      "weight": 0.5,
      "isControl": true
    },
    {
      "name": "treatment",
      "value": "treatment",
      "weight": 0.5,
      "isControl": false
    }
  ]
}'
