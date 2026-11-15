REALMFORGE TWO-FORM DRAGON BREATH - ACTUAL PNG TEXTURES
===================================================

Seven individual true-alpha RGBA textures for a future code update.
These are NOT yet installed in the Realmforge mod; no code has been modified.

Runtime: assets/bannerclaim/textures/particle/ (256x256 RGBA)
Source-size masters: masters_512/ (512x512 RGBA)
Previews: previews/ (opaque checkerboard to illustrate alpha only)

Travel sprites are intentionally elongated. Rotate/align them with particle velocity in the renderer; do not use them as unrotated square puffs.
At collision, switch to the round impact bloom and low rolling ground sprite.
Textures alone do not provide motion, animation, dynamic lighting, game collision, or Photon2 effects.

EXISTING V5 IMPACT/ROUND FIRE
The original V5 round flame sprites are provided unmodified in
original_v5_round_fire_preserved/. Do not discard them: the next update
can keep those as the existing billowing/ground layer, using the new
impact/ground PNGs as optional extra detail rather than a replacement.
