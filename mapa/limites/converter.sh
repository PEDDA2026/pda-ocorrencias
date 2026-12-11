#!/bin/sh
# =====================================================================
# Limites administrativos (CAOP2025) -> GeoJSON por linhas, em lat/lon.
# =====================================================================
# Corre DENTRO do contentor do GDAL (ghcr.io/osgeo/gdal:alpine-small-*), chamado por
# './pda limites' / '.\pda.ps1 limites', com mapa/dados montado em /dados:
#
#   entrada: /dados/caop/CAOP_{Continente,RAA,RAM}_2025-gpkg.zip   (descarregados da DGT)
#   saída:   /dados/caop/distritos.geojsonl
#            /dados/caop/concelhos.geojsonl
#            /dados/caop/freguesias.geojsonl
#
# Formato de saída: GeoJSONSeq (uma Feature por linha, sem separador RS), EPSG:4326,
# 6 casas decimais (~10 cm). Uma linha por elemento deixa o servidor ler o ficheiro aos
# poucos e o tippecanoe lê-o tal e qual.
#
# Os GeoPackages são lidos diretamente de dentro dos zips (/vsizip/), sem descompactar.
# Cada zip tem o seu sistema de coordenadas (PT-TM06 no continente, outros nas ilhas);
# o -t_srs EPSG:4326 converte todos para lat/lon.
#
# Atributos (iguais às chaves da BD):
#   distritos:  id (DT, 2)      name
#   concelhos:  id (DTMN, 4)    name  distrito_id
#   freguesias: id (DTMNFR, 6)  name  official_name  concelho_id  concelho_name  distrito_id  distrito_name
#   (name = designação simplificada da CAOP, sem "União das freguesias de ...")
set -eu
cd /dados/caop

# zip | GeoPackage dentro do zip | prefixo das tabelas
FONTES="
CAOP_Continente_2025-gpkg.zip|Continente_CAOP2025.gpkg|cont
CAOP_RAA_2025-gpkg.zip|ArqAcores_GOcidental_CAOP2025.gpkg|raa_oci
CAOP_RAA_2025-gpkg.zip|ArqAcores_GCentral_GOriental_CAOP2025.gpkg|raa_cen_ori
CAOP_RAM_2025-gpkg.zip|ArqMadeira_CAOP2025.gpkg|ram
"

rm -rf tmp
mkdir tmp

converter() {  # $1 = origem, $2 = saída, $3 = SQL
  ogr2ogr -f GeoJSONSeq -lco RS=NO -lco COORDINATE_PRECISION=6 -t_srs EPSG:4326 \
    "$2" "$1" -dialect SQLite -sql "$3"
}

for linha in $FONTES; do
  zip=${linha%%|*}; resto=${linha#*|}; gpkg=${resto%%|*}; p=${resto#*|}
  origem="/vsizip/$zip/$gpkg"
  echo "  $gpkg"
  ogrinfo -ro -so "$origem" >/dev/null   # falha cedo se o zip estiver estragado

  converter "$origem" "tmp/distritos_$p.geojsonl" \
    "SELECT geom, dt AS id, distrito AS name FROM ${p}_distritos"
  converter "$origem" "tmp/concelhos_$p.geojsonl" \
    "SELECT geom, dtmn AS id, municipio AS name, substr(dtmn, 1, 2) AS distrito_id FROM ${p}_municipios"
  converter "$origem" "tmp/freguesias_$p.geojsonl" \
    "SELECT geom, dtmnfr AS id, trim(designacao_simplificada) AS name, trim(freguesia) AS official_name,
            substr(dtmnfr, 1, 4) AS concelho_id, municipio AS concelho_name,
            substr(dtmnfr, 1, 2) AS distrito_id, distrito_ilha AS distrito_name
       FROM ${p}_freguesias"
done

for c in distritos concelhos freguesias; do
  cat tmp/${c}_*.geojsonl > "$c.geojsonl"
  echo "  $c: $(wc -l < "$c.geojsonl") elementos"
done
rm -rf tmp
