# KGrow

App Android para montar treinos e acompanhar a evolução na academia. Tema AMOLED (preto puro), tudo salvo localmente no celular.

## Funcionalidades

- **Programas prontos** de hipertrofia para 3, 4 e 5 dias e um programa de Shape em V, importados como rotinas
- **Rotinas** com pastas, cores, séries, faixa de repetições, aquecimento, descanso por exercício e supersets
- **Treino ao vivo**: cronômetro, coluna "anterior" com o último treino, preenchimento automático, tipos de série (aquecimento, drop, falha), RPE opcional, deslizar para excluir série
- **Timer de descanso** automático com vibração, ±15s e pular, também na notificação e na tela bloqueada
- **Recordes**: aviso de PR durante o treino, 1RM estimado (Epley, Brzycki ou Lombardi), tabela de repetições
- **Progresso**: frequência em mapa de calor, volume semanal, séries por músculo, exercícios mais feitos, PRs recentes
- **Histórico** em calendário, resumo do treino, repetir treino, salvar treino como rotina
- **Biblioteca** com ~90 exercícios em português, fotos da execução, passo a passo e dicas, filtros por músculo e equipamento, favoritos e exercícios personalizados
- **Corpo**: peso, % de gordura e cintura com gráfico
- **Calculadora de anilhas** com barra e anilhas configuráveis
- **Personalização**: tema AMOLED/escuro/claro, cor de destaque (presets ou personalizada), Material You, arredondamento, densidade, cards da tela inicial, kg/lb, meta semanal e mais
- **Backup** em JSON (exportar e importar)

## Baixar o APK

Cada push na `main` gera um APK pelo GitHub Actions e publica em **Releases**. No celular, baixe o `.apk` da última release e instale (permita instalar de fontes desconhecidas).

O APK é assinado com o keystore público em `keystore/`, então as atualizações instalam por cima sem perder dados. Para usar um keystore próprio, cadastre os secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` e `KEY_PASSWORD` (trocar a assinatura exige desinstalar a versão anterior).

## Build local

```
./gradlew assembleRelease
```

Requer JDK 17+ e Android SDK 36.

## Créditos

Fotos dos exercícios: [Free Exercise DB](https://github.com/yuhonas/free-exercise-db) (domínio público, Unlicense).
