<div align="center">

<img src="icon.png" alt="Ícone do app Art in Frame" width="120" />

# Art in Frame

**Screensaver para Android TV** open source que transforma sua TV em uma
galeria de arte digital: obras de domínio público emolduradas digitalmente
com realismo, legendas estilo museu, crossfades suaves e navegação por D-pad.

[![Release](https://img.shields.io/github/v/release/brutal-dev/art-in-frame?label=release&color=D4AF37)](https://github.com/brutal-dev/art-in-frame/releases/tag/v1.0.1)
[![License: MIT](https://img.shields.io/badge/license-MIT-yellow)](LICENSE)
[![Min API](https://img.shields.io/badge/minAPI-24%2B-brightgreen)](https://developer.android.com/about/dashboards)
[![Platform](https://img.shields.io/badge/platform-Android%20TV-3DDC84)](https://developer.android.com/tv)
[![Language](https://img.shields.io/badge/language-Kotlin-blue)](https://kotlinlang.org)
[![Privacy](https://img.shields.io/badge/privacidade-zero%20dados%20pessoais-brightgreen)](#o-que-o-app-oferece)

[English](README.md) · [Release 1.0.1](https://github.com/brutal-dev/art-in-frame/releases/tag/v1.0.1) · [Créditos](NOTICE.md) · [Contribuindo](CONTRIBUTING.md)

</div>

---

## Telas

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/home.png" alt="Tela inicial" width="100%" /><br /><em>Home — identidade, resumo dinâmico, prévias empilhadas e CTAs</em></td>
    <td align="center"><img src="docs/screenshots/screensaver.png" alt="Screensaver (dream)" width="100%" /><br /><em>Screensaver — moldura dourada barroca, passepartout e placa de legenda de museu</em></td>
  </tr>
</table>

---

## O que o app oferece

| Área | O que você obtém |
| --- | --- |
| **Molduras digitais** | 5 estilos (Sem moldura, Preta, Carvalho, Nogueira, Dourada barroca) com materiais fotográficos / 3D assados, passepartout texturizado (larguras, liga/desliga) e parede de galeria onde a obra não cobre. |
| **Adaptação da moldura** | O conjunto emoldurado segue a proporção da obra (sobra em preto absoluto) em vez da proporção da tela. |
| **Slideshow** | 50 obras curadas de domínio público (paisagem 1,3–2.1 estrita), troca a cada 2 min com crossfade ~1,5 s, pixel-shift periódico e escurecimento gradual após inatividade. |
| **Placa de legenda de museu** | Placa de aço escovado com a linha completa `título · artista · ano · museu`, visível ~20 s por obra, fade in/out, ocultável. |
| **Presets de cor** | Original, Tela matte, Luz quente, Alto contraste (matriz de cor + sobreposição de linho). |
| **Resoluções** | Automático (nativa da TV, até 4K), 720p, 1080p, 2160p. |
| **Idiomas** | pt-BR, inglês e espanhol (sistema + seleção manual). |
| **UX TV-first** | D-pad em tudo, anéis de foco visíveis, hub de configurações com 4 submenus (Moldura, Tela, Obra, Sistema), home com prévias empilhadas e prévia completa do screensaver. |
| **Offline-first (fallback)** | O screensaver roda **sem internet**: o catálogo de 50 obras e todas as imagens vão dentro do APK (assets `res:`); se um catálogo remoto for configurado, falha no fetch cai na cópia embutida (RN-07); zero chamadas de rede em runtime por padrão. |
| **Privacidade por design** | Zero dados pessoais; permissões mínimas; catálogo embutido no APK (sem fetch remoto por padrão). |

---

## Instale na sua TV Android

O app não está na Play Store — faça sideload. O caminho mais fácil sem cabos é
pelo **LocalSend** (compartilhamento local de arquivos open source pela sua
rede Wi-Fi/LAN, sem internet):

1. Instale o **LocalSend** na TV/box (o APK Android está em
   [localsend.org](https://localsend.org); se a TV ainda não tiver seletor de
   arquivos, faça o bootstrap uma vez pelo caminho USB abaixo).
2. No PC/phone que baixou o `app-release.apk` do
   [Release v1.0.1](https://github.com/brutal-dev/art-in-frame/releases/tag/v1.0.1),
   abra o LocalSend e envie o arquivo para a TV.
3. Na TV, abra o `app-release.apk` recebido (gerenciador de arquivos ou
   notificação de download) e permita "instalar apps desconhecidos" para ele.
4. Habilite como screensaver do sistema: **Configurações → Protetor de tela
   (Dreams) → Art in Frame**. A home mostra "Screensaver ativo" quando
   selecionado.

Caminhos alternativos: **pendrive USB** (copie o APK e abra com o gerenciador
de arquivos da TV) ou **adb na rede local** (`adb connect <ip-da-tv>:5555` e
depois `adb install -r app-release.apk`).

## Solução de problemas

- **O screensaver não inicia após inatividade:** antes de suspeitar do app,
  verifique dois estados do dispositivo — (1) `settings get global stay_on_while_plugged_in`
  deve ser `0` (com `1` a tela nunca dorme e o dream nunca é convocado);
  (2) nenhum wakelock de tela brilhante está segurando (`dumpsys power`): o
  `UndimDetectorWakeLock` do sistema pode vazar após um dream interrompido e
  bloquear triggers posteriores — reinicie a box para limpá-lo.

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

| Caminho | Conteúdo |
| --- | --- |
| `app/` | O app Android (Jetpack Compose for TV + `DreamService` screensaver) |
| `docs/` | Requisitos, spec UX/UI, arquitetura, auditorias e status |
| `docs/screenshots/` | Capturas de home e screensaver usadas neste README |
| `icon.png` | Ícone atual do app (gerado por `docs/assets/gen_icon.py`) |

## Contribuindo

Veja [CONTRIBUTING.md](CONTRIBUTING.md). Commits seguem
[Conventional Commits](https://www.conventionalcommits.org).

## Licença e créditos

MIT — veja [LICENSE](LICENSE). Assets e fontes de terceiros (OFL, Iconoir ISC,
CC0/domínio público) creditados em [NOTICE.md](NOTICE.md).

Desenvolvido por [@brutal-dev](https://github.com/brutal-dev).