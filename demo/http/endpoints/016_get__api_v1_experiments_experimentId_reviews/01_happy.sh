source demo/http/_state/auth.env
curl -sS -i -X GET "http://localhost:80/api/v1/experiments/{{EXPERIMENT_ID_IN_REVIEW}}/reviews" \
  -H "Authorization: Bearer $EXPERIMENTER_TOKEN"
