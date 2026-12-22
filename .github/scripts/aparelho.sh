#!/usr/bin/env bash
# Roda no emulador do GitHub: os testes de fluxo e depois o APK final (o mesmo que vai para o celular)
# recebendo toques aleatórios. Falha se o app fechar ou travar.
set -u
mkdir -p aparelho
status=0

./gradlew connectedDebugAndroidTest --stacktrace || status=1

APP=com.kgrow.app
adb logcat -c || true
adb install -r app/build/outputs/apk/release/app-release.apk || exit 1
adb shell am start -W -n "$APP/$APP.MainActivity" || adb shell monkey -p "$APP" -c android.intent.category.LAUNCHER 1
sleep 8
adb exec-out screencap -p > aparelho/1-abertura.png

# Sem teclas de sistema: a ideia é ficar dentro do app
adb shell monkey -p "$APP" -s 7 --throttle 80 --pct-syskeys 0 --pct-anyevent 0 \
  --ignore-security-exceptions -v 6000 > aparelho/toques.txt 2>&1
adb exec-out screencap -p > aparelho/2-depois-dos-toques.png
adb logcat -d > aparelho/logcat.txt

if grep -E "CRASH: $APP|NOT RESPONDING: $APP" aparelho/toques.txt; then
  echo "::error::O app fechou ou travou durante os toques aleatórios"
  grep -A40 -E "CRASH: $APP|NOT RESPONDING: $APP" aparelho/toques.txt | head -80
  status=1
fi
grep -A30 "FATAL EXCEPTION" aparelho/logcat.txt | grep -A30 "Process: $APP" | head -60 || true
exit $status
