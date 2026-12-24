# Art in Frame

> [English](README.md)

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)
[![Min API](https://img.shields.io/badge/minAPI-24%2B-brightgreen.svg)](https://developer.android.com/about/dashboards)
[![Platform](https://img.shields.io/badge/Platform-Android%20TV-3DDC84.svg)](https://developer.android.com/tv)
[![Language](https://img.shields.io/badge/Language-Kotlin-blue.svg)](https://kotlinlang.org)

**Screensaver para Android TV** open source que transforma sua TV em uma galeria de arte
digital: obras de domínio público emolduradas digitalmente, com legendas estilo museu,
crossfade suave e navegação por D-pad.

## Recursos

- **Molduras digitais** — 5 estilos (Sem moldura, Preta, Carvalho, Nogueira, Dourada
  barroca) + passepartout texturizado.
- **Slideshow de screensaver** — as obras rotacionam a cada 2 minutos com crossfade de
  ~1,5 s, pixel-shift periódico e escurecimento gradual após inatividade.
- **Interface multilíngue** — pt-BR, English e Español.
- **UX pensada para TV** — navegação por D-pad, anéis de foco, hub de configurações e
  submenus.
- **Privacidade por design** — zero dados pessoais; permissões mínimas (rede apenas para
  buscar obras/metadados).

## Requisitos

- JDK 17+
- Android SDK (compileSdk 37)
- Dispositivo ou emulador Android TV (API 24+)

## Compilar e executar

```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Em seguida habilite como screensaver do sistema: **Configurações → Tela de descanso
(Dreams) → Art in Frame**.

## Testes

```bash
./gradlew testDebugUnitTest          # testes unitários + cobertura JaCoCo (domain/data >= 70%)
./gradlew connectedDebugAndroidTest  # testes de componente em emulador TV
./gradlew lint
```

## Estrutura do projeto

- `app/` — o app Android (Jetpack Compose para TV + `DreamService` de screensaver)
- `docs/` — requisitos, especificação UX/UI, arquitetura e status

## Contribuindo

Veja [CONTRIBUTING.md](CONTRIBUTING.md). Os commits seguem
[Conventional Commits](https://www.conventionalcommits.org).

## Licença e créditos

MIT — veja [LICENSE](LICENSE). Assets e fontes de terceiros (OFL, Iconoir ISC,
CC0/domínio público) creditados em [NOTICE.md](NOTICE.md).

Desenvolvido por [@brutal-dev](https://github.com/brutal-dev).