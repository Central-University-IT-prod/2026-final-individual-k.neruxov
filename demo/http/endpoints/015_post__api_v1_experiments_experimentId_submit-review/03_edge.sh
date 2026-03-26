source demo/http/_state/auth.env
curl -sS -i -X POST "http://localhost:80/api/v1/experiments/{{EXPERIMENT_ID_IN_REVIEW}}/submit-review" \
  -H "Authorization: Bearer $EXPERIMENTER_TOKEN"
