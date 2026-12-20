# Glow calibration against Lightroom

Work in progress: fitting M-Film's Glow (fos_dev.c, "the glow, as Lightroom's
Glow panel makes it") to Lightroom's, from exports of one photo.

- Exports: `00.tif` (Glow off) and `01`-`28` (Streak, then Motion, one slider
  changed at a time from Amount 50, Range 50, Spread 50, Warmth 0, Direction 0,
  Softness 50), 16-bit sRGB TIF. They are not in the repo (3 GB); the scripts
  read them from `/home/claude/calib/` (`common.py`, `D`).
- `fitls5.py`, `fitls6.py`: the parametric model, fitted with scipy
  `least_squares` at 1/16 size and checked at 1/8.
- `nonpar2.py`: a free-form fit (kernel bins x source levels), the ceiling a
  1-D streak model can reach.
- `glow_harness.c`: builds the engine's glow block alone on a 720x480 RGB file
  (extract the block from fos_dev.c to `glow_block.c` first).

Findings (Streak and Motion, `joint.py`, one model per style fitted to its 14 exports at once):
- Lightroom screens the glow in light^(1/gm), gm about 2.4-2.5, not in linear light.
- A pixel's brightest channel sets how much it glows; Range moves the threshold and its knee.
- The trail falls off as one exponential, about 7% of the width at Spread 50 (e^(1.45 u) per Spread).
- At Warmth 0 the glow is slightly warm and about half as saturated as its sources.
- Softness is the trail's width across: about 0.3 + 1.6 x softness/100 px of a 648-wide frame.
- +Direction turns clockwise. At Direction 0 a motion trail runs to the right of its light.
- v1 (`joint.py`, branch glow-fit-v1): engine against Lightroom at 720x480, Streak 7.8-16.2 levels
  of 255 average (Range 100 worst), Motion 5.5-10.2.
- v2 (`joint2.py`): fitted on the engine's own 720x480 8-bit print, Range also moves the fall-off
  length and q, softness is a true gaussian. Streak 7.5-13.0, Motion 5.3-9.5.
  Constants: `joint2_streak.json`, `joint2_motion.json`.
- v3 (Streak only, `joint2.py streak` with `k2`, `qr2`, `lr2`, `satr`, `gmr`; Range 0 and 100 counted
  twice): Range bends every part of the model, so both ends fit at once. Streak Range 0 10.2 to 8.4
  (blacks and highlights now level with Lightroom's), Range 100 13.0 to 12.1. Constants:
  `joint2_streak4.json`. Motion keeps v2.
- v4 (Streak): a share of the trail (`cf`, 22%) stays a sharp line, unblurred by Softness
  (`joint2_streak5.json`); Range 0 fitted on its own (`fit05.py`, `streak_low.json`: only the
  near-white glows, full strength, long lines) and met by a straight line from Range 50. Range 0
  8.4 to 8.2; at Range 0 blacks, mid tones and highlights within 0.4 of a level of Lightroom's.
  Lightroom's thinnest lines (1-2 px at 720 wide) come from single bright rows at full size; the
  engine gathers light from the 720x480 print, so those stay softer.
