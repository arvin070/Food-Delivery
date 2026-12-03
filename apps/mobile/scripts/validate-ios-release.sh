#!/bin/sh
set -eu
[ "${CONFIGURATION:-Debug}" = Release ] || exit 0
site_url=$(/usr/bin/plutil -extract url raw -o - "$SRCROOT/AmmaVeetuSuvai/SiteConfig.json")
if ! printf '%s\n' "$site_url" | /usr/bin/grep -Eq '^https://[a-zA-Z0-9][a-zA-Z0-9.-]*(:[0-9]+)?$'; then
  echo 'error: Configure a public HTTPS website with npm run mobile:configure before archiving.'
  exit 1
fi
site_host=$(printf '%s\n' "$site_url" | /usr/bin/sed -E 's|^https://||; s|:[0-9]+$||' | /usr/bin/tr '[:upper:]' '[:lower:]')
case "$site_host" in
  localhost|127.*|10.*|192.168.*|172.1[6-9].*|172.2[0-9].*|172.3[01].*|*.local)
    echo 'error: A release app needs a public HTTPS website, not a local development server.'
    exit 1
    ;;
esac
