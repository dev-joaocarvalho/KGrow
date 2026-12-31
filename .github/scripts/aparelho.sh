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
LIMITE=240 a install -g $APK/release/app-release.apk || { vivo "instalar o APK final"; exit 1; }
a logcat -c
abre() { a shell monkey -p "$APP" -c android.intent.category.LAUNCHER 1 > /dev/null 2>&1; sleep 8; }
foto() { a exec-out screencap -p > "aparelho/$1.png"; }
# Onde está um texto (ou a descrição de um ícone) na tela: x1 y1 x2 y2
acha() {
  # Com a tela em movimento a leitura falha, e o arquivo antigo faria a busca passar direto pelo texto
  local n
  for n in 1 2 3 4; do
    a shell rm -f /sdcard/tela.xml
    a shell uiautomator dump /sdcard/tela.xml 2>&1 | grep -q "dumped to" && break
    sleep 2
  done
  a exec-out cat /sdcard/tela.xml | tr '>' '\n' | grep -F -e "text=\"$1\"" -e "content-desc=\"$1\"" | head -1 |
    sed -nE 's/.*bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]".*/\1 \2 \3 \4/p'
}
# Toca num texto, rolando a tela até ele aparecer
toca() {
  local p i
  for i in $(seq 1 "${VEZES:-6}"); do
    p=$(acha "$1")
    if [ -n "$p" ]; then
      set -- "$1" $p
      a shell input tap $((($2 + $4) / 2)) $((($3 + $5) / 2)); sleep 2
      return 0
    fi
    # Devagar, para a lista parar onde o dedo solta
    [ $i -gt 1 ] && a shell input swipe 384 850 384 550 900
    sleep 2
  done
  vivo "tocar em $1"
  echo "::error::No APK final, não achei na tela: $1"
  foto "nao-achei"; a exec-out cat /sdcard/tela.xml > aparelho/nao-achei.xml
  status=1
  return 1
}
escreve() { toca "$1" && a shell input text "$2" && sleep 1; }

etapa "Primeiro acesso no APK final"
abre; foto 1-abertura
toca "Montar meu plano" && toca "Masculino" && escreve "Idade" 25 && escreve "Altura" 178 && escreve "Peso" 78 &&
  for i in 1 2 3 4 5 6; do toca "Continuar" || break; done && foto 2-plano && toca "Começar a treinar" && foto 3-inicio

etapa "Fecha e abre de novo: os dados ficaram?"
a shell am force-stop "$APP"
abre; foto 4-reaberto
[ -n "$(acha "Começar treino")" ] || { vivo "reabrir o app"; echo "::error::Depois de reabrir, o plano não está lá"; status=1; }

etapa "Passeio pelas telas"
toca "Treinos" && foto 6-treinos && toca "Exercícios" && foto 5-exercicios && toca "Voltar"
toca "Dieta" && foto 7-dieta
toca "Progresso" && foto 7-progresso

etapa "Widget na tela inicial"
if toca "Início" && toca "Configurações" && VEZES=14 toca "Widgets" && foto 11-galeria-de-widgets && toca "Adicionar"; then
  # O botão desta janela é do Android e muda de nome conforme a versão
  for b in "Add to home screen" "Add automatically" "ADD AUTOMATICALLY" "Add"; do
    [ -n "$(acha "$b")" ] && { foto 12-pedido-do-widget; toca "$b"; break; }
  done
  a shell input keyevent KEYCODE_HOME; sleep 6; foto 13-widget-na-tela-inicial
  a shell dumpsys appwidget > aparelho/widgets.txt
  grep -q "$APP.*TodayWidgetReceiver" aparelho/widgets.txt || { vivo "widget"; echo "::error::O widget não foi registrado no Android"; status=1; }
fi

etapa "Treino, descanso e notificação"
a shell am force-stop "$APP"; abre
toca "Começar treino" && foto 8-treino && toca "Concluir série" && foto 9-descanso
a shell cmd statusbar expand-notifications; sleep 3; foto 14-notificacao-do-descanso
a shell cmd statusbar collapse; sleep 1

# Sem teclas de sistema: a ideia é ficar dentro do app. Queda de outro app (o teclado do Android 8 cai sozinho)
# não interrompe os toques; o que reprova é o KGrow fechar ou travar, conferido logo abaixo
etapa "Toques aleatórios"
LIMITE=720 a shell monkey -p "$APP" -s 7 --throttle 60 --pct-syskeys 0 --pct-anyevent 0 \
  --ignore-security-exceptions --ignore-crashes --ignore-timeouts -v 5000 > aparelho/toques.txt 2>&1
code=$?
a exec-out screencap -p > aparelho/10-depois-dos-toques.png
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
