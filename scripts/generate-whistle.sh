#!/usr/bin/env bash
# Genera el xiulet d'àrbitre que sona quan un compte enrere arriba a zero.
# Dues sinusoides (2350 Hz i 3150 Hz) barrejades, amb tremolo i fades curts:
# so sintetitzat per a aquest projecte, sense mostres de tercers.
# Requereix ffmpeg al PATH. Cal regenerar-lo des de l'arrel del repositori:
#   bash scripts/generate-whistle.sh
set -euo pipefail

out="${1:-app/src/main/res/raw/whistle.ogg}"

ffmpeg -y -hide_banner -loglevel error \
  -f lavfi -i "sine=frequency=2350:duration=2.2" \
  -f lavfi -i "sine=frequency=3150:duration=2.2" \
  -filter_complex "[0:a][1:a]amix=inputs=2:duration=shortest:weights=1 0.7,volume=0.9,tremolo=f=27:d=0.92,afade=t=in:st=0:d=0.02,afade=t=out:st=2.0:d=0.2" \
  -c:a libvorbis -q:a 5 -ac 1 "$out"

echo "Xiulet generat a $out"
