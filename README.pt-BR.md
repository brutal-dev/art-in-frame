<p align="center">
  <img src="icon.png" alt="Ícone do app Art in Frame" width="128" />
</p>

# Art in Frame

> [English](README.md)

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)
[![Min API](https://img.shields.io/badge/minAPI-24%2B-brightgreen.svg)](https://developer.android.com/about/dashboards)
[![Platform](https://img.shields.io/badge/Platform-Android%20TV-3DDC84.svg)](https://developer.android.com/tv)
[![Language](https://img.shields.io/badge/Language-Kotlin-blue.svg)](https://kotlinlang.org)

**Screensaver para Android TV** open source que transforma sua TV em uma galeria de
arte digital: obras de domínio público emolduradas digitalmente com realismo,
legendas estilo museu, crossfades suaves e navegação por D-pad.

<p align="center">
  <img src="docs/screenshots/home.png" alt="Tela inicial" width="820" />
  <br />
  <em>Home — identidade, resumo dinâmico, prévias empilhadas e CTAs</em>
</p>

<p align="center">
  <img src="docs/screenshots/screensaver.png" alt="Screensaver (dream)" width="820" />
  <br />
  <em>Screensaver — moldura dourada barroca, passepartout e placa de legenda de museu</em>
</p>

## O que o app oferece

- **Molduras digitais** — 5 estilos (Sem moldura, Preta, Carvalho, Nogueira,
  Dourada barroca) com materiais fotográficos/3D assados, passepartout texturizado
  (larguras, liga/desliga) e parede de galeria onde a obra não cobre.
- **Adaptação da moldura ao quadro** — o conjunto emoldurado segue a proporção da
  obra (sobra em preto absoluto) em vez da proporção da tela.
- **Slideshow do screensaver** — 50 obras curadas de domínio público (RN-02/RN-04
  estritos: paisagem 1,3–2,1), troca a cada 2 min com crossfade ~1,5 s,
  pixel-shift periódico e escurecimento gradual após inatividade.
- **Placa de legenda de museu** — placa de aço escovado com a linha completa
  `título · artista · ano · museu`, visível ~20 s por obra, fade in/out, ocultável.
- **Presets de cor** — Original, Tela matte, Luz quente, Alto contraste
  (matriz de cor + sobreposição de linho).
- **Resoluções** — Automático (nativa da TV, até 4K), 720p, 1080p, 2160p.
- **UI multilíngue** — pt-BR, inglês e espanhol (sistema + seleção manual).
- **UX TV-first** — D-pad em tudo, anéis de foco visíveis, hub de configurações
  com 4 submenus (Moldura, Tela, Obra, Sistema), home com prévias empilhadas e
  prévia completa do screensaver.
- **Privacidade por design** — zero dados pessoais; permissões mínimas;
  catálogo embutido no APK (sem fetch remoto por padrão).

## Requisitos

- JDK 17+
- Android SDK (compileSdk 37)
- Aparelho ou emulador Android TV (API 24+)

## Build e execução

```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Depois habilite como screensaver do sistema: **Configurações → Protetor de tela
(Dreams) → Art in Frame**. A home mostra "Screensaver ativo" quando o app está
selecionado.

## Testes

```bash
./gradlew testDebugUnitTest          # testes unitários + JaCoCo (domain/data >= 70%)
./gradlew connectedDebugAndroidTest  # testes de componente em TV (dispositivo/emulador)
./gradlew lint ktlintCheck           # lint + ktlint
```

## Estrutura do projeto

- `app/` — o app Android (Jetpack Compose for TV + `DreamService` screensaver)
- `docs/` — requisitos, spec UX/UI, arquitetura, auditorias e status
- `docs/screenshots/` — capturas de home e screensaver usadas neste README
- `icon.png` — ícone atual do app (gerado por `docs/assets/gen_icon.py`)

## Contribuindo

Veja [CONTRIBUTING.md](CONTRIBUTING.md). Commits seguem
[Conventional Commits](https://www.conventionalcommits.org).

## Licença e créditos

MIT — veja [LICENSE](LICENSE). Assets e fontes de terceiros (OFL, Iconoir ISC,
CC0/domínio público) creditados em [NOTICE.md](NOTICE.md).

Desenvolvido por [@brutal-dev](https://github.com/brutal-dev).