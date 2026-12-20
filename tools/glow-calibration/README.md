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

Findings so far (Streak):
- Lightroom screens the glow in a gamma-encoded space (about 2.4), not linear.
- A pixel's brightest channel sets how much it glows.
- At Warmth 0 the glow is slightly warm and about half as saturated as its sources.
- Streak falls off as one exponential: about 9% of the width at Spread 50.
- Softness is a small vertical blur.
- Best fit so far: RMSE about 0.033 (sRGB, 0..1); free-form ceiling about 0.023.
