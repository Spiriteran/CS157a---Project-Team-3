# Rishil's `c1f4a17` vs `bradley-dev`: differences and proposed reconciliation

**Commit:** `c1f4a17`, RishilPatel05, 2026-12-03 08:39, "Improve interactive facility map and availability display".

* Its only parent is `000e250`, and it is the tip of `origin/main`.
* It is **not merged** into `bradley-dev`. Nothing was merged or pushed.
* This file was written from a dry run (`git merge-tree`; no working-tree change).

## What it changes

| File | Change |
|---|---|
| `FunctionalRequirementServlet.java` (FR-6 map) | City becomes optional: empty or "all" lists every city. The parameter is bound only when a city is given, and the sort is city, facility, space. **It edits statement text (UJ-24)**, so Rishil records it in the authorship ledger. It auto-merges cleanly |
| `explore.html` | Three city buttons (All / San Jose / Fremont) replace the city dropdown. "All locations" is the default, and the map fits to the points. Markers show a space count. Popups list spaces with live availability, loaded per space through `/api/fr?fr=3`. There is a space directory under the map |
| `css/app.css` | +101 lines of map, directory and button styles appended at the end of the file |

## Conflicts (dry run)

**`explore.html`: 4 hunks.**

1. Map header: the `bradley-dev` city `<select>` with `data-testid="map-city"`, versus his city buttons.
2. Marker and popup building: `bradley-dev` has `data-testid="map-pin"`, tooltips, `markersByFacility` and event links in the popup. He has count markers, an availability popup and `fitBounds`.
3. Keyboard/list click handler.
4. Status text plus his `renderSpaceDirectory`.

**`css/app.css`: 1 hunk.** Both sides appended blocks at the end of the file. Keep both; nothing overlaps.

## Things in `c1f4a17` that would break or regress `bradley-dev` if taken as-is

* **Favorites:** `toggleFavorite` posts to `/api/community`. That servlet is not in `bradley-dev` (T-2), so favorites from Explore would fail. `bradley-dev` uses `/api/user/favorites`.
* **Show SQL:** his file still calls `sqlDetails(data.sql)`. The toggle was removed today, and `/api/fr` no longer sends query text.
* **Test hooks:** `map-pin` and `map-city` are gone. Tests FR06-a/b/c rely on them, and the "city with no spaces" message (FR06-b) is lost with the fixed button list.
* **Map → event links (FR06-d):** these are present only on the `bradley-dev` side.
* **Architecture:** the per-popup availability adds more `fetch` calls. That is acceptable for now, but the M1 map work will render this data server-side.

## Proposed reconciliation (needs approval; Rishil should review)

1. Merge `c1f4a17` into `bradley-dev` with `--no-ff`, so his commit and authorship stay in history. Do not cherry-pick or rewrite it.
2. **Servlet:** take his version, the "all cities" option and the sort.
3. **CSS:** keep both appended blocks.
4. **`explore.html`:** start from his layout and behavior (all-locations default, count markers, `fitBounds`, space directory, availability in popups), and re-apply from `bradley-dev`:
   * the `data-testid` hooks (`map-pin`, `map-city`, `map-status`), keeping the city control as a dropdown with an "All locations" first option, or giving each button a test id and adding a city-with-no-spaces state;
   * the event links in popups (FR06-d);
   * favorites through `/api/user/favorites`;
   * no Show SQL.
5. Rerun the FR06 read-only tests (headed) and the guest privacy checks, then the full suite at the next integration milestone.
6. Also fix the search-table overflow seen in the screenshot of 2026-12-03, after the merge, because both versions share that markup.

**Who resolves:** Rishil, or Bradley with Rishil's review. Suggested commit message for the merge resolution: "Merge Rishil's map rework (c1f4a17), keeping test hooks, event links and favorites route".

## Resolution prepared 2026-12-03 (staged, not committed: awaiting team approval of the merge approach)

`git merge --no-ff --no-commit c1f4a17` on top of `5c8d22a`. Rishil's commit stays a parent of the merge, so his authorship is kept.

**Taken from `c1f4a17` (Rishil Patel):**
* the FR-6 servlet change as written (optional city, "all", sort by city, facility, space);
* the "All locations" view as default;
* facility markers with space counts;
* fit-to-markers framing;
* availability shown in popups;
* the space directory under the map;
* his CSS block.

**Kept from `bradley-dev`:**
* the city dropdown with every seeded city (test hook `map-city`) and the empty-city message;
* `map-pin` / `map-status` hooks;
* popup links to spaces and to public events (now `events#event-card-N`, the JSP page);
* favorites through `/api/user/favorites`;
* no Show SQL, no `/api/community`.

**Fixes made in the resolution:**
* Count markers are centered (flex, 34 px icon, anchor at center) and readable (bold white on red).
* Popup spacing: one row per space, with a separator and the availability pill on the same line.
* Availability now matches the booking page:
  * it comes from `/api/spaces/search`, which counts open slots with `BookingServlet.querySlots` (B-04): future, AVAILABLE, no confirmed reservation, no live hold, active space and facility;
  * walk-in spaces say "Walk-in only";
  * this replaces per-popup FR-3 counts that included past and held slots.
* Search table: scrolls inside its card (no page overflow at 1366 px or 375 px); grid columns may shrink.
* Legend: "Facility · number of spaces there"; the misleading "Live" badge was removed.

**FR-6 statement provenance:** `SQL_FR6_BASE` is unchanged. Rishil's edit changes only the clause appended at run time. He should confirm it in the ledger at merge.

**Human SQL tasks found:**

* **SD-11 (seed coordinates).** The latitude and longitude of facilities 3–8 and 10 place them inside San Jose, although their cities are Santa Clara, Sunnyvale, Mountain View, Palo Alto, Cupertino, Milpitas and Los Gatos. On "All locations" they overlap, so a person must zoom in to click them.
  * A team member writes the corrected seed values (`schema.sql`/`workbench_setup.sql` FACILITY insert) and, for the dev DB, an update per facility (same contract as N-08a, or a coordinates-only update: inputs latitude DECIMAL(9,6), longitude DECIMAL(9,6), facility_id INT → 1 row).
  * Not applied: no agent-written SQL, and the demo DB is not changed.
* **Inactive cities and booking mode on the map:** these wait for B-04 rev 2, R-03 rev 2 and PAY-02 (`PAY00_SPEC.md`). No new statement is needed beyond those contracts.
