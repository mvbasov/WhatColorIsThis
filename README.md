# What color is this?

Point the rear camera at a color to see live HEX, RGB and HSL values.
All three use the same sample and include any active white balance correction.
Tap the readout to copy HEX and RGB, or tap **Capture** to save the color.

[Download a signed APK](https://github.com/mvbasov/WhatColorIsThis/releases) · [Privacy policy](privacy_policy.txt)

The app requires Android 7.0 (API 24) or later and a rear camera.
It uses Android Camera2 and has no third-party runtime dependencies.
The project was inspired by [CameraColorPicker](https://github.com/tvbarthel/CameraColorPicker).

## Sampling and controls

- Center the crosshair on the color you want to sample.
- In settings, choose a single pixel or average a square from 5 × 5 to
  41 × 41 pixels in the camera image. The default is 21 × 21 pixels.
  Saved sampling preferences take precedence.
- Switch to left-handed mode to mirror the controls. Adjust the radius
  of the button arc from 100 to 220 dp.

## Optional white balance

Auto white balance is the default. The **WB** button appears above Settings
if the camera supports white balance lock.

1. Tap **WB**, select **Printer paper**, **Photo white** or **Photo grey (18%)**,
   then tap **Next**. The app remembers your choice. The amber **WB** button
   means you can take as much time as you need to aim.
2. Place the reference beside the object in the same light. Aim at a clean
   area away from glare and shadows. Let the preview settle.
3. Press **Capture** to start calibration. This press saves nothing to history.
   Hold still until **WB✓** turns green.
4. To measure an object, remove the reference, aim at the object and press
   **Capture** to save its color. To [prepare a temperature calibration point](#preparing-color-temperature-calibration-measurements),
   leave the grey card in place and press **Capture** again.

Use plain white printer paper or the matching side of a photographic card.
The grey option accepts darker samples. The 18% rating describes reflectance.
All three options preserve the measured average brightness of the reference.

The app locks white balance and uses five stable 21 × 21 pixel samples
to neutralize the reference. The correction
applies to the preview, readout, copied values and new captures.
Tinted paper or optical brighteners can introduce a color cast.

Exposure stays automatic by default. On supported cameras, select
**Lock exposure until WB resets** before **Next** to keep the same
exposure for the reference and subsequent colors. The app remembers this
choice. Use an 18% grey card in steady light and let exposure settle before
pressing **Capture**. If the camera cannot confirm both locks, retry with
the option off.

Tap **WB** to cancel or reset and release the locks. Changing the torch or closing the camera
also resets calibration. Calibrate again when the lighting changes.
If calibration times out, try more even light and avoid bright reflections.

## Light temperature

After WB calibration the app shows an approximate correlated color
temperature (CCT) if the camera supplies a usable sensor neutral and
color matrices. The readout rounds to 100 K. An asterisk means the
active profile adjusted the estimate. The temperature is for the light
at calibration time. Reset WB if the light changes.

### Use a Q profile in the regular app (2.21.0 or later)

1. In **WCIT Q Diagnostic**, open **Settings → Color temperature calibration**.
   Choose **Copy profile** for your saved Q profile.
2. In **What color is this?**, wait for the camera preview. Open **Settings →
   Color temperature calibration → Import from clipboard**. Check the camera,
   lens, range and **Q · grey 18%** label. Tap **Import** to replace the
   current profile and enable the new one.
3. Calibrate WB with **Photo grey (18%)**. Look for **K* Q**. When the
   reference is paper or white, the camera gains are unavailable or Q is
   outside the profile range, **(no Q)** indicates an unadjusted estimate.
   If no camera estimate is available, the temperature stays blank.

Version 1 profiles still work. Both formats use the same single profile
slot. Keep a copy of the previous JSON before replacing it. Profile editing
and the OnePlus preset are exclusive to the diagnostic app.

### Prepare a Q profile in WCIT Q Diagnostic

This test app has separate storage from both earlier apps. Allow camera
access and wait for the rear preview. On a OnePlus CPH2447 with camera 0
and physical lens 2, open **Settings → Color temperature calibration →
Use VL120 Q preset → Import**. Copy any existing profile first if you
want to keep it. The preset uses VL120 settings of 2500, 5000, 8000
and 9000 K. Lamp settings are approximate references.

Choose **Photo grey (18%)**, calibrate WB on the grey card and look for
**K* Q**. Reset and recalibrate WB after changing the light. **(no Q)**
means the app is showing the camera estimate. Check the reference, lens
and profile range. If the camera cannot estimate CCT the readout is blank.

To make a custom Q profile, use **Create Q from grey history**. Choose
a grey-card WB record for each known lamp setting and enter its kelvin
value. The editor uses the matched WB reference frame, even if the
subsequent capture shows another object. Both Q and kelvin must increase.
Use **Save** and then **Copy profile** to transfer it.

The diagnostic export includes `device.diagnostics.lastCalibrationFrame.q15`
when available. Q equals the camera red/blue gain ratio multiplied by the
WB red/blue coefficient ratio raised to 1.5. The version 2 profile stores
pairs of rounded Q millionths and kelvin. The estimator interpolates
reciprocal kelvin between adjacent Q points without extrapolation.
The original CCT and Duv stay available alongside `cct.calibrated`.

### Use a version 1 profile in either app

1. Copy the profile JSON to the clipboard. Open **Settings → Color
   temperature calibration → Import from clipboard** with the camera open.
2. Check the camera and range, then tap **Import**. This enables the
   profile and replaces any previously saved profile in this app.
3. Calibrate WB as usual. Use **Use calibration profile** to turn the
   adjustment off or on. **Remove profile** asks before deleting it.

The two apps keep separate settings. Each accepts one profile for a
matching manufacturer, model, camera and lens. The app checks the active
lens before applying the profile. It linearly interpolates between
adjacent measured temperatures. Outside the measured interval it shows
the unadjusted estimate. No profile changes RGB, WB gains or saved records.

### Preparing color temperature calibration measurements

Use **WCIT Q Diagnostic** to save one grey card measurement per light
setting. Start with three points covering the warm end, middle and cool
end of the range you use. The app accepts 2–50 points.

For example, set a Ulanzi VL120 RGB to CCT mode at 100% brightness and
use **2500 K, 6000 K and 9000 K**. These are example lamp settings.
A lamp's displayed temperature can differ from its actual output.

Use a matte 18% grey card. Keep the phone, card and light in fixed
positions. Turn off the phone torch and avoid other light sources.
Aim the camera straight at the card and light it from the side at about
45°. Keep the entire 21 × 21 sampling area clear of glare and shadows.

Repeat these steps **for each light setting**.

1. Tap **WB** to reset any active calibration. Set the lamp temperature
   and let the light stabilize.
2. Tap **WB**, select **Photo grey (18%)**, enable **Lock exposure until
   WB resets** if supported, then tap **Next**.
3. Let the preview settle. Press **Capture** once to calibrate WB.
   Wait for **WB✓** to turn green.
4. **Leave the grey card in place.** Press **Capture** again to save
   the card measurement to history.
5. In **History**, press and hold the new entry, choose **Note** and
   record the lamp setting, for example `VL120 6000 K`. Use this value
   as the reference when you create the profile.

You can leave an existing temperature profile enabled. The version 1 editor uses
the original camera estimate (`device.diagnostics.cct`) before profile
adjustment. A neutral grey result after WB is expected.

#### Which history entries can I use?

The version 1 editor lists captures with matched diagnostic metadata and a CCT
estimate from 1500 to 25000 K. The manufacturer and model must match
the current phone. The first point selects the camera and lens for the
profile. Estimates already in the profile are excluded.

Captures without WB qualify only for version 1. For consistent reference points, use
the grey card procedure above. Regular app captures lack the diagnostic
metadata required by the editor.

### Create a version 1 profile in WCIT Q Diagnostic

1. Open **Settings → Color temperature calibration → Create from history**.
2. Select a previous diagnostic capture with a CCT estimate, enter the
   reference light setting in kelvin, then tap **OK**. Use **Add** for
   additional readings from the same camera and lens. Use each estimate once.
3. Tap a pair to edit its reference or remove it. **Save** stores and enables
   the profile. **Edit points** reopens the saved pairs. **Copy profile**
   puts the profile JSON on the clipboard for the regular app.

To check the profile, use a lamp setting between two reference points.
Repeat the grey card procedure with the profile enabled. Look for
`K*` in the live readout. Press and hold the new history entry and
choose **Details** to compare the estimated and calibrated temperatures
with the lamp setting. Changing a profile leaves earlier entries unchanged.

The JSON type is `wcit-cct-profile`, version 1. It includes `manufacturer`,
`model`, `camera`, `physicalCamera` (empty when unreported), and `points`,
an array of 2–50 [estimated K, reference K] integer pairs. Both columns
must increase strictly within 1500–25000 K. A lamp setting is a nominal
reference. Results with other light sources can differ.

## Color history

History holds up to 50 colors. Saving a new color when history is full
removes the oldest entry. The default name is the capture date and time.

- Tap a saved color to copy its HEX and RGB values.
- Press and hold a color to rename it, edit its note, view details, export, share or delete it.
- Only the name and note can change. Clear the name to restore the capture date and time.
  Create color variants separately and give each variant a new ID.

Choose **Note** to write a multiline note, for example the paint brand,
finish or location. Save an empty note to remove it. **Details** shows
the note. Export and Share include it. Tapping a color still copies only
HEX and RGB.

Each capture gets a UUID, even if another capture has the same RGB and time.
Find it in **Details**. Renaming preserves the ID, time and measurement data.
Both the full backup and the single-item export include the ID.

### Export and import

Tap **Export JSON** to copy your history. Paste it into a file to keep a
backup before copying another history to the clipboard.

Tap **Import** in History to read a JSON backup or Markdown blocks from the
clipboard. Review how many entries fit before saving.

- **Merge** adds new IDs in clipboard order until the history is full.
- **Replace** keeps only the first 50 distinct IDs in the clipboard.
  It removes local records outside that selection.
- **Cancel** leaves history unchanged.

Both actions keep the local measurement and name for an ID already saved.
If an ID occurs more than once in the clipboard, the first occurrence wins.
A single-item import of an existing ID shows the saved name and stops.
Deleting a record lets you import its ID again.

Old records without IDs get repeatable IDs from the color and timestamp.
Identical rows in a legacy backup use their occurrence number to stay distinct.
An old individual export cannot distinguish such rows and matches the first.
Save a fresh backup after upgrading to preserve the assigned IDs.

## Measurement history

New captures record the phone manufacturer and model, camera ID, torch
setting, sample width in pixels and app version. A width of 1 means one pixel.
**WB** marks a capture made with a locked white balance. It also stores the
uncorrected color, the type of reference, the average reference RGB rounded
to whole channels and the three gains used for the correction.

Press and hold an entry and choose **Details**. The app shows gains to six
decimal places. Export keeps the underlying values. The original sample
comes from the camera preview before the app applies its correction.
It is not sensor RAW data. Renaming keeps the capture time and details.

If available, the optional `cct` object stores `estimated`, the original
`duv`, and `calibrated` only when the profile applied. History details
and catalogue v10 show the saved values. Duv is the signed distance
from the blackbody locus before profile adjustment. JSON and Markdown
exports preserve the values. Older records remain valid.

### Transfer measurements

Open **Settings → Export all history**. Choose **Copy all** for the clipboard
or **Share all** for the Android share menu. Both send one Markdown block
per measurement, in history order, separated by blank lines. Paste the full
history into one note. An empty history leaves the clipboard unchanged.

For one measurement, press and hold a history entry and choose **Export item**
or **Share**. Tap an entry to copy only its HEX and RGB values.
Exports include saved camera and device details when available.

Use **History → Import** to restore one block, its JSON object, several
blocks or a full JSON backup. For one block, review the item before adding
it at the top. At 50 entries, this removes the last item. Importing leaves
live calibration unchanged.

## Use the catalogue in OMN-Go

1. Download [WhatColorIsThisCatalog.md](WhatColorIsThisCatalog.md) as a
   raw Markdown file. On Android, open it with [OMN-Go](https://github.com/mvbasov/OMN-Go)
   or share the file to OMN-Go. On desktop, use **Incoming notes → Receive a note**.
   Open the imported note from **Incoming notes**. Only install note scripts
   from sources you trust.
2. In WhatColorIsThis, use **Share all** or share one item. Select OMN-Go. In the
   Quick Note panel tap **Save**. You can also paste the clipboard export
   into the catalogue editor directly.
3. Edit **Quick Notes**. Copy all the blocks from the first opening line
   with three backticks and `whatcoloristhis` through the final three
   backticks. Leave the Quick Notes timestamp and separator behind.
4. Edit the catalogue. Paste the blocks on their own lines above the
   `<!-- WCIT renderer` marker. Leave a blank line on each side. Add your
   own Markdown headings, descriptions and photographs between blocks.
5. Save and view the note. Each row shows the final color and name.
   Tap the row to see the full name, color values, available capture details
   and copy buttons. Tap it again to collapse it. You can open several rows
   to compare colors. Check the records before deleting the Quick Notes copy.
6. Tap **Copy item** and use **History → Import** in WhatColorIsThis
   to restore the item. **Copy HEX** and **Copy RGB** copy only the color.

Opening the catalogue leaves the Markdown source intact. If the view shows
JSON, check the opening line and version,
and make sure the script is still at the end of the note.

To update, back up your populated note. Replace only the section from the
`<!-- WCIT renderer` marker to the end with the same section of the new file.
Keep your headings, notes and color blocks above that marker.

### Import Android history into the catalogue

At the top, **+** opens one color. **Expand all** opens every color and
changes to **Collapse all**. The controls affect only catalogue entries.

1. In WhatColorIsThis, open **History → Export JSON**. The **Copy all**
   command under Settings uses Markdown, a different format.
2. In the catalogue, press **Import JSON**. Paste the array or select a
   JSON or text file. On Android you can paste from the keyboard.
3. Press **Import new records**. The catalogue reports the imported,
   duplicate and invalid counts. It adds the new records at the top in
   export order with their IDs, notes and capture data intact.

Each UUID is accepted once, ignoring letter case. The first valid entry
wins within a batch. Existing names and notes stay unchanged. Records
without a valid ID are skipped. Equal colors with different IDs are kept.
A malformed JSON array causes no changes. Import needs write access.

### Export or delete selected colors

The toolbar stays below the OMN-Go header while the catalogue scrolls.
Tap **Select**, then tap color rows to check or uncheck them. **All** checks
every row and changes to **None**. The counter shows the selected and total
counts. **Done** clears the selection and restores the expanded rows.

- **Export JSON** copies the selected records in catalogue order. In
  WhatColorIsThis, use **History → Import**. The app holds 50 records.
  Merge keeps existing IDs. Replace discards the old Android history.
  The Android format keeps notes, IDs and capture data, and omits the
  catalogue-only variation type and parent link.
- **Delete** asks for confirmation. Only the selected catalogue records
  are removed. Deletion has no undo. If any selected block changed or
  appears more than once, the entire deletion stops.

### Rename a color in OMN-Go

Expand a measurement or variation, select **Rename**, enter a nonempty
name and press **Save name** or Enter. **Cancel** keeps the old name.
The entry stays in place with its ID, note and measurement data intact.
Renaming affects only the catalogue. Android history keeps its own name.

### Notes on colors

Expand a color and select **Add note** or **Edit note**. Enter plain text
and select **Save note**. Clear the text and save to remove the note.
This updates the same record in place and keeps its ID and measurement.
When creating a variation, the form starts with the source note. Change
or clear it before saving. Each copy has its own note.

The catalogue and Android history are separate. **Copy item** and
**Export item** transfer the note with the color. Importing a duplicate
ID still skips the record, so it cannot overwrite a local note.

### Add a color in OMN-Go

Tap **+** to open the editor. Only this tap requests clipboard text. The
editor accepts HEX (`#abc`, `#12AB34`, `12AB34`), `RGB(18, 171, 52)`,
`HSL(120°, 100%, 50%)` or the combined HEX and RGB text
copied by tapping a history entry.

For a complete record, press and hold a history entry and select **Export
item**. The editor accepts one WhatColorIsThis block or its JSON. Use
**Import original** to keep the original ID, time, name, note and all available
WB and device details. This requires an ID and an unchanged color. The
catalogue checks for duplicate IDs. **Save** creates a separate color
with a new ID, even when you keep the original shade.

If clipboard reading fails or the text is invalid, the editor starts at
neutral grey (`#808080`). Long-press the paste field and choose **Paste**
to supply a color manually. You can also use the sliders. Tap **Save**,
check the name and tap **Save** again. The color goes to the top with a
new ID and no camera, WB or parent data. You can save the starting color
unchanged. Closing without saving leaves the note unchanged.

To check clipboard support on Android, open `WhatColorIsThisClipboardTest.md`
as a separate OMN-Go note. Use **Export item** on one history entry, then tap **+** in the test note.
The test reports automatic reading and manual pasting separately.
It does not save clipboard text or modify your catalogue.

### Edit a copy in OMN-Go

Expand a row and tap **Edit copy**. The left swatch stays fixed. The right
swatch shows your draft. Switch between **HSL** and **RGB**, drag a slider
or tap **−** or **+** for a single step.

- **H next 30°** advances to the next multiple of 30° and wraps to 0°.
- **S 50 / 100%** sets saturation to 100% from 50–99% and to 50% otherwise.
- **L 50%** sets lightness to 50%.

If the measurement includes both colors, **WB correction** switches between
two independent drafts. On starts from the saved corrected color. Off starts
from the original camera color. **Undo** and **Reset** affect only the active
draft. Closing the panel keeps both drafts until you reload or leave the page.

To keep a changed color, tap **Save copy**, enter a name and tap **Save copy**
again. OMN-Go inserts the variation at the top of the list. Each variation
has a new ID, creation time and `type` of `variation`. Its `parentId` records
the source ID when available. Camera and WB data stay with the measurement.

To delete a measurement or variation, expand its row, tap **Delete** and
confirm the name and color. This removes only that block from the catalogue.
Other variations, photos, notes and Android history stay in place.
Deletion has no undo. Use **Copy item** first if you want a backup.

Saving and deleting require write access to the note. Avoid simultaneous edits because
OMN-Go saves the whole note. If the source block changed or appears twice,
the editor stops the save. **Copy item** on the naming screen copies the
variation for manual insertion above the renderer or import into WhatColorIsThis.
The Android app keeps the color, name, note, timestamp and ID. Catalogue-only fields
`type` and `parentId` are lost on Android re-export.

### Single-item format, version 1

The following example uses illustrative measurement data.

````markdown
```whatcoloristhis
{
  "version": 1,
  "id": "9cfc8d86-24ad-48f0-8001-87cf6b2da432",
  "name": "Oak",
  "note": "Kitchen shelf\nMatte finish",
  "timestamp": 1797704130000,
  "hex": "#B4875A",
  "original": "#C88750",
  "wb": {
    "reference": "photo_grey_18",
    "measured": [200, 180, 160],
    "r": 0.9, "g": 1, "b": 1.125
  },
  "device": {"manufacturer": "Example", "model": "Phone", "camera": "0"},
  "flash": false,
  "sampleSize": 21,
  "appVersion": "2.14.0"
}
```
````

The optional `note` field is a plain text string. Empty notes are omitted.
Older records without notes remain valid. Use Android version 2.17.0 or
later to retain notes when saving and exporting records.

New exports include a UUID in `id`. Older blocks can omit it.
Required fields are `version`, `name`, `timestamp` (Unix milliseconds) and
`hex` (#RRGGBB). The app omits `original` and `wb` for uncalibrated captures.
Reference IDs are `paper`, `photo_white` and `photo_grey_18`. Device, torch,
sample size and app version travel together when available. Older records
can have only the basic fields or WB gains alone. The **Export JSON** backup
remains a JSON array. Use **History → Import** for that array.

## Build a signed APK locally

Run these commands from the repository root with Docker installed.
The image includes JDK 17, Gradle, and Android SDK 35.

```bash
./make_builder.sh
```

For an update, place the original signing keystore in the repository root
as `release.keystore`. If the file is missing, the container generates a
new key. Keep a private backup of the keystore and its credentials.

Create a local `.env` file with your signing credentials. The build script
reads it as Bash code. Quote literal passwords, especially if they contain
spaces or dollar signs. For a new keystore, use the same password for both
entries.

```bash
KEYSTORE_PASSWORD='your-keystore-password'
KEY_PASSWORD='your-key-password'
KEY_ALIAS='release_key'
```

Run the first build online to populate the caches.

```bash
./make_apk.sh
```

Subsequent builds can use the local image and cached dependencies with
network access disabled. Add `--info` to either mode for Gradle diagnostics.

```bash
./make_apk.sh --offline
```

The script keeps Gradle and Android tool data under
`${XDG_CACHE_HOME:-$HOME/.cache}/WhatColorIsThis/`. After clearing the
cache or changing dependencies, run an online build again. The image
supplies the SDK packages. If an SDK package is missing, update the
Dockerfile and rerun `./make_builder.sh`.

The signed APK is in `app/build/outputs/apk/release/`.
The version name and code are in [app/build.gradle](app/build.gradle).

### Optional camera diagnostics

Run `./make_apk.sh --diagnostic` (or add `--offline` with a warm cache).
The **WCIT Q Diagnostic** APK uses `net.basov.whatcoloristhis.diagnostic.q`.
It has its own history, permissions and settings. Omit the flag to build
the normal app. Install only the normal APK for everyday use.

Use **History → Export JSON** in the diagnostic app. Each new measurement
includes `device.diagnostics`. For a calibrated color, `lastCalibrationFrame`
contains the same fields for the last of the five accepted reference samples.
The existing `wb.measured` remains the five-sample average.

- `timestampNs` is the image timestamp in nanoseconds. Only an exact sensor
  timestamp match from the current session supplies metadata. If `matched`
  is false, the color is still saved. Repeat the capture or recalibrate if
  the reference frame is missing.
- `exposureNs`, `iso`, `postRawBoostPercent`, `aeState`, `aeLock`, `awbState`,
  `awbLock`, `afState` and `focusDistance` are reported Camera2 values.
  State numbers use Android constants. Focus distance uses the device's
  lens calibration units. Unsupported fields are omitted.
- `gainsRggb` contains camera gains in red, green-even, green-odd and blue
  order. The app's separate WB coefficients remain in `wb`.
- `neutralColorPoint` is the estimated scene white in native sensor RGB.
  Check it on the saved sample and in `lastCalibrationFrame`. A logical
  camera may also report `physicalCameraId` for each frame.
- `device.diagnostics.sensor` contains the selected camera's available
  `referenceIlluminant1/2` codes and `colorTransform1/2` and
  `calibrationTransform1/2` matrices. Each matrix has nine numbers in
  row-major order. Missing fields indicate unavailable or unusable data.

### Estimated light temperature in the diagnostic export

When you save a color, the diagnostic build estimates correlated color
temperature from Camera2's scene neutral. It uses the DNG dual-illuminant
method with inverse-temperature interpolation and finds the nearest
blackbody color in CIE 1960 UCS. The calculation does not use the selected
pixel color or adjust the preview, saved color or WB coefficients.

Look in `device.diagnostics` for the sampled frame and in
`device.diagnostics.lastCalibrationFrame` for the grey card reference.
Each matched frame can include these values.

- `cct` is the estimated temperature in kelvin, rounded to an integer.
- `duv` is the signed distance from the Planckian locus. Positive values
  are above the locus and negative values are below it.
- `matrixCameraId` identifies the camera that supplied the matrices.
  The app tries the active physical camera first and falls back to the
  selected camera. The neutral point comes from the same capture result
  in both calculations. It may represent the logical camera.
- `logicalEstimate` contains the selected camera's estimate for comparison
  when a physical profile worked and both estimates are available.

`device.diagnostics.physicalSensors` stores the queried profiles by ID.
A null entry indicates a failed lookup. The original `sensor` is unchanged.
No estimate is saved for an unmatched frame, missing or invalid neutral,
unusable profiles, or a result outside 1500–25000 K or |Duv| above 0.05.
Each profile needs two distinct supported illuminants (codes 17–23) and
both pairs of matrices. These estimates describe the camera's white point.
They can differ substantially from a light source's nominal setting.

The diagnostic build uses the same exposure and white balance requests as
the regular app. Export directly before uninstalling. The regular app
discards diagnostic fields on import.

## Test color formatting and camera sampling

After building the Docker image, run `./test_colors.sh`. The tests use
the image offline and mount the project read-only. To run directly with
a local JDK 17 or newer, use `./test_colors.sh --local`.

The tests check channel limits, HEX, RGB and HSL formatting, and white balance. Synthetic YUV frames cover point
and rectangle sampling, padded rows, and both planar and interleaved
chroma. These tests run before release signing outside the app module.

## Test color history and settings

Run `./test_history.sh` to check JSON export and import, legacy data,
invalid records, ID matching, the 50-entry limit and reset behavior. The same command
checks settings defaults, persistence and sampling sizes. If your builder
predates the history tests, run `./make_builder.sh` once to update it.

The builder downloads and verifies an Android JSON JAR when it builds the
image. The test runs offline with in-memory preferences and a test version
of Android's color functions. These files stay outside the APK. The release
workflow runs both test suites before it reads the signing key.

With JDK 17 or newer, run `./test_history.sh --local`. Set
`ANDROID_JSON_JAR` to the absolute path of the JAR specified in the
Dockerfile. If unset or empty, the script looks for
`~/.local/share/WhatColorIsThis/android-json.jar` and then
`/opt/android-json.jar`. To copy the JAR from the builder once, run

```sh
mkdir -p "$HOME/.local/share/WhatColorIsThis"
cid=$(docker create alpine-android-builder) &&
  docker cp "$cid:/opt/android-json.jar" "$HOME/.local/share/WhatColorIsThis/"
docker rm "$cid"
```

## Publish a GitHub release

Configure these GitHub Actions repository secrets for the
[release workflow](.github/workflows/release.yml).

| Secret | Value |
|---|---|
| `KEYSTORE_BASE64` | Base64-encoded keystore. On Linux, use `base64 -w 0 release.keystore`. |
| `KEYSTORE_PASSWORD` | Keystore password |
| `KEY_ALIAS` | Signing key alias |
| `KEY_PASSWORD` | Signing key password |

Push a tag matching `v*` to build the signed APK and attach it to a GitHub
release. To build an APK without publishing a release, run the workflow
manually on a branch and download the build artifact.
