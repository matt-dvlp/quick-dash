# quick-dash — notes

Android link dashboard (flush icon grid, groups, bottom dock). Repo: matt-dvlp/quick-dash (public).
Package `app.gravity.quickdash` (hyphen is illegal in a package id). Local clone: ~/apps/quick-dash.

## Build / release
- Build only in GitHub Actions (`.github/workflows/build-apk.yml`), no local Gradle.
- APK: https://github.com/matt-dvlp/quick-dash/releases/download/quick-dash-latest/quick-dash.apk
- Signing: own private PKCS12 key (NOT Ping's). Secrets on the repo: QD_KEYSTORE_B64, QD_KEY_ALIAS, QD_STORE_PASS.
  Local copy in ~/apps/quick-dash/.signing/ (gitignored; back it up — losing it means uninstall to update).
- No `.debug` suffix: the test build IS the app, so the key matters (lesson 11).
- versionCode = GITHUB_RUN_NUMBER. Build SHA + UTC time shown in the app.

## Design (approved 2026-12-11)
- Flush 0-radius tile grid, 3 columns, icon background fills the cell, name small mono bottom-left.
- Bottom dock SEARCH / GROUPS / EDIT / ADD (ADD = accent block). Palette 3 "Oxblood & Apricot" (dark only for now; user chose it 2026-12-11),
  tokens in `ui/Theme.kt`. Fonts: Space Grotesk + JetBrains Mono (OFL, licences in /licenses).
- Mock page to delete when no longer needed: /var/www/24282401.xyz/mock-quick-dash/

## Plan (one push per slice)
0 skeleton ✔ · 1 data model + JSON storage · 2 grid + dock + group pager · 3 installed-apps picker ·
4 add by URL + icon fetch + share target · 5 groups · 6 edit mode + drag reorder · 7 search/sort/counter ·
8 export/import ("Export settings" + "Import settings" buttons, user request 2026-12-11, in a Settings screen reachable from the dock) · 9 About. Later: widget, pinned shortcuts, QR, light theme.

## Status log
- 2026-12-11: slice 0 built and signed by CI (run 48694213159); cert SHA-256 4c:c2:b8:8e…32:18:35:6 matches the local keystore. Palette 3 in use.
- 2026-12-11: slices 1+2 built (data model, LinkRepo JSON, flush grid, dock, group pager, GROUPS sheet). ADD = temporary demo tile; SEARCH/EDIT show a toast. "+ NEW GROUP" makes "Group N" (rename in the groups slice).
- 2026-12-11: slice 3 built: ADD chooser (WEB LINK / APP FROM PHONE next), AddLinkScreen (URL+name+live tile preview), LinkFetch (title: og:site_name→title; icon: apple-touch → manifest → rel=icon → /favicon.ico, no SVG), IconRenderer (opaque ≥100px = full-bleed, else logo at 62% on cream/dark by luminance), Share target (text/plain, first URL), singleTop. Tile images in filesDir/icons/<id>.png. Phone test pending. Next: app picker (slice "apps").
- 2026-12-11: app picker built: `<queries>` MAIN/LAUNCHER, scanApps (org.chromium.webapk.* → WEB APPS tab), PickerIcons cache, IconRenderer.renderApp (adaptive: bg full-bleed, fg 0.93 layer; legacy → logo path), multi-select + filter, apps already in the current group show ADDED, app tiles launch via getLaunchIntentForPackage. Phone test pending.
- 2026-12-11: groups management built: GROUPS sheet EDIT/DONE → tap row = rename, ▲▼ = reorder (pager follows the group), ✕ = delete with confirm (deletes its links + icon PNGs; last group can't be deleted); "+ NEW GROUP" asks for a name (max 24). Phone test pending. Moving links between groups comes with edit mode.
- 2026-12-11: edit mode built: dock EDIT ↔ DONE (Back also exits). In edit mode tiles are dimmed with a ✕ (confirm → remove + delete icon PNG); long-press + drag reorders inside the group (hand-written on LazyVerticalGrid, committed on drop via reorderTiles; no auto-scroll at screen edge and no drag across groups yet); tap opens EDIT_ page: name, URL (links) / package (apps), icon (REFETCH FROM SITE / REFRESH FROM APP / LETTER TILE / UNDO), group chips (tile goes to end of new group), OPEN WITH AUTO/BROWSER (auto = FLAG_ACTIVITY_REQUIRE_NON_BROWSER on API 30+, falls back to browser; browser = CATEGORY_APP_BROWSER selector). Tile.openWith + hasIcon fields added (old links.json still loads via defaults). Phone test pending, drag is the riskiest part.

## 2026-12-11: search + sort + open counter built (CI pending, phone test pending)
- SEARCH in the dock opens `ui/Search.kt`: full screen, matches name/URL/package across ALL groups, empty query lists everything; tapping a result opens it and counts.
- `SORT: MANUAL / MOST OPENED / A-Z` text button in the group header cycles `Store.sort` (global, saved). Edit mode always shows manual order (drag needs it) and the button is dimmed.
- Open counter was already counted on every open; with MOST OPENED a small accent badge with the count shows on each tile.

## 2026-12-11: Settings (export / import / about) built (CI pending, phone test pending)
- Entry: GROUPS sheet, bottom row "SETTINGS · EXPORT / IMPORT / ABOUT" (dock stays 4 cells).
- `Backup.kt`: one JSON file `quick-dash-<date>.json` = {format "quick-dash-backup", version 1, store, icons{tileId: base64 PNG}}. Picked with the system file picker (SAF CreateDocument / OpenDocument), so Drive, Downloads, etc. all work.
- Import REPLACES everything after a confirm showing the link/group counts; tiles of unknown groups are dropped, tiles whose icon is missing fall back to the letter tile. Old icon files are deleted first.
- About shows version (0.1.<run>), build SHA, build time, package.

## 2026-12-11: tile sizes built (CI pending, phone test pending)
- Phone tests 12-11 passed: group edit/rename/reorder, export + re-import, tile rename/remove/move, sorting. Then asked for bigger tiles.
- Four fixed sizes only (`TileSize.all`): 1x1, 2x1, 3x1 (full row), 2x2. `Tile.w/h` default 1 (old links.json and backups load as 1x1; invalid pairs count as 1x1, Backup.clean fixes them). Picked in the EDIT_ page, SIZE row with a little footprint drawing.
- Layout (`ui/Pack.kt`): first-fit packing in list order, like CSS grid-auto-flow dense, so later 1x1 tiles back-fill gaps next to wide/big tiles (visual order can differ from list order). LazyVerticalGrid has no row span, so the grid is now a LazyColumn of "bands" (rows no tile crosses), each band one custom Layout; only visible bands compose.
- Drag reorder works on rects from the packing (content coords = pointer + scroll). After a swap the dragged tile can sit under the displaced one, so that target is blocked until the finger leaves it (otherwise it swaps back every move). The old swap animation (animateItem) is gone with the grid.
- Wide tiles: square icon drawn Fit, centred on the average colour of the icon's outer ring. Icons are 192 px, so a 2x2 looks soft for favicon-based links (app icons are fine). Idea if it bothers: render big tiles from a larger source.
- Search ignores sizes (every result 1x1).
