#!/usr/bin/env bash
# Legt für jede APK in diesem Ordner ein GitHub-Release an, falls es noch keines gibt.
# Aufruf durch .github/workflows/release.yml. Nötig: GH_TOKEN, GH_REPO, COMMIT, ANDROID_HOME.
set -euo pipefail
cd "$(dirname "$0")/.."

SIGNER=ee01fbf56d17ee5db02abcd46a6ded0791ab733ba6c227b84d8cacbf626257cd
tools=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)

# Der Notfall-Hinweis erreicht jedes Handy mit der Fassung von GitHub, deshalb muss er stimmen. Aufbau: release/LIESMICH.md
jq -e 'length == 0 or ((.version, .since | test("^[0-9]+(\\.[0-9]+)+$")) and (.sha256 | test("^[0-9a-f]{64}$")) and (.reason.de | length > 0))' release/notfall.json > /dev/null
urgent=$(jq -r '.version // ""' release/notfall.json)
if [ -n "$urgent" ] && [ -f "release/Zwergentakt-$urgent.apk" ]; then
  jq -r '.sha256 + "  release/Zwergentakt-" + .version + ".apk"' release/notfall.json | sha256sum -c -
fi

shopt -s nullglob
for apk in release/Zwergentakt-*.apk; do
  version=$(basename "$apk" .apk)
  version=${version#Zwergentakt-}
  tag="V$version"

  # Steht in der Überschrift im CHANGELOG „Vorabversion“, wird es ein Pre-Release. Fällt das Wort weg, wird daraus das normale Release.
  early=false
  if grep -F "## $version (" CHANGELOG.md | grep -q Vorabversion; then early=true; fi

  if was=$(gh release view "$tag" --repo "$GH_REPO" --json isPrerelease --jq .isPrerelease 2> /dev/null); then
    if [ "$was" = true ] && [ "$early" = false ]; then
      gh release edit "$tag" --repo "$GH_REPO" --prerelease=false --latest
      echo "$tag ist jetzt das normale Release."
    else
      echo "$tag gibt es schon."
    fi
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

  gh release create "$tag" "$apk" --prerelease="$early" --repo "$GH_REPO" --target "$COMMIT" --title "Zwergentakt $version" --notes-file "$notes"
  echo "$tag angelegt."
done
