curl -sS -i -X POST "http://localhost:80/api/v1/decide" \
  -H "Content-Type: application/json" \
  --data '{
  "subjectId": "{{SUBJECT_ID}}",
  "flagKeys": [
    "{{FLAG_KEY_DECIDE}}"
  ],
  "attributes": {}
}'
