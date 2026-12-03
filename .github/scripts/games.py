#!/usr/bin/env python3
"""Generate app/src/main/assets/games.tsv from r2modman's ecosystem data.

The ecosystem file lists every Thunderstore game, its r2modman metadata (display
name, cover art, package index, game vs. dedicated-server instance) and is the same
data r2modman ships. Downloading it at build time keeps a 300+ game list out of the
repository while still bundling it in the APK for offline use.
"""

import json
import os
import re
import sys
import urllib.request

SOURCE = "https://raw.githubusercontent.com/ebkr/r2modmanPlus/develop/src/assets/data/ecosystem.json"
OUTPUT = os.path.join("app", "src", "main", "assets", "games.tsv")


def fetch(url: str) -> str:
    request = urllib.request.Request(url, headers={"User-Agent": "r2modman-android-build"})
    with urllib.request.urlopen(request, timeout=60) as response:
        return response.read().decode("utf-8")


def rows(payload: dict):
    games = payload.get("games") or {}
    out = []
    for label, game in games.items():
        entries = game.get("r2modman") or []
        if not entries:
            continue
        entry = entries[0]
        if entry.get("gameSelectionDisplayMode") != "visible":
            continue
        match = re.search(r"/c/([^/]+)/api/", entry.get("packageIndex") or "")
        if not match:
            continue
        meta = entry.get("meta") or game.get("meta") or {}
        name = (meta.get("displayName") or label).replace("\t", " ").strip()
        icon = (meta.get("iconUrl") or "").strip()
        if not name:
            continue
        server = "1" if entry.get("gameInstanceType") == "server" else "0"
        out.append((label, name, match.group(1), icon, server))
    out.sort(key=lambda row: row[1].lower())
    return out


def main() -> int:
    try:
        payload = json.loads(fetch(SOURCE))
    except Exception as error:  # noqa: BLE001 - build should fail loudly only if it must
        print(f"games.py: could not fetch ecosystem data: {error}", file=sys.stderr)
        return 1

    records = rows(payload)
    if not records:
        print("games.py: ecosystem data produced no games", file=sys.stderr)
        return 1

    os.makedirs(os.path.dirname(OUTPUT), exist_ok=True)
    with open(OUTPUT, "w", encoding="utf-8") as handle:
        for label, name, community, icon, server in records:
            handle.write("\t".join([label, name, community, icon, server]) + "\n")

    print(f"games.py: wrote {len(records)} games to {OUTPUT}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
