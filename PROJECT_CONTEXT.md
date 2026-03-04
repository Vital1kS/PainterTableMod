# PainterTable - Project Context

## Purpose
`PainterTable` is a NeoForge mod that draws map-art from an image URL and produces filled maps step-by-step.

## Main flow
1. Player creates a `Sketch` item using `Pencil` + `Paper`.
2. URL is entered in a client input screen before sketch creation.
3. Player puts `Sketch` into the URL slot of Painter Table.
4. Player sets width/height and starts drawing.
5. Table creates one map at a time over ticks, consuming resources per map.

## Current gameplay rules (important)
- URL input item for table: `Sketch` only (not book/quill).
- Paper is resource for map production (instead of empty maps).
- Paper is consumed per produced map (not all at start).
- Dyes (CMYK) are consumed per produced map (not all at start).
- If resources run out during drawing, process stops with runtime resource error.
- Hoppers:
  - Input from top/sides: CMYK dyes + paper slot.
  - Output from bottom: only finished map from output slot.

## Items
- `paintertable:pencil`
  - durability: 64
  - opens URL input UI when used with paper in other hand
- `paintertable:sketch`
  - created via UI submit
  - optional display name entered in UI (`CUSTOM_NAME`)
  - URL stored in custom data component `paintertable:sketch_url`
  - cached image id stored in `paintertable:sketch_image_id`
  - per-sketch settings: `paintertable:sketch_width`, `paintertable:sketch_height`, `paintertable:sketch_dither`
  - optional per-sketch tile selection stored in `paintertable:sketch_selection` (CSV tile indices)
- `paintertable:sketch_book`
  - opens on right click
  - stores up to 128 sketch pages
  - sketch is added by crafting `Sketch + Sketch Book`
  - page count is dynamic (equals stored sketch count, minimum 1 visible page)
  - page content stored in item `CONTAINER` component

## Key classes
- `src/main/java/me/vital1ks/paintertable/block/entity/PainterTableBlockEntity.java`
  - draw state machine
  - per-map resource consumption
  - hopper sided inventory behavior
- `src/main/java/me/vital1ks/paintertable/menu/PainterTableMenu.java`
  - slot layout, quick move logic, start/cancel draw
  - validation of resources and URL extraction from sketch
- `src/main/java/me/vital1ks/paintertable/menu/PainterTableScreen.java`
  - custom GUI rendering
  - preview rendering
  - preview tile click selection + green outline for selected tiles
  - custom textured buttons
  - per-map progress arrow
- `src/main/java/me/vital1ks/paintertable/menu/SketchBookMenu.java`
  - hidden read-only page slot (cannot take sketch out via UI)
  - dynamic page switch logic
  - persists current page in `paintertable:sketch_book_page`
- `src/main/java/me/vital1ks/paintertable/menu/SketchBookScreen.java`
  - no player inventory area
  - uses vanilla book GUI texture (`textures/gui/book.png`)
  - vanilla page arrows (`PageButton`) and current-page preview
- `src/main/java/me/vital1ks/paintertable/recipe/AddSketchToBookRecipe.java`
  - custom crafting recipe that appends sketch as a new page in sketch book
- `src/main/java/me/vital1ks/paintertable/item/PencilItem.java`
  - opens sketch URL screen on client
- `src/main/java/me/vital1ks/paintertable/client/gui/SketchUrlInputScreen.java`
  - URL input UI
  - blocks close while server is downloading image for sketch
  - shows live download percent
- `src/main/java/me/vital1ks/paintertable/network/SubmitSketchUrlPayload.java`
- `src/main/java/me/vital1ks/paintertable/network/SketchPayloadHandler.java`
  - server-side sketch creation from URL payload

## GUI and layout (current)
- Base GUI texture: `assets/paintertable/textures/gui/painter_table.png`
- GUI size: `256 x 206`
- Preview:
  - position: `(149, 9)`
  - size: `96 x 96`
- Progress arrow:
  - texture area (filled source): `u=0..23, v=224..228` (24x5)
  - on-screen position: `(80, 40)`
  - rendered like furnace arrow (left-to-right fill), per current map only
- Custom buttons (beacon-like states from same GUI texture):
  - states: normal/pressed/disabled/hover from row `y=206`
  - icons:
    - height icon at `u=88`
    - width icon at `u=111`
    - draw icon at `u=134`
  - button positions:
    - `(11, 84)` height (LMB +1, RMB -1)
    - `(41, 84)` width (LMB +1, RMB -1)
    - `(117, 84)` draw start/cancel
  - highlight only when mouse is hovering

## Slots (table)
- Cyan dye: `(13, 20)`
- Yellow dye: `(53, 20)`
- Magenta dye: `(13, 60)`
- Black dye: `(53, 60)`
- Paper slot: `(33, 40)`
- Sketch URL slot: `(84, 60)`
- Output slot: `(120, 40)`

## Slots (player inventory)
- Main inventory starts at `(48, 124)`
- Hotbar starts at `(48, 182)`

## Textures currently used
- GUI: `src/main/resources/assets/paintertable/textures/gui/painter_table.png`
- Pencil: `src/main/resources/assets/paintertable/textures/item/pencil.png`
- Sketch: `src/main/resources/assets/paintertable/textures/item/sketch.png`

## Notes for future changes
- If URL storage format in `Sketch` changes, update:
  - payload handler (`SketchPayloadHandler`)
  - URL extraction in `PainterTableMenu.extractUrlFromPaper(...)`
  - data component registry (`ModDataComponents`)
- Image cache:
  - remote image is downloaded once during sketch creation and stored in `paintertable/images/cache/<imageId>.png`
  - draw + preview should use `sketch_image_id` cache first, URL only as legacy fallback
  - max remote image size is 5 MB
- If draw timing changes, keep UI progress synced via:
  - `PainterTableBlockEntity.getDrawCurrentMapTicks()`
  - `PainterTableMenu` data slot `DATA_DRAW_TICKS`
- Avoid reintroducing bulk resource consumption on draw start unless explicitly required.
