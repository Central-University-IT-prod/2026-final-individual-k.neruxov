source demo/http/_state/auth.env
curl -sS -i -X GET "http://localhost:80/api/v1/learnings/similar?experimentId={{EXPERIMENT_ID_LEARNING}}&limit=5" \
  -H "Authorization: Bearer $EXPERIMENTER_TOKEN"
