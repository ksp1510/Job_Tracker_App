#!/usr/bin/env bash
# Keeps the Pi's current public IP on the Atlas project's access list.
# Run from cron every 10 minutes. Settings: deploy/pi/atlas-sync.env (see atlas-sync.env.example).
# Adds the new IP first, then removes the old one, so the backend never loses access.
set -euo pipefail

DIR="$(cd "$(dirname "$0")" && pwd)"
# shellcheck disable=SC1091
. "$DIR/atlas-sync.env"
: "${ATLAS_PUBLIC_KEY:?set in atlas-sync.env}" "${ATLAS_PRIVATE_KEY:?set in atlas-sync.env}" "${ATLAS_PROJECT_ID:?set in atlas-sync.env}"

STATE="$DIR/.atlas-last-ip"
API="https://cloud.mongodb.com/api/atlas/v2/groups/$ATLAS_PROJECT_ID/accessList"
ACCEPT="Accept: application/vnd.atlas.2023-01-01+json"

ip="$(curl -fsS --max-time 10 https://checkip.amazonaws.com | tr -d '[:space:]')"
[[ "$ip" =~ ^[0-9]{1,3}(\.[0-9]{1,3}){3}$ ]] || { echo "Couldn't read the public IP (got '$ip')" >&2; exit 1; }

old="$(cat "$STATE" 2>/dev/null || true)"
[ "$ip" = "$old" ] && exit 0

atlas() { curl -fsS --max-time 30 --digest -u "$ATLAS_PUBLIC_KEY:$ATLAS_PRIVATE_KEY" -H "$ACCEPT" "$@"; }

atlas -X POST -H "Content-Type: application/json" "$API" \
  -d "[{\"ipAddress\":\"$ip\",\"comment\":\"jobtracker-pi (auto)\"}]" > /dev/null
echo "$(date -u +%FT%TZ) Atlas: allowed $ip"

if [ -n "$old" ]; then
  if atlas -X DELETE "$API/$old" > /dev/null; then
    echo "$(date -u +%FT%TZ) Atlas: removed $old"
  else
    echo "$(date -u +%FT%TZ) Atlas: couldn't remove $old; remove it by hand" >&2
  fi
fi
echo "$ip" > "$STATE"
