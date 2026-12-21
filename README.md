<div align="center">

<img src="docs/images/app-icon.png" width="128" alt="M-Film Darkroom for Android">

# M-Film Darkroom for Android

**Your roll, developed on the phone. Full print size, in seconds.**

The camera's own darkroom, in your hand: the same 68 film stocks, the same grain, the same
print sizes, with no computer in the way.

[![Download the latest APK](https://img.shields.io/badge/download-latest-eca834?style=for-the-badge&logo=android&logoColor=white)](https://github.com/IamShika/mfilm-darkroom-android/releases/latest) [![Download the stable APK](https://img.shields.io/badge/download-stable-3b352f?style=for-the-badge&logo=android&logoColor=white)](https://github.com/IamShika/mfilm-darkroom-android/releases/tag/android-v1.2.15)

[![License GPL-2.0](https://img.shields.io/badge/license-GPL--2.0-3b352f)](LICENSE)
[![Latest release](https://img.shields.io/badge/latest-1.2.17-3b352f)](https://github.com/IamShika/mfilm-darkroom-android/releases/latest)
[![Films](https://img.shields.io/badge/films-68-3b352f)](FILMS.md)
[![Android](https://img.shields.io/badge/android-10%2B-3b352f)](#build-it)

</div>

---

Develops the CR2s a **Magic Lantern M-Film camera** shot, on a phone, at full print size, in
seconds instead of the camera's minute a frame. Any other RAW and any photo the phone can read
develops too, with the same film look.

It is a port of the **camera's own darkroom**, not of the closed-source desktop program: the
sources are the GPL-2.0 ones in [`ml-dev/filmos/`](ml-dev/filmos), copied into
`android/app/src/main/cpp/mfilm/`, and the film colour is the same `LOOKnn.LUT` tables the release
puts on the card in `ML/DARKROOM`. Nothing from *Darkrooms* is used or reverse engineered.

## What it does

* pick RAW files (one or many) with Android's file picker — from the phone, an SD card, or a USB
  card reader, the folder `DCIM/100CANON` on a card that came out of the camera
* or **pick straight from the phone's gallery**: the *Pick photos from the gallery* button opens
  the system photo picker (Android 13+) or the image chooser, so Photos and Gallery show up; the
  file picker never lists them because a gallery app is not a file provider
* or open a CR2 from a file manager and share one to it from another app — the frame is added to
  the queue and developed with the film and size already chosen
* the controls are in **tabs under the preview** — **TONES** | **FILMS** | **BLOOM** | **PREVIEW** |
  **SETTINGS** — so the preview stays on screen while you tone, pick the film or set the glow. The
  gallery, Files and Roll buttons sit **above** the preview, and the print settings (size, stamp,
  lossless) sit right above DEVELOP
* see the frame **before** you develop it: the preview panel runs the same engine at its 720 × 480
  print, so the look on screen is the look DEVELOP writes. A **strip of thumbnails** sits under the
  preview — the one on show is ringed in amber, tap another to preview it. Every thumbnail has a
  **tick** to choose what to export, with **All** and **None** beside the count; DEVELOP exports
  only the ticked frames. The frame is decoded once and kept, so a slider or another film redraws it
  in a moment instead of reading the RAW again
* **tone the picture before the film**: Exposure, Contrast, Highlights, Blacks, Whites, Vibrance and
  Black & white sliders sit above the rest of the knobs and are applied to the picture *before* the
  film's colour table, so the film sees the frame as you ask. The preview and every print go
  through the same values, and a saved preset keeps them too
* choose one of the **68 film stocks** on a shelf like the camera's — **RECENT** / COLOUR / SLIDE /
  B&W / CINE, canisters in their box colours, with the film's blurb, ISO and process under the name.
  RECENT remembers the films you used last
* **find a film**: the search box above the tabs looks through every group at once by name, brand,
  key, process or speed, and the star tab is the shelf of your own films — hold a canister to keep
  it there (an amber star pins it on the lid), hold it again to take it off. Both are kept between
  sessions
* **open a roll**: point it at the folder holding `ROLL_NNN.TXT` and the app reads the log, finds
  the frames it lists, takes the film the roll was shot on, and shows them as a contact sheet —
  tap one for a full preview, tick what you want (or select all) and they land in the darkroom
* **grain and sharpening**: a Grain slider sets how much of the stock's own grain the print gets —
  0 leaves it off, 100 is the film as it is, 200 twice as much — and Sharpen adds an unsharp mask
  after the develop (0 off, 100 the whole of the difference between a pixel and its neighbours),
  on the preview and on the print alike. Both are off the engine's own path: grain is the camera's
  own numbers scaled, and sharpening is done to the finished print, whose EXIF is carried over
* **shadows and glow**: a Shadows slider lifts the dark end of the frame (some photos come out
  darker than the phone showed them), and a Glow panel with Lightroom's five styles — Bloom,
  Diffusion, Halation, Motion and Streak — each with Amount, Range (how far down the tones it is
  gathered from), Spread (how far it reaches) and Warmth (its tint). They start at 50, 50, 50, 0
  and Off; every preview and every DEVELOP goes through the values on screen
* **keep a darkroom by name**: *Save this*, above the sliders, stores the film, every knob, the
  print size and the stamp under a name; one tap later puts all of it back, a long press forgets it
* **compare in three ways**, chosen in the PREVIEW tab: **Hold** (press and hold to see the original
  picture), **Slide** (drag a divider across the preview) or **Top / bottom** (the original above the
  rendered frame). What the preview shows is up to you: tick or untick **colour adjustment**, **film
  filter** and **bloom**, pick the **preview resolution** from Default (720 × 480) up to Full, turn
  the **histogram** on or off, and choose whether **pinch to zoom** works. The original picture has
  the film, the colour adjustments and the bloom taken off
* **every slider has a number box** for an exact value and a **reset button** (↺); a **double tap** on
  any slider also puts it back to its default. RESET in the TONES tab resets all the tone sliders
* **full-screen preview**: tap FULL SCREEN above the preview for the same picture on black, with
  pinch zoom and the same compare mode
* **straighten and crop on the preview**: a Straighten slider turns the frame up to 10° either way,
  a Crop row picks the shape (whole frame, 1:1, 4:5, 3:2 or 16:9) and a Zoom slider tightens it. The
  preview turns as the finger moves — no develop — and DEVELOP cuts the print to the same window, so
  what the panel shows is the print that comes out. The crop is the biggest one of that shape that
  still lies inside the turned frame: no corner of the frame is left as a black wedge
* develop into `Pictures/M-Film`, JPEG with the film in its EXIF and the frame's own — the camera,
  the lens, the ISO, the shutter and the focal length the CR2 was shot with go into the print, and
  its caption (the film) is in the XMP too. A roll's prints go into their own
  `Pictures/M-Film/ROLL_NNN`, and every batch adds its frames to a `manifest.csv` beside them (the
  film, every knob — shadows, glow, grain, sharpen — the size, the stamp, the time and the file it
  wrote)
* **stop a roll**: the STOP button beside DEVELOP ends the batch — the frame in progress gives up at
  its next step, the rest of the queue is dropped, and the frames already written stay in the gallery
* **already exported?** — if a print with the same name is in `Pictures/M-Film` (same frame, same
  film, same time), the app asks: **Replace** it, **Keep both** (the new one gets `(1)`, `(2)`, … at
  the end of its name), **Skip** this image, or **Cancel all jobs**. A *Do this to all images in the
  same situation* tick answers the same way for the rest of the batch
* **the app updates itself**: the SETTINGS tab has a **Check for updates** button; it asks GitHub
  for the latest release on launch too, and when there is a newer one the button says so, downloads
  the APK with Android's download manager, and hands it to the installer (Android will ask once to
  allow installs from this app)
* **no cache hoarding**: the RAW copies and intermediate JPEGs a preview or a batch makes are
  working files only — the cache is swept on launch, a frame's copy is dropped when the next one
  is previewed, and the batch folder is emptied when the roll ends
* **share the print** — the last print DEVELOP wrote goes to whichever app the phone offers
  (messages, mail, Drive, a photo editor) from one button under the log
* **print it lossless, or at the quality you choose** — the JPEG's quality 40–100, or a **Lossless
  PNG** with nothing of a JPEG's on the grain
* **export the contact sheet** — the roll screen's *Export the contact sheet* lays the developed
  frames out on one picture, four to a line with the frame numbers under them, writes it into the
  roll's folder in `Pictures/M-Film` and offers it to the share sheet
* **come back to where you were**: the film, the Shadows, Grain, Sharpen and Glow values, the print
  size, the date stamp, the favourites shelf and the frames picked last time are kept, so a roll
  shot on Gold 200 opens on Gold 200 with its trail values where you left them
* **leave the app while it works**: a roll develops in the foreground with a wake lock, so the
  notification shade shows the frame being developed and going to the gallery doesn't stop it

## How big the prints are

From a CR2, the print sizes are the camera's own:

| Print size | Pixels (18 MP body) | What it is |
| --- | --- | --- |
| **Medium** | 1728 × 1152 | a third of the sensor each way |
| **Large** | 2592 × 1728 | half of it |
| **Full** | 5184 × 3456 | all of the frame, as *Darkrooms* prints it |

Medium and Large are fixed: 1728 and 2592 wide on every body. Full is the frame itself, cropped to
its own 3:2 window, so it follows the sensor — an 18 MP CR2 prints 5184 × 3456 and a 24 MP one
5016 × 3344.

Medium and Large are the camera's own two bigger sizes (`FOS_SIZE_M`, `FOS_SIZE_L`); Full is the
port's (`FOS_SIZE_XL`). The camera keeps a bigger print's sums in bands of a megabyte for DIGIC
memory; the phone's build grows the bands to fit and finishes their rows on up to four cores, so a
full 5184 × 3456 print takes the memory a 24 MP frame needs (about 107 MB) and a few seconds. A
phone short of that memory falls back to Large by itself. Full with **Sharpen** on holds two 72 MB
bitmaps while it sharpens: if the heap can't take it, that frame is reported and the roll carries on.

**JPEG quality** (40–100, 92 as it comes) is what the file is written at. **Lossless PNG** writes
the print as a PNG instead, with nothing of a JPEG's on the grain; it is 8 bits a colour (the film
tables are 8-bit, so a wider file would only pad) and carries no EXIF.

## Any file, not just a CR2

A CR2 is decoded by the engine sample by sample, as on the camera. Every other file is developed
from the picture it carries:

* an image (JPEG, PNG, WebP, HEIF) is the picture itself, turned upright by its EXIF
* a RAW of another make (CR3, NEF, ARW, DNG, RAF, ORF, RW2, PEF and the rest) carries a JPEG
  preview inside it; the app finds the largest one — the frame, not the thumbnail — and develops
  that. It is 8-bit, so a CR2 still has the most in it, but the film, the grain and the glow are
  the engine's own either way.

Printed sizes for a picture are its own, never scaled up: **Full is the picture at 1:1**, Large is
half its width and Medium a third (and never smaller than the screen's print). The picture is
decoded at its own size — a 12 MP phone photo develops from all twelve million pixels, so its Large
print is 2000 × 1500 — and only a file too big for the phone's heap is brought down first. A DNG
that is 1024 × 683 therefore prints at 1024 × 683 on Full: the frame only has that many pixels in
it, and the app will not invent the rest. Pick the RAW the card actually holds a full frame in if
you want a full-size print.

## The roll log

The camera's filmroll module leaves a `ROLL_NNN.TXT` in the folder beside the frames:

```
# ML film mode roll log (filmroll module)
roll = 013
film = redscale100
exposures = 24
loaded = 2026-11-25 16:07:36

1 IMG_3657.CR2 2026-11-25 16:08:08 f/4.5
...
```

*Open a roll* asks for that folder (the folder itself, not the text file: Android hands an app a
folder and the app lists what is in it). It matches each listed frame by name and sets the film
from the `film =` line, so a roll imports with the stock it was shot on instead of whatever was on
the shelf.

Frames are matched by their **number**, not their whole name: with the camera in Adobe RGB,
Canon writes `_MG_3687.CR2` while the log records `IMG_3687.CR2` (the module logs Magic Lantern's
file prefix), and the number is what the two have in common. The sheet shows the name the card
has.

A card keeps every log it has written, so a folder can hold several `ROLL_NNN.TXT` — some of them
for rolls whose frames have already been copied off it. The sheet therefore names the log it read
(in the line under the title) and starts with the newest one that still has frames in the folder.
**ROLL LOG** lists all of them, each with how many frames it lists and how many of those are here,
so the right roll is one tap away.

## Build it

No PC needed: push this folder to a GitHub repository (or a fork of
`HNGSeries/mfilm-canon-film-simulation`) and the workflow
[`.github/workflows/build-apk.yml`](.github/workflows/build-apk.yml) builds
`M-Film-Darkroom.apk` on every push — download it from the run's **Artifacts**.

Locally, with JDK 17 and the Android SDK (`platforms;android-34`, `build-tools;34.0.0`,
`ndk;26.1.10909125`, `cmake;3.22.1`):

```sh
cd android
./gradlew assembleRelease
# app/build/outputs/apk/release/app-release.apk
```

**The APK is signed with one key, and it has to be.** Android refuses to install an update whose
signature changed; a debug build is signed with a key the build machine makes up, so every CI run
would hand out an APK the phone treats as a different app, and the old one has to be uninstalled
first. The key therefore lives in the repository's secrets and nowhere else:

| Secret | What it is |
| --- | --- |
| `MFILM_KEYSTORE_BASE64` | the PKCS#12 keystore, base64 |
| `MFILM_STORE_PASSWORD` | its password (the key's is the same) |
| `MFILM_KEY_ALIAS` | `mfilm` |

The workflow writes the keystore out of them, builds with them set as `MFILM_KEYSTORE`,
`MFILM_STORE_PASSWORD` and `MFILM_KEY_ALIAS`, and then checks the finished APK's certificate:
`apksigner verify --print-certs` must show the one signer, `25:5B:C4:…:2F:47:8D`. Without the
secrets it fails rather than ship an APK the phone can't update over.

Builds from **1.2.6** on carry that key. The 1.2.5 APK and earlier were debug-signed with a key made
up on each run, so installing 1.2.6 over one of those means uninstalling it first — copy the prints
out of `Pictures/M-Film` before that, because Android removes the files an app created when the app
goes.

Android **10** (API 29) and up, on arm64, armv7 and x86_64.

## How it works

```
MainActivity.java ──► MfilmNative.java ──► mfilm_jni.c ──► fos_dev.c  (the camera's darkroom)
   pick, choose,        JNI declarations     the bridge      decode CR2, white balance,
   save, progress                                             tone, film table, grain,
                                                              highlight halation, JPEG
                                          port.c: fopen/clock/malloc, as the camera's filmroll.c
```

* `fos_dev_start` reads the CR2 (Canon lossless JPEG in vertical slices), applies the camera's
  white balance, exposes it as a scanner would, and reads the film's `LOOKnn.LUT`.
* `fos_dev_step(40)` does a slice of work at a time, which is what gives the progress bar.
* `fos_dev_big(FOS_SIZE_M | _L | _XL)` makes the bigger print; `fos_jpeg` writes it with EXIF, or
  `fos_png` writes it lossless (zlib), a band of rows at a time.
* The film tables are baked at build time from the film model and the Film-Luts LUTs
  (`ml-dev/filmos/tools/gentables.py`): 53 from LUTs, 9 from spektrafilm, 6 from looks.

The app's sources are in [`android/`](android), and [`android/README.md`](android/README.md) is the
same story with the app's own notes.

## Licence

The camera side and this port are **GPL-2.0** (`LICENSE`), as Magic Lantern is. The film colour
tables are CC BY-SA 4.0 from Pat David's LUTs and spektrafilm — see `THIRD_PARTY.md`. Both are
inside the APK and shown in the app under *Licences*. Not affiliated with Canon, Kodak, Fujifilm or
any film maker.

The camera itself (the film OS that shoots the roll, for 13 Canon bodies) is the rest of this
repository: [`FILMS.md`](FILMS.md), [`ml-dev/`](ml-dev) and `CHANGELOG.md`.
