# Theme releases

Upload the contents of `server/themes/assets/` to `/shopping/themes/assets/`
with the lowercase season folders intact. Upload `catalog/manifest.json` last
to `/shopping/themes/catalog/manifest.json`. Both directories are siblings
under `themes`, alongside the existing `/shopping/web/` site. No PHP or database
changes are required. The README is for developers and can stay local.

The app starts with the latest valid cached catalogue or the bundled
`app/src/main/assets/manifest.json` (revision 1). Opening Profile always requests a catalogue check.
Otherwise the app checks after 60 minutes since the last successful check,
including when returning to the foreground. It remembers the check across
restarts. Failed checks retry after one minute while the app is visible.
Only the selected theme downloads assets. Suggestions show artwork only from a complete, verified local cache.
Only Standard is available from the bundled catalogue. Seasonal artwork is
served exclusively from the server and cached on the device. A missing or invalid image keeps
Standard active until the complete selected theme is available.
Seasonal settings require schema 3 and the updated Android build. Older builds
cannot read schema 3. The updated build shows Standard until it obtains schema 3.

## Upgrade without changing images

If the live images differ from the project, first make sure the current server
catalogue contains the hashes of the deployed images. Save that catalogue as
`/tmp/current.json` and choose a revision above the live revision.

```sh
python3 scripts/package_themes.py --catalog /tmp/current.json --manifest-only \
  --revision 6 --output /tmp/theme-settings
```

This upgrades a schema 2 manifest with the project's scene settings while
preserving existing hashes and colours. It also works for later settings-only
updates to schema 3. Upload just the resulting `catalog/manifest.json`.
If the PNGs changed without a checksum update, use the full release process
below with a copy of the actual deployed files and omit `--manifest-only`.

## Add a theme without rebuilding Android

Install the Android build with Custom support once. Older clients reject
catalogues with new sprite fields. The existing schema 3 seasonal catalogue
still works unchanged. The picker follows the order of enabled entries in
`themes`. Keep Standard as the offline option. Remove or disable any other
entry to hide it. Give every new entry a unique stable ID starting with a
letter and using ASCII letters, numbers, underscores or hyphens (48 characters
maximum). IDs are case insensitive for folder names.

For a colour-only theme, add an object like this to the array. Omitted
colours use the default palette. No image upload is needed.

```json
{
  "id": "Lavender",
  "label": "Lavendel",
  "scene": "Custom",
  "light": { "primary": "#803E96", "background": "#F9EDFF" },
  "dark": { "primary": "#EAB3FF", "background": "#221129" }
}
```

For animated artwork, add a `sprites` object to the entry before packaging.
All three layers are optional. The following example would use
`assets/lavender/ground.png`, `bottom.png` and `flight.png` in the same folder.

```json
{
  "ground": { "width": 1200, "height": 120, "opacity": 0.6 },
  "bottom": { "width": 1200, "height": 600, "columns": 4, "rows": 2 },
  "flight": { "width": 768, "height": 256, "columns": 3, "cycles": 10 }
}
```

Width and height describe the entire PNG. Frames occupy equal cells in
row-major order. Set `frames` to skip unused trailing cells. Use up to
64 rows and columns, 256 frames, 4096 pixels per side and six million pixels
total per theme. The ground stretches across the screen by default. Set `repeatX` on the ground grid to true to preserve the frame aspect ratio and repeat it horizontally. The ground grid’s `lift` (0 to 1, default 0.25) sets how far up the grass the decoration sits as a fraction of ground height. Both settings require the build supporting tiled grounds. The bottom sprite
is the tap target and the flight sprite crosses the screen. Without a bottom
sprite, tap the ground area. Keep `style` omitted for default motion or copy a
complete style from a seasonal entry and set its `effects` to `{}`.

For the optional twinkling sky, copy the Soccer theme's four effects
(`starCount`, `starScale`, `starOpacity` and `twinkleMs`) and define `starGold`
and `starIce` in both palettes. These are the accent and main star colours.
Remove all four effects to disable the sky. Custom stars require a build
with shared star rendering before publishing the new catalogue.

Use the full release process below for new images. For colour-only changes,
use `--manifest-only`. Publish the higher revision and open Profile to refresh.
The server controls content, order and availability. New drawing behaviours
outside the supported layouts still require a renderer update.

## Adjust a scene

Edit the selected theme in the latest schema 3 manifest. For Christmas,
`style.effects.treeOpacity` sets the tree's opacity (currently 0.8).
Use 1 for full opacity. `snowbankOpacity` and `starOpacity` are independent.
Each accepts 0 to 1. The suggestion preview remains at full brightness.
Increment the top-level revision, upload the manifest and open Profile. The foreground check reuses verified
images when only settings changed.

Each seasonal entry has a `style` object.

- `mode` selects System, Light or Dark. The matching light or dark map provides
  both Material colours and the named colours for the scenery.
- `bottomSizeDp`, `insetDp` and `groundDp` set decoration size, right margin
  and ground depth. The renderer limits them to the screen size.
- `bottomCycles` sets the number of cycles per animation. `flightScale` controls
  flying sprite size. `entryHeights` lists starting heights as fractions of the
  screen and `pathScale` adjusts the amount of vertical motion.
- `direction` is the starting side (Left, Right, Alternate or Random).
  Birds and butterflies choose independently. Leaves move as one group.
- `autoPlay` controls the timer. `tapToPlay` controls taps on the decoration.
  Choosing a theme still plays the selection animation.
- `effects` controls the individual scene. Christmas has star, snow growth and
  sleigh settings. Winter has flake, snow growth and snowball settings.
  Spring and Summer have wing and spacing settings. Summer also has tides,
  clouds and waves. Autumn has leaves, puddles and rotation settings.
  See `SceneStyle.kt` for validated ranges. Invalid settings reject the update
  and leave the last valid catalogue active.

## Prepare a release

Edit the server catalogue and replace images in the matching lowercase theme
folder. Keep the filenames, dimensions and animation frame layout unchanged.
The 15 vector frames were exported as transparent PNGs at 3x their Android dp
sizes. All 22 images live under `server/themes/assets/`.

From the repository root, stage a complete release into a new directory.

```sh
python3 scripts/package_themes.py --revision 6 --output /tmp/theme-release
```

The script rebuilds every assets map from the PNGs. Use a revision higher
than all previous releases. Keep the generated catalogue as the source for
your next release. Upload assets first and the manifest last. Serve the
manifest with revalidation and let image caches distinguish the `?v=` hash.
To roll back, restage the previous artwork and catalogue at a higher revision.

## Catalogue fields

- Keep IDs stable. Duplicate an entry with a new ID and label to reuse a scene.
  Standard must stay enabled. Disabled IDs fall back to Standard.
- Use unique annual dates in `MM-DD` format or null. Suggestions are evaluated
  at app entry using the active local catalogue.
- Colours are six-digit RGB values. The light and dark maps override Material
  colours. Christmas uses a night scene in both modes.
- `intervalMs` is the foreground timer, from 10000 to 3600000.
  `durationMs` is the scene animation length, from 500 to 10000.
  Winter has an independently timed snowball.
- Supply every image under `<lowercase theme ID>/<slot>.png`. The packaging
  script lists the expected dimensions and limits each PNG to 8 MiB.
  Android checks SHA-256, PNG format and dimensions before caching images.
  Keep the manifest under 128 KiB.

New scene mechanics and frame layouts require Android changes.

## Flight paths tied to a bottom sprite

With the path-enabled renderer, set `sprites.flight.path` to an ordered array
of 2–64 points. Each point has a `time` fraction from 0 to 1, an `x` and a
`y` relative to the bottom sprite, and an optional `arc` in sprite heights
for the incoming segment. Start at time 0 and end at 1. Set `x` to null to
place the entire moving sprite beyond the left screen edge. In path mode
`flightScale` sets its height relative to the bottom sprite. See Soccer for
an example. Publish path settings only after updating the Android renderer.

Set `sprites.bottom.splitEntry` to a fraction from 0 to 0.5 to bring the
two halves of each frame in from opposite edges. The same fraction at the
end is used for their exit. With this enabled the pitch is the tap target
while the players are off screen. Zero retains the usual bottom placement.

For a paired animation over the screen content, set `sprites.bottom.centerY`
to a fraction of the available screen height (0.5 centres the players).
This requires a flight path. Set `entryDelay` on the same grid to delay the
players while the ball moves. Both delay and splitEntry use fractions of
the full animation. Their combined duration including the exit must fit
within one cycle. The ground remains at the bottom and handles replay taps.
