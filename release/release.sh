#!/usr/bin/env bash
# Legt für jede APK in diesem Ordner ein GitHub-Release an, falls es noch keines gibt.
# Aufruf durch .github/workflows/release.yml. Nötig: GH_TOKEN, GH_REPO, COMMIT, ANDROID_HOME.
set -euo pipefail
cd "$(dirname "$0")/.."

SIGNER=ee01fbf56d17ee5db02abcd46a6ded0791ab733ba6c227b84d8cacbf626257cd
tools=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)

shopt -s nullglob
for apk in release/Zwergentakt-*.apk; do
  version=$(basename "$apk" .apk)
  version=${version#Zwergentakt-}
  tag="V$version"

  if gh release view "$tag" --repo "$GH_REPO" > /dev/null 2>&1; then
    echo "$tag gibt es schon."
    continue
  fi

  # Nur eine APK mit der bekannten Signatur und der passenden Version darf hinaus.
  certs=$("$tools/apksigner" verify --print-certs "$apk")
  if ! grep -q "SHA-256 digest: $SIGNER" <<< "$certs"; then
    echo "::error::$apk ist nicht mit dem Schlüssel von Zwergentakt signiert."
    exit 1
  fi
  badging=$("$tools/aapt2" dump badging "$apk")
  if ! grep -qF "versionName='$version'" <<< "$badging"; then
    echo "::error::$apk enthält eine andere Version als $version."
    exit 1
  fi

  notes=$(mktemp)
  awk -v head="## $version " 'index($0, head) == 1 { on = 1; next } on && /^## / { exit } on' CHANGELOG.md > "$notes"
  if ! grep -q '[^[:space:]]' "$notes"; then
    echo "::error::In CHANGELOG.md fehlt der Abschnitt zu $version."
    exit 1
  fi
  {
    echo
    echo "Installieren: Die APK unten herunterladen und auf dem Handy öffnen. Ab 2.0 bleibt beim Aktualisieren alles erhalten."
    echo
    echo "SHA-256 der APK: \`$(sha256sum "$apk" | cut -d' ' -f1)\`"
  } >> "$notes"

  gh release create "$tag" "$apk" --repo "$GH_REPO" --target "$COMMIT" --title "Zwergentakt $version" --notes-file "$notes"
  echo "$tag angelegt."
done
