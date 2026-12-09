#!/bin/sh
# =====================================================================
# Limites (GeoJSON por linhas) -> mapa/dados/caop2025-novo.mbtiles
# =====================================================================
# Corre DENTRO do contentor do tippecanoe (imagem local pda-tippecanoe, ver tippecanoe/Dockerfile),
# chamado por './pda limites' / '.\pda.ps1 limites' depois do converter.sh, com mapa/dados em /dados.
# Está num script (e não na linha de comandos do pda/pda.ps1) para os dois usarem exatamente o
# mesmo comando, sem problemas de aspas no PowerShell.
#
# Três camadas, cada uma a aparecer a partir de um zoom (o estilo mapa/estilos/pda.json desenha-as):
#   distritos  z4+    concelhos  z6+    freguesias  z9+        (máximo z14; o tileserver faz overzoom)
# --detect-shared-borders: as fronteiras comuns são simplificadas da mesma maneira dos dois lados
# (sem buracos nem sobreposições entre freguesias vizinhas).
set -eu
exec tippecanoe -o /dados/caop2025-novo.mbtiles --force --quiet \
  -n "CAOP2025" -A "© DGT — CAOP2025" \
  -Z4 -z14 --detect-shared-borders --no-tile-size-limit --simplification=4 \
  -L '{"file":"/dados/caop/distritos.geojsonl","layer":"distritos","minzoom":4}' \
  -L '{"file":"/dados/caop/concelhos.geojsonl","layer":"concelhos","minzoom":6}' \
  -L '{"file":"/dados/caop/freguesias.geojsonl","layer":"freguesias","minzoom":9}'
