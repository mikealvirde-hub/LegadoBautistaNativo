#!/usr/bin/env bash
# Instala el APK en un emulador Android, lo abre y revisa si se cierra.
mkdir -p resultados

adb install -r apk/app-release.apk || { echo "❌ No se pudo instalar el APK"; exit 1; }
adb logcat -c
adb shell monkey -p mx.alvirde.legadobautista -c android.intent.category.LAUNCHER 1
sleep 35

adb exec-out screencap -p > resultados/01_pantalla_inicio.png
adb logcat -d > resultados/logcat_completo.txt
grep -i "CONSOLE" resultados/logcat_completo.txt > resultados/consola_javascript.txt || true

if grep -q "FATAL EXCEPTION" resultados/logcat_completo.txt; then
  grep -A 30 "FATAL EXCEPTION" resultados/logcat_completo.txt | head -80 > resultados/CRASH.txt
  echo "❌ La app se cerró (FATAL EXCEPTION). Detalle:"
  cat resultados/CRASH.txt
  if [ -n "${GITHUB_STEP_SUMMARY:-}" ]; then
    { echo "### ❌ La app se cerró en el emulador"; echo '```'; cat resultados/CRASH.txt; echo '```'; } >> "$GITHUB_STEP_SUMMARY"
  fi
  exit 1
fi

if ! adb shell pidof mx.alvirde.legadobautista > resultados/pid.txt; then
  echo "❌ La app no quedó en ejecución"
  if [ -n "${GITHUB_STEP_SUMMARY:-}" ]; then echo "### ❌ La app no quedó en ejecución" >> "$GITHUB_STEP_SUMMARY"; fi
  exit 1
fi

echo "✅ La app abrió y sigue en ejecución"
if [ -n "${GITHUB_STEP_SUMMARY:-}" ]; then echo "### ✅ La app abrió en el emulador y sigue en ejecución" >> "$GITHUB_STEP_SUMMARY"; fi
