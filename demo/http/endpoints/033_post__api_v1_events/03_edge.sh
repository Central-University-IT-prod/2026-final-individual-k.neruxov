curl -sS -i -X POST "http://localhost:80/api/v1/events" \
  -H "Content-Type: application/json" \
  --data '{
  "events": [
    {
      "eventId": "{{EVENT_ID}}",
      "eventTypeKey": "{{EVENT_TYPE_KEY}}",
      "decisionId": "{{DECISION_ID}}",
      "timestamp": "2026-02-24T13:26:17.682515Z",
      "properties": {}
    },
    {
      "eventId": "{{EVENT_ID}}",
      "eventTypeKey": "{{EVENT_TYPE_KEY}}",
      "decisionId": "{{DECISION_ID}}",
      "timestamp": "2026-02-24T13:26:17.682518Z",
      "properties": {}
    }
  ]
}'
