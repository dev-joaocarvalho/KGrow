#!/usr/bin/env bash
# Roda no emulador do GitHub: os testes de fluxo e depois o APK final (o mesmo que vai para o celular)
# recebendo toques aleatórios. Falha se um teste falhar ou se o app fechar ou travar.
# Se quem cair for o emulador, e não o app, deixa o arquivo aparelho/emulador-caiu para o envio tentar de novo.
set -u
APP=com.kgrow.app
APK=app/build/outputs/apk
status=0
rm -rf aparelho && mkdir -p aparelho

etapa() { echo "== $(date +%T) $*"; }
# Sem o limite, o adb espera para sempre por um aparelho que não existe mais
a() { timeout "${LIMITE:-60}" adb "$@"; }
vivo() {
  [ "$(a shell echo ok 2> /dev/null | tr -d '\r')" = ok ] && return
  echo "::warning::O emulador parou de responder em: $1"
  echo "$1" > aparelho/emulador-caiu
  free -m
  sudo dmesg | grep -iE "out of memory|killed process|segfault|qemu" | tail -5
  exit 1
}

etapa "Instala a versão de teste"
LIMITE=240 a install -r -g $APK/debug/app-debug.apk || { vivo "instalar o app"; exit 1; }
LIMITE=240 a install -r $APK/androidTest/debug/app-debug-androidTest.apk || { vivo "instalar os testes"; exit 1; }

etapa "Testes de fluxo"
a logcat -c
LIMITE=1200 a shell am instrument -w "$APP.debug.test/androidx.test.runner.AndroidJUnitRunner" | tee aparelho/fluxos.txt
a logcat -d > aparelho/logcat-fluxos.txt
if ! grep -qE "^OK \([0-9]+ tests?\)" aparelho/fluxos.txt; then
  vivo "testes de fluxo"
  a exec-out screencap -p > aparelho/0-fluxos.png
  echo "::error::Um teste de fluxo falhou no Android"
  status=1
fi

etapa "Instala o APK final"
a uninstall "$APP.debug.test" > /dev/null; a uninstall "$APP.debug" > /dev/null; a uninstall "$APP" > /dev/null
LIMITE=240 a install $APK/release/app-release.apk || { vivo "instalar o APK final"; exit 1; }
a logcat -c
a shell monkey -p "$APP" -c android.intent.category.LAUNCHER 1 > /dev/null
sleep 10
a exec-out screencap -p > aparelho/1-abertura.png
a shell pidof "$APP" || { vivo "abrir o app"; echo "::error::O APK final não ficou aberto"; status=1; }

# Sem teclas de sistema: a ideia é ficar dentro do app
etapa "Toques aleatórios"
LIMITE=720 a shell monkey -p "$APP" -s 7 --throttle 60 --pct-syskeys 0 --pct-anyevent 0 \
  --ignore-security-exceptions -v 5000 > aparelho/toques.txt 2>&1
code=$?
a exec-out screencap -p > aparelho/2-depois-dos-toques.png
a logcat -d > aparelho/logcat.txt
etapa "Fim dos toques: código $code"
tail -3 aparelho/toques.txt

if grep -E "CRASH: $APP|NOT RESPONDING: $APP" aparelho/toques.txt; then
  echo "::error::O app fechou ou travou durante os toques aleatórios"
  grep -A40 -E "CRASH: $APP|NOT RESPONDING: $APP" aparelho/toques.txt | head -80
  status=1
elif [ $code -ne 0 ]; then
  vivo "toques aleatórios"
  # 124 é só o limite de tempo num emulador lento
  [ $code -ne 124 ] && { echo "::error::Os toques aleatórios pararam antes do fim"; status=1; }
fi
exit $status
