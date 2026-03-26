source demo/http/_state/auth.env
curl -sS -i -X GET "http://localhost:80/api/v1/event-types/{{EVENT_TYPE_KEY}}" \
  -H "Authorization: Bearer $EXPERIMENTER_TOKEN"
