#!/usr/bin/env bash
# Arma la estructura estándar de Android a partir de los archivos planos del repositorio.
set -euo pipefail

SRC=app/src/main
mkdir -p "$SRC/java/mx/alvirde/legadobautista" "$SRC/res/values" "$SRC/res/xml" "$SRC/res/mipmap-xxxhdpi" "$SRC/assets"

cp MainActivity.kt   "$SRC/java/mx/alvirde/legadobautista/MainActivity.kt"
cp AndroidManifest.xml "$SRC/AndroidManifest.xml"
cp app-build.gradle.kts app/build.gradle.kts
cp strings.xml styles.xml "$SRC/res/values/"
cp file_paths.xml "$SRC/res/xml/file_paths.xml"
cp icon-192.png "$SRC/res/mipmap-xxxhdpi/ic_launcher.png"

for f in index.html devocionales.js articulos.js datos_offline.js articulos_original.json biblia_rvr1960.json \
         himnos.json historia.json principios.json unfbmm_seed.json unfbmm_logo.png \
         00_Himnario_Bautista.pdf Historia_Bautistas_en_Mexico.pdf \
         icon.svg icon-192.png icon-512.png manifest.json; do
  cp "$f" "$SRC/assets/$f"
done

echo "Proyecto Android armado:"
find app -type f | sort
