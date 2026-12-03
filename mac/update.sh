#!/bin/bash
# FoldMail pre Mac – aktualizácia jedným príkazom.
# Stiahne najnovšiu verziu z GitHubu, postaví ju, nahradí /Applications/FoldMail.app a spustí ju.
#
# Prvé nastavenie (raz):
#   echo "alias foldmail-update='curl -fsSL https://raw.githubusercontent.com/freerado-dev/foldmail/main/mac/update.sh | bash'" >> ~/.zshrc
#   source ~/.zshrc
# Potom stačí:  foldmail-update

set -euo pipefail

BRANCH="${1:-main}"
APP_DEST="/Applications/FoldMail.app"
WORK="$(mktemp -d /tmp/foldmail-update.XXXXXX)"
trap 'rm -rf "$WORK"' EXIT

echo "▸ Sťahujem najnovšiu verziu ($BRANCH)…"
curl -fsSL "https://github.com/freerado-dev/foldmail/archive/refs/heads/$BRANCH.zip" -o "$WORK/src.zip"
unzip -q "$WORK/src.zip" -d "$WORK"
SRC="$(find "$WORK" -mindepth 1 -maxdepth 1 -type d -name 'foldmail-*' | head -1)"
[ -d "$SRC/mac" ] || { echo "✗ V stiahnutom ZIP-e chýba priečinok mac"; exit 1; }

echo "▸ Staviam appku (prvýkrát to trvá dlhšie)…"
cd "$SRC/mac"
chmod +x gradlew
./gradlew createDistributable --console=plain -q
BUILT="$SRC/mac/build/compose/binaries/main/app/FoldMail.app"
[ -d "$BUILT" ] || { echo "✗ Build nevytvoril FoldMail.app"; exit 1; }

if pgrep -f "FoldMail.app/Contents/MacOS" >/dev/null; then
    echo "▸ Ukončujem bežiaci FoldMail…"
    osascript -e 'quit app "FoldMail"' >/dev/null 2>&1 || true
    for _ in $(seq 1 10); do pgrep -f "FoldMail.app/Contents/MacOS" >/dev/null || break; sleep 1; done
    pkill -f "FoldMail.app/Contents/MacOS" 2>/dev/null || true
    sleep 1
fi

echo "▸ Inštalujem do Aplikácií…"
rm -rf "$APP_DEST"
ditto "$BUILT" "$APP_DEST"

VERSION="$(defaults read "$APP_DEST/Contents/Info" CFBundleShortVersionString 2>/dev/null || echo '?')"
echo "✓ FoldMail $VERSION je nainštalovaný. Spúšťam…"
open "$APP_DEST"
