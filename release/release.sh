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

  # Eine kleine Nummer ohne eigenen Abschnitt im CHANGELOG erscheint unter der großen: 6.0.32 heißt im Release „6.0“.
  # Tag und Dateien behalten die ganze Nummer, sonst fänden die Handys das Update nicht.
  name=$version
  if ! grep -qF "## $version (" CHANGELOG.md; then name=${version%.*}; fi

  # Steht in der Überschrift im CHANGELOG „Vorabversion“, wird es ein Pre-Release. Fällt das Wort weg, wird daraus das normale Release.
  early=false
  if grep -F "## $name (" CHANGELOG.md | grep -q Vorabversion; then early=true; fi

  # Mit „Entwurf“ in der Überschrift bleibt alles unsichtbar, bis das Wort wegfällt oder jemand das Release von Hand veröffentlicht.
  hold=false
  if grep -F "## $name (" CHANGELOG.md | grep -q Entwurf; then hold=true; fi
  # Von einem anderen Zweig aus gestartet wird nie etwas öffentlich, auch wenn alle Dateien schon passen.
  if [ "${GITHUB_REF:-refs/heads/main}" != refs/heads/main ]; then hold=true; fi

  # Liegt schon ein Entwurf bereit, bekommt er unten den übernommenen Stand. Sichtbar wird er wie sonst auch erst mit dem MSI.
  ready=false
  if was=$(gh release view "$tag" --repo "$GH_REPO" --json isDraft,isPrerelease --jq 'if .isDraft then "draft" else .isPrerelease end' 2> /dev/null); then
    if [ "$was" = draft ]; then ready=true; fi
  fi
  if [ -n "$was" ] && [ "$ready" = false ]; then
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

  notes=$(mktemp) text=$(mktemp) html="release/Zwergentakt-Browser-$version.html"
  awk -v head="## $name " 'index($0, head) == 1 { on = 1; next } on && /^## / { exit } on' CHANGELOG.md > "$text"
  if ! grep -q '[^[:space:]]' "$text"; then
    echo "::error::In CHANGELOG.md fehlt der Abschnitt zu $name."
    exit 1
  fi
  # Oben steht für jedes Gerät ein direkter Link, ohne in der Liste der Dateien suchen zu müssen.
  {
    from="https://github.com/$GH_REPO/releases/download/$tag"
    line="**Herunterladen:** 📱 [Android]($from/Zwergentakt-$version.apk)"
    if [ -f "$html" ]; then line="$line · 🌐 [Browser]($from/Zwergentakt-Browser-$version.html) · 💻 [Windows]($from/Zwergentakt-Windows-$version.msi)"; fi
    echo "$line"
    # Die Liste kommt aus der App selbst, damit sie immer stimmt.
    names=$(sed -n 's/.*NAMES = {\(.*\)};.*/\1/p' app/src/main/java/app/zwergentakt/T.java | sed 's/", "/ · /g; s/"//g')
    if [ -n "$names" ]; then echo; echo "🌍 **Sprachen:** $names"; fi
    cat "$text"
  } > "$notes"
  {
    echo
    echo "Installieren: Die APK unten herunterladen und auf dem Handy öffnen. Ab 2.0 bleibt beim Aktualisieren alles erhalten."
    echo
    echo "Am Computer: Für den vollen Funktionsumfang die Browser-Datei mit Chrome oder Edge öffnen. Brave geht auch, dort einmal \`brave://flags/#file-system-access-api\` einschalten."
    echo
    echo "SHA-256 der APK: \`$(sha256sum "$apk" | cut -d' ' -f1)\`"
  } >> "$notes"

  # Gehört eine Browser-Fassung dazu, bleibt das Release ein Entwurf, bis windows.yml auch das MSI angehängt hat.
  files=("$apk") draft=false
  if [ -f "$html" ]; then files+=("$html") draft=true; fi
  if [ "$hold" = true ]; then draft=true; fi
  # Hier sehen die Handys nach, was neu ist: eine winzige Datei, für die GitHub weder Zahl noch Menge der Downloads begrenzt.
  stand=$(mktemp -d)/stand.json
  jq -n --arg version "$version" --argjson size "$(stat -c %s "$apk")" --arg sum "$(sha256sum "$apk" | cut -d' ' -f1)" '{version: $version, size: $size, sha256: $sum}' > "$stand"
  files+=("$stand")

  if [ "$ready" = true ]; then
    # Nur das Wort „Entwurf“ ist weg: Passt das MSI im Entwurf schon zur selben Browser-Datei, baut windows.yml nichts mehr, und es geht gleich hinaus.
    if [ "$hold" = false ] && [ -f "$html" ]; then
      there=$(mktemp -d)
      if gh release download "$tag" --repo "$GH_REPO" --dir "$there" --pattern "Zwergentakt-Browser-$version.html" --pattern "Zwergentakt-Windows-$version.msi" 2> /dev/null &&
        [ -s "$there/Zwergentakt-Windows-$version.msi" ] && cmp -s "$html" "$there/Zwergentakt-Browser-$version.html"; then draft=false; fi
    fi
    gh release upload "$tag" "${files[@]}" --clobber --repo "$GH_REPO"
    # Je Gerät genau eine Datei: Was sonst noch im Entwurf liegt, kommt weg.
    for file in $(gh release view "$tag" --repo "$GH_REPO" --json assets --jq '.assets[].name'); do
      case "$file" in
        "Zwergentakt-$version.apk" | "Zwergentakt-Browser-$version.html" | "Zwergentakt-Windows-$version.msi" | stand.json) ;;
        *) gh release delete-asset "$tag" "$file" --yes --repo "$GH_REPO" ;;
      esac
    done
    gh release edit "$tag" --draft="$draft" --prerelease="$early" --repo "$GH_REPO" --target "$COMMIT" --title "Zwergentakt $name" --notes-file "$notes"
    echo "Entwurf $tag ist auf dem übernommenen Stand."
    continue
  fi
  gh release create "$tag" "${files[@]}" --draft="$draft" --prerelease="$early" --repo "$GH_REPO" --target "$COMMIT" --title "Zwergentakt $name" --notes-file "$notes"
  echo "$tag angelegt."
done
