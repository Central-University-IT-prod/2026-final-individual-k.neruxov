source demo/http/_state/auth.env
curl -sS -i -X GET "http://localhost:80/api/v1/experiments/{{EXPERIMENT_ID_REPORT}}/report?from=2026-02-25T13:26:17.682537Z&to=2026-02-23T13:26:17.682529Z&interval=DAY" \
  -H "Authorization: Bearer $EXPERIMENTER_TOKEN"
