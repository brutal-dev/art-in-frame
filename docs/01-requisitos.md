# 01 — Requisitos: Art in Frame

**Versão:** 1.10 · **Data:** 2026-12-29 · **Status:** ✅ Aprovado pelo usuário até **v1.8** (revisões v1.9–v1.10 **pendentes de aprovação** — rodadas 91–92)
**Revisão:** v1.1 corrige o idioma da interface — cobre **pt-BR, inglês e español** (antes constava "somente inglês"). **v1.2 (2026-12-22, pedido do usuário na Etapa 2):** RF-04 reescrito (legenda discreta estilo etiqueta de museu, sem cobrir a obra); RF-14 ajustado (configurações acessadas via tela inicial); novo **RF-16 — Tela inicial (hub de entrada)**. **v1.3 (2026-12-22, pedido do usuário na rodada 30):** RF-14 ampliado com **seletor de tipo de obra** (seleção única; padrão "Todas (aleatório)"; períodos principais: Renascimento, Barroco, Romantismo e Paisagem do século XIX). **v1.4 (2026-12-22, rodada 32):** RF-14 — período **Modernismo** adicionado à lista de tipos de obra; **controle visível de voltar** exigido em hub e submenus (botão inferior esquerdo). **v1.5 (2026-12-22, rodada 34, auditoria):** RF-14 — "Paisagem do século XIX" **removido** da lista de períodos (taxonomia não-paralela: assunto/século misturado a movimentos; decidida pelo usuário na auditoria §10); **regra de dependência**: com modo de preenchimento = "Preencher tela (crop)", a row de passepartout fica **desabilitada**. **v1.6 (2026-12-22, rodada 53, pedido do usuário):** RF-14 — row **"Sobre"** no tema Sistema com **créditos de desenvolvimento** ("Desenvolvido por @brutal-dev"). **v1.7 (2026-12-23, Etapa 4):** RNF-05 — API mínima **21 → 24** (desvios aprovados pelo usuário: `tv-material` 1.1.0 exige minSdk 23; `coil-compose-android` 3.7.0 exige minSdk 24; ADR-0005 revisado). **v1.8 (2026-12-25, bug F5):** RF-14 — período do tipo de obra sem obras no acervo atual: chip desabilitado + filtro efetivo cai em "Todas (aleatório)" (nunca abertura vazia; direção aprovada pelo usuário). **v1.9 (2026-12-29, rodada 91, pedido do usuário):** RF-04 — temporizador da legenda 10 → **20 s** por obra (o código já vinha em 20 s desde R60-12; labels de config e docs alinhados nesta rodada). **v1.10 (2026-12-29, rodada 92, pedido do usuário):** novo **RF-17 — Adaptar moldura ao quadro**: switch opt-in no submenu Obra; o conjunto emoldurado (banda + passepartout + obra) passa a seguir a proporção da obra, centralizado na tela, com o espaço de sobra em **preto absoluto**; "Preenchimento" desabilitado no modo adaptado (padrão RF-14 v1.5); passepartout mantém o nível configurado; decisões de interface do usuário (entrevista 2026-12-29).

---

## 1. Visão Geral

**Art in Frame** é um aplicativo open source de descanso de tela (*screensaver* / daydream) para **Android TV e Google TV**, projetado para transformar a televisão em uma tela de galeria de arte física: pinturas em modo paisagem de acervos de domínio público dos maiores museus do mundo, emolduradas digitalmente com passepartout e processadas com textura física e calibração de cor ("efeito canvas").

- **Plataforma:** Android TV / Google TV (API 21+)
- **Core feature:** screensaver nativo via `DreamService`
- **Modelo:** **open source, 100% gratuito** — sem compras in-app, sem anúncios, sem rastreamento. *O modelo freemium/pagos foi removido do escopo por decisão do usuário (2026-12-22).*
- **Idioma:** interface multilíngue em **pt-BR, inglês e español** — padrão: segue o idioma do sistema da TV se suportado (fallback: inglês), com seleção manual nas configurações
- **Navegação:** D-Pad do controle remoto (Leanback UI ou Jetpack Compose for TV — decisão na Etapa 3)

## 2. Usuários e Contexto

| Perfil | Descrição |
|---|---|
| Espectadores / donos de TV | Pessoas com Android TV ou Google TV que querem um descanso de tela com aparência de galeria de arte física |
| Comunidade open source | Usuários que instalam via APK/sideload, auditam o código e contribuem com o projeto |

**Contexto de uso:** a TV está ociosa; o app roda como screensaver do sistema, exibindo obras emolduradas em rotação. Qualquer botão do controle encerra o screensaver; a tela de configurações é acessada ao abrir o app pelo launcher.

## 3. Escopo

### 3.1 Dentro do escopo (MVP)

1. Screensaver nativo via `DreamService`, selecionável nas configurações de screensaver do sistema.
2. Exibição de obras horizontais curadas (proporção 1.3:1–2.1:1) de acervos de domínio público (Art Institute of Chicago, The Met, Rijksmuseum).
3. Rotação de obras a cada 2 minutos com crossfade suave.
4. Cartão informativo discreto (título, artista, ano, museu) com temporizador e opção de ocultação permanente.
5. 5 estilos de moldura digital + passepartout ajustável + modos de preenchimento (crop inteligente / ajuste sem cortes).
6. 4 presets de cor / efeito canvas (Original, Tela Matte, Luz Quente, Alto Contraste).
7. Resolução adaptativa: 720p, 1080p, 2160p e Automático (nativa da TV, teto 4K).
8. Resiliência offline com fallback de 3 camadas (Starter Pack embutido → cache LRU em disco → fluxo de decisão sem internet).
9. Proteção contra burn-in: pixel shifting (30 min), transições suaves, escurecimento gradual (60 min, configurável).
10. Tela inicial (hub) e tela de configurações navegáveis por D-Pad, com persistência das preferências.
11. Interface multilíngue (pt-BR, inglês, español): detecção do idioma do sistema + seleção manual nas configurações; fallback para inglês.

### 3.2 Fora do escopo (MVP)

| Item | Motivo |
|---|---|
| Compras in-app, freemium, molduras/curadorias/presets premium, qualquer monetização | Decisão do usuário (2026-12-22): app open source, tudo gratuito |
| Idiomas além de pt-BR, inglês e espanhol (ex.: francês, alemão) | Escopo de idiomas fixado em 3 (decisão do usuário, 2026-12-22) |
| Contas de usuário, sincronização em nuvem, upload de obras pelo usuário | Não existe no MVP |
| Obras verticais ou quadradas | Curadoria estritamente paisagem |
| Anúncios, analytics, telemetria | App open source sem rastreamento |
| Interatividade durante o screensaver (além de encerrá-lo com botão) | Comportamento nativo do `DreamService` |
| Outras plataformas (celular, desktop, iOS) | Foco Android TV |
| Escurecimento gradual em timer próprio de "tempo até escurecer" maior que 60 min | Fixado em 60 min (configurável on/off) |

## 4. Requisitos Funcionais (RF)

> Formato: ID · descrição · prioridade (**Obrigatório** / **Importante** / **Desejável**) · critérios de aceite no formato Dado / Quando / Então.

### RF-01 — Screensaver nativo via `DreamService` · Obrigatório
O app deve expor um `DreamService` selecionável como screensaver do sistema nas plataformas Android TV / Google TV suportadas.

- **Dado** o app instalado, **quando** o usuário acessa as configurações de screensaver/daydream do sistema, **então** "Art in Frame" aparece na lista e pode ser selecionado.
- **Dado** "Art in Frame" selecionado como screensaver, **quando** a TV entra em ociosidade (regras do sistema), **então** o screensaver inicia exibindo uma obra de arte emoldurada.
- **Dado** o screensaver ativo, **quando** o usuário pressiona qualquer botão do controle, **então** o screensaver é encerrado e o sistema retorna à tela anterior; o app permanece ativo até nova interação.

### RF-02 — Rotação de obras a cada 2 minutos · Obrigatório
Com o screensaver ativo, o app deve transicionar para a próxima obra a cada 2 minutos de exibição contínua, usando crossfade suave (fade-out/fade-in), sem flashes de luz branca.

- **Dado** o screensaver exibindo uma obra, **quando** decorrem 2 minutos de exibição contínua, **então** a próxima obra é exibida via crossfade, sem quadro intermediário de luz branca.
- **Dado** a rede indisponível ou com falha/timeout, **quando** a transição de 2 minutos ocorrer, **então** a próxima obra vem do cache local ou do Starter Pack, sem interromper o slideshow nem a moldura.
- **Dado** o app recém-iniciado como screensaver, **quando** a primeira obra é carregada, **então** o slideshow inicia normalmente (o cronômetro de 2 minutos conta a partir da exibição da obra).

### RF-03 — Curadoria estritamente paisagem de acervos de domínio público · Obrigatório
O app deve exibir apenas obras horizontais (largura > altura, proporção entre 1.3:1 e 2.1:1) provenientes de acervos de domínio público (Art Institute of Chicago, The Met, Rijksmuseum).

- **Dado** o catálogo de obras, **quando** uma obra possui proporção fora do intervalo 1.3–2.1 ou é vertical/quadrada, **então** ela é excluída do slideshow.
- **Dado** uma obra exibida, **quando** seu metadado é consultado, **então** ele consta de fonte declarada como domínio público/CC0 do acervo de origem.
- **Dado** o catálogo, **quando** a resolução da imagem é escolhida, **então** apenas resoluções disponíveis no acervo de origem até o teto configurado são solicitadas.

### RF-04 — Legenda discreta da obra (estilo etiqueta de museu) · Importante
O app deve exibir uma legenda discreta com título, artista, ano e museu da obra, **sem cobrir a pintura**: nos modos com moldura, a legenda é uma única linha posicionada sobre a faixa da moldura; no modo "Sem moldura", usa uma faixa translúcida sobre a obra. Com temporizador para desaparecer e opção de ocultação permanente nas configurações.

- **Dado** a legenda habilitada (padrão) e um modo com moldura, **quando** uma obra é exibida, **então** o título, artista, ano e museu aparecem em uma única linha sobre a faixa da moldura, sem recobrir a área da pintura.
- **Dado** o modo "Sem moldura", **quando** uma obra é exibida, **então** a legenda usa uma faixa translúcida sobre a obra (opacidade ≤ 0.6), mantendo a pintura legível por trás.
- **Dado** a legenda visível, **quando** transcorre o temporizador padrão de 20 s por obra (Q2; R60-12/v1.9), **então** a legenda desaparece até a próxima obra.
- **Dado** a opção "ocultar permanentemente" ativa nas configurações, **quando** qualquer obra for exibida, **então** a legenda não é mostrada.
- **Dado** o estado escurecido gradual (RF-13), **quando** a legenda é exibida, **então** mantém contraste ≥ 4.5:1 com seu fundo efetivo.

> Nota: os valores dos metadados (título, artista, ano, museu) são os fornecidos pela fonte do acervo; apenas os rótulos da interface são localizados (RF-15).

### RF-05 — Molduras digitais (5 estilos) · Obrigatório
O app deve oferecer 5 estilos de moldura sobrepostos à imagem (9-patch `.9.png` ou WebP transparente com sombreado interno): Sem Moldura, Preta Minimalista, Madeira Clara, Madeira Escura e Dourada Clássica.

- **Dado** a tela de configurações, **quando** o usuário seleciona um estilo de moldura, **então** a seleção é persistida e aplicada ao screensaver (preview visível na tela de configurações).
- **Dado** uma moldura selecionada, **quando** uma obra é exibida, **então** a moldura é renderizada sobre a imagem com sombreado interno, sem distorcer a proporção da obra.
- **Dado** o estilo "Sem Moldura", **quando** uma obra é exibida, **então** a imagem preenche a área de exibição sem moldura (combina com RF-07).

### RF-06 — Passepartout (margem interna) · Importante
O app deve oferecer opção de passepartout (margem bege/off-white texturizada) com largura ajustável, conferindo aspecto de museu e evitando cortes em obras com proporções menores.

- **Dado** a opção de passepartout habilitada, **quando** uma obra é exibida, **então** uma margem texturizada bege/off-white aparece entre a imagem e a moldura.
- **Dado** o passepartout habilitado, **quando** o usuário ajusta a largura na tela de configurações, **então** a margem é atualizada e persistida.
- **Dado** o passepartout desabilitado, **quando** uma obra é exibida, **então** não há margem interna (apenas moldura, se selecionada).

### RF-07 — Modos de preenchimento da tela · Obrigatório
O app deve oferecer dois modos de preenchimento: **Preencher Tela (crop inteligente)** e **Ajustar com Passepartout (sem cortes)**.

- **Dado** o modo "Preencher Tela", **quando** uma obra com proporção diferente da tela é exibida, **então** a imagem é cortada de forma inteligente (centrando o foco da composição) para preencher a tela, sem barras pretas.
- **Dado** o modo "Ajustar com Passepartout", **quando** uma obra é exibida, **então** a obra aparece inteira, sem cortes, com a margem de passepartout preenchendo o espaço excedente.

### RF-08 — Presets de cor e efeito canvas · Importante
O app deve oferecer 4 presets aplicados em tempo real via `ColorMatrixColorFilter` + overlay sutil de textura: **Original (Museu)**, **Tela Matte (Canvas)**, **Luz Quente / Modo Noturno** e **Alto Contraste / Galeria**.

- **Dado** a tela de configurações, **quando** o usuário seleciona um preset, **então** a seleção é persistida e aplicada ao screensaver.
- **Dado** o preset "Tela Matte", **quando** aplicado, **então** o contraste é suavizado, o pico de brilho levemente reduzido, o tom levemente aquecido (~5000K) e uma micro-textura de linho/tecido é sobreposta à imagem.
- **Dado** o preset "Luz Quente / Modo Noturno", **quando** aplicado, **então** a luz azul e o brilho são acentuadamente reduzidos para ambientes escuros.
- **Dado** o preset "Alto Contraste / Galeria", **quando** aplicado, **então** saturação e nitidez são otimizadas para salas muito iluminadas.
- **Dado** o preset "Original", **quando** aplicado, **então** a imagem é exibida com fidelidade máxima à foto oficial do acervo (sem filtro de cor nem textura).

### RF-09 — Resolução adaptativa · Importante
O app deve oferecer modos de resolução: HD (720p), Full HD (1080p), 4K (2160p) e **Automático** (padrão), onde Automático usa a resolução nativa do display com teto de 2160p, sem medição de banda de rede.

- **Dado** o modo "Automático", **quando** o screensaver inicia em uma TV 4K, **então** as obras são solicitadas/exibidas em até 2160p; em TV 1080p, até 1080p; em TV 720p, até 720p.
- **Dado** o usuário força 720p, **quando** o screensaver executa, **então** apenas resoluções até 720p são solicitadas (economia de dados/banda).
- **Dado** o acervo não disponibiliza a resolução solicitada, **quando** o download ocorre, **então** a maior resolução disponível abaixo do teto é usada, sem erro visível ao usuário.

### RF-10 — Fallback offline em 3 camadas · Obrigatório
O app nunca deve exibir tela preta ou erro de conexão. O fluxo de decisão sem internet é: (1) Starter Pack embutido, (2) cache local LRU em disco (150–500 MB), (3) transição silenciosa para obras disponíveis localmente sem interromper o slideshow ou a moldura.

- **Dado** a internet indisponível (ou requisição com timeout/falha), **quando** o slideshow precisa de uma obra, **então** o app transiciona para obras do cache local ou do Starter Pack, mantendo moldura e transições.
- **Dado** uma obra já baixada em sessão anterior e presente no cache LRU, **quando** ela for selecionada, **então** é servida do cache sem acesso à rede.
- **Dado** o cache exceder o limite configurado (150–500 MB), **quando** novas obras forem baixadas, **então** as obras menos recentemente usadas são removidas (política LRU).

### RF-11 — Starter Pack embutido · Obrigatório
O APK deve incluir 5 a 8 obras-primas de domínio público em WebP otimizado (em `res/drawable-nodpi/` ou `assets/`), utilizáveis mesmo na primeira instalação sem internet.

- **Dado** primeira instalação sem internet, **quando** o screensaver inicia, **então** ao menos uma obra do Starter Pack é exibida, sem erro ou tela preta.
- **Dado** o Starter Pack, **quando** as obras são selecionadas, **então** todas são horizontais (RF-03), de domínio público/CC0 e atribuídas conforme os termos da fonte (RN-02).

### RF-12 — Pixel shifting contra burn-in · Importante
A cada 30 minutos de execução contínua, o app deve deslocar a imagem exibida de forma imperceptível (2–4 px na horizontal e/ou vertical), ciclando entre posições, sem interromper a obra.

- **Dado** o screensaver em execução contínua por 30 minutos, **quando** o ciclo ocorre, **então** a imagem é deslocada 2–4 px, de forma imperceptível, mantendo a obra e a moldura visíveis.
- **Dado** vários ciclos consecutivos, **quando** as posições se repetem, **então** o deslocamento cicla entre um conjunto de posições (não acumula deslocamento indefinidamente fora da tela).

### RF-13 — Escurecimento gradual após 60 minutos · Importante
Com a opção ligada (padrão), após 60 minutos de execução contínua do screensaver sem interação, o app deve escurecer gradualmente a imagem até ~50% de brilho ao longo de 2–3 minutos. Qualquer pressionamento de botão encerra o screensaver normalmente; a próxima execução inicia com brilho normal.

- **Dado** a opção ligada (padrão) e 60 minutos de execução contínua sem interação, **quando** o timer dispara, **então** o brilho desce gradualmente até ~50% em 2–3 minutos.
- **Dado** a opção desligada nas configurações, **quando** o screensaver executa por qualquer duração, **então** o brilho permanece constante.
- **Dado** o escurecimento ocorrido, **quando** o usuário pressiona qualquer botão, **então** o screensaver encerra; na próxima execução o brilho reinicia em 100% (ciclo zerado).

### RF-14 — Tela de configurações (D-Pad) · Obrigatório
O app deve prover uma tela de configurações acessada **a partir da tela inicial (RF-16)**, navegável por D-Pad do controle remoto, cobrindo: seletor de moldura, preset de cor, modo de preenchimento, passepartout (on/off + largura; **desabilitado quando o modo de preenchimento for "Preencher tela (crop)"**), resolução, cartão informativo (temporizador + ocultar permanentemente), escurecimento gradual (on/off), **adaptar moldura ao quadro (switch on/off, RF-17)**, **seletor de tipo de obra** (seleção única: "Todas (aleatório)" como padrão + períodos principais — Renascimento, Barroco, Romantismo, Modernismo; **período sem obras no acervo atual: chip desabilitado e filtro cai em "Todas (aleatório)" — nunca abertura vazia, RN-07**), **seletor de idioma** (pt-BR / inglês / español), **row "Sobre" com créditos de desenvolvimento** (tema Sistema) e **controle visível de voltar** (botão inferior esquerdo, em hub e submenus).

- **Dado** o usuário abre o app pelo launcher e aciona "Configurações" na tela inicial (RF-16), **quando** a tela de configurações carrega, **então** todas as opções acima estão presentes e navegáveis por D-Pad, com estado de foco visível.
- **Dado** o usuário altera qualquer configuração, **quando** sai da tela, **então** a alteração é persistida e aplicada na próxima execução do screensaver.
- **Dado** o usuário pressiona "voltar/sair", **quando** não há mais pilha de navegação, **então** o app fecha sem alterar nada pendente.
- **Dado** o período selecionado não tem obras no acervo atual (ex.: "Barroco" no Starter Pack, que só cobre Renascimento + Romantismo), **quando** o screensaver ou a prévia roda, **então** o filtro cai em "Todas (aleatório)" (rede de segurança RN-07: nunca abertura vazia) e, na tela de configurações, o chip do período vazio aparece **desabilitado** (não selecionável; estado visual padrão de desabilitado).

### RF-15 — Interface multilíngue: pt-BR, inglês e español · Obrigatório
Todos os textos da interface (configurações, cartões, mensagens, descrições de presets) devem estar disponíveis em **português (pt-BR), inglês e espanhol**. O idioma padrão segue o idioma do sistema da TV quando um dos três suportados (fallback: inglês); o usuário pode escolher o idioma manualmente nas configurações.

- **Dado** o idioma do sistema da TV é um dos três suportados e o usuário nunca escolheu idioma manualmente, **quando** o app é exibido, **então** a interface aparece nesse idioma.
- **Dado** o idioma do sistema não é suportado (ex.: francês), **quando** o app é exibido sem escolha manual, **então** a interface aparece em inglês (fallback).
- **Dado** o usuário seleciona um idioma manualmente nas configurações, **quando** a escolha é persistida, **então** a interface passa a usar o idioma escolhido, independentemente do idioma do sistema.
- **Dado** qualquer tela ou elemento do app, **quando** exibido, **então** todo o texto visível está no idioma ativo (valores de metadados das obras seguem a fonte do acervo — RN-05).

### RF-16 — Tela inicial (hub de entrada) · Obrigatório
O app deve prover uma tela inicial acessada pelo launcher, **antes da tela de configurações (RF-14)**, navegável por D-Pad, contendo: identidade do app (nome + tagline), resumo da configuração atual, ação primária "Configurações", ação secundária "Pré-visualizar screensaver" (dispara o `DreamService` imediatamente) e dica de habilitação nas configurações de tela de descanso do sistema.

- **Dado** o usuário abre o app pelo launcher, **quando** o app carrega, **então** a tela inicial é exibida (não a tela de configurações), com foco inicial na ação primária "Configurações".
- **Dado** a tela inicial, **quando** o usuário aciona "Configurações", **então** a tela de configurações (RF-14) é exibida.
- **Dado** a tela inicial, **quando** o usuário aciona "Pré-visualizar screensaver", **então** o `DreamService` inicia imediatamente com a composição da RF-01.
- **Dado** a tela inicial, **quando** exibida, **então** mostra o resumo da configuração atual (moldura, preset, resolução) e a dica de habilitação como tela de descanso do sistema.
- **Dado** a tela inicial, **quando** navegada por D-Pad, **então** todas as ações são alcançáveis com foco visível e ordem direcional coerente.

### RF-17 — Adaptar moldura ao quadro · Importante
O app deve prover uma opção **opt-in** (switch na row "Adaptar moldura ao quadro" do submenu Obra, RF-14): quando ligada, o conjunto emoldurado (banda da moldura + passepartout + obra) passa a seguir a **proporção da obra**, centralizado na tela e escalado para caber inteiro nela; o espaço de sobra ao redor do conjunto é preenchido em **preto absoluto (#000000)** — como uma pintura pendurada em parede preta. A obra aparece **inteira, sem corte e sem distorção** (RF-05).

- **Dado** a adaptação ligada e a proporção da obra diferente da proporção da tela, **quando** o screensaver ou a prévia roda, **então** o conjunto emoldurado mantém a proporção da obra, centralizado na tela, e a área de sobra é preenchida em preto absoluto (pillarbox ou letterbox conforme o caso).
- **Dado** a adaptação ligada e a proporção da obra igual à proporção da abertura **disponível** (tela menos banda e passepartout), **quando** a abertura roda, **então** o conjunto ocupa a tela inteira (sem sobra). Como as espessuras de banda/passepartout são fixas (aprovações R64/R74), a sobra surge nos eixos não limitantes: laterais para obras mais estreitas que a abertura disponível, topo/base para obras mais largas.
- **Dado** a adaptação ligada, **quando** a tela de configurações é exibida, **então** a row "Preenchimento" aparece **desabilitada** (com a abertura na proporção da obra, crop e ajuste coincidem — padrão de desabilitado da RF-14 v1.5) e reativa ao desligar a adaptação.
- **Dado** a adaptação ligada e estilo "Sem moldura", **quando** a abertura roda, **então** o conjunto é passepartout + obra (banda = 0) e o passepartout mantém o nível configurado (decisão do usuário, rodada 92).
- **Dado** a adaptação ligada e o escurecimento gradual (RF-13) ativo, **quando** o diming corre, **então** ele escurece apenas a área da obra; o preto absoluto de sobra não é afetado.

## 5. Requisitos Não Funcionais (RNF)

| ID | Requisito | Medição |
|---|---|---|
| RNF-01 | Desempenho de início: primeira obra totalmente visível | ≤ 2 s a partir de Starter Pack/cache; ≤ 5 s (P95) a partir da rede |
| RNF-02 | Estabilidade de memória: sem OOM/ANR durante o slideshow; imagens decodificadas com downsample para a resolução de exibição (nunca decodificar o original acima do teto de 2160p) | Footprint do processo ≤ 256 MB RSS durante o slideshow; zero crashes por OOM em teste em TV 1080p |
| RNF-03 | Disponibilidade offline: 100% das transições do slideshow成功 sem internet | Nenhuma tela preta ou mensagem de erro de conexão exibida ao usuário com rede desligada |
| RNF-04 | Proteção de painel: redução de luminância pelo escurecimento gradual | ≥ 40% de redução de luminância em ≤ 3 minutos após o timer de 60 min (opção ligada) |
| RNF-05 | Compatibilidade: instalável e funcional em Android TV / Google TV a partir da API **24** (**v1.7**, 2026-12-23: desvio do API 21 aprovado pelo usuário — `androidx.tv:tv-material:1.1.0` exige minSdk 23 e `coil-compose-android:3.7.0` exige minSdk 24; ADR-0005 revisado); `DreamService` reconhecido pelo sistema nas versões suportadas | Smoke test de instalação + screensaver em emulador API 24 e em dispositivo físico mais recente disponível |
| RNF-06 | Segurança: nenhum segredo no repositório (chaves de API de serviços, como Rijksmuseum, injetadas em build time via configuração/CI, nunca commitadas); permissões mínimas (somente o necessário para rede e cache) | Varredura estática do repositório sem credenciais; `AndroidManifest.xml` sem permissões além das justificadas |
| RNF-07 | Privacidade: zero coleta de dados pessoais — sem analytics, sem anúncios, sem contas; único tráfego de rede é para as fontes de arte/metadados | Nenhum SDK de terceiros coletor de dados no app; revisão de dependências na Etapa 7 (segurança) |
| RNF-08 | Acessibilidade e usabilidade TV: todas as telas navegáveis por D-Pad com foco visível; textos do cartão informativo e das configurações com contraste ≥ 4.5:1 (WCAG 2.2 AA) | Auditoria de contraste na Etapa 2 (Gates A/A2) e revisão na Etapa 5 |
| RNF-09 | Cache: disco persistente de 150–500 MB com evicção LRU; carregamento de imagens nunca na thread principal | Limite configurável respeitado em teste de estresse; zero ANR por I/O em thread principal |
| RNF-10 | Transições suaves: crossfade entre obras sem flashes de luz branca | Duração do crossfade ~1,5 s (⚠ Q3); nenhum quadro intermediário com luminância acima das imagens de origem |
| RNF-11 | Internacionalização: todas as strings da UI externalizadas em recursos de string (nenhuma string hardcoded); 3 línguas completas (pt-BR, en, es) | Revisão estática sem strings hardcoded; cobertura de tradução de 100% das chaves nos 3 arquivos de locale |

## 6. Regras de Negócio (RN)

| ID | Regra |
|---|---|
| RN-01 | O app é open source e 100% gratuito: não há compras in-app, anúncios, planos ou recursos pagos. (Freemium removido do escopo por decisão do usuário em 2026-12-22.) |
| RN-02 | Somente obras de domínio público/CC0 de acervos oficiais (Art Institute of Chicago, The Met, Rijksmuseum) entram no catálogo; atribuição/créditos preservados conforme os termos de cada fonte (o cartão informativo já exibe museu e artista). |
| RN-03 | Intervalos fixos do MVP: troca de obra a cada 2 minutos; pixel shifting a cada 30 minutos; escurecimento gradual após 60 minutos de execução contínua (opção on/off). |
| RN-04 | Curadoria estritamente paisagem: largura > altura e proporção entre 1.3:1 e 2.1:1. |
| RN-05 | Idioma da interface: pt-BR, inglês e espanhol no MVP; padrão = idioma do sistema da TV se suportado (fallback inglês), com seleção manual nas configurações. Valores de metadados das obras (título, artista, museu) são os fornecidos pela fonte do acervo; apenas os rótulos da UI são localizados. |
| RN-06 | O screensaver permanece ativo até o usuário pressionar qualquer botão; não há encerramento automático por timer (o escurecimento gradual não encerra o screensaver, apenas reduz o brilho). |
| RN-07 | O app nunca exibe tela preta ou erro de conexão ao usuário: falhas de rede são sempre resolvidas pelas camadas de fallback (RF-10, RF-11). |

## 7. Dados Pessoais (LGPD)

- **O app não coleta, armazena ou transmite dados pessoais.** Não há contas de usuário, cadastro, analytics, telemetria ou anúncios.
- A permissão de rede (`INTERNET`) é usada exclusivamente para obter obras e metadados dos acervos.
- Não há processamento de dados de pagamento (compras removidas do escopo — RN-01).
- Chaves de API de terceiros (ex.: Rijksmuseum) são credenciais de serviço, não dados pessoais, e não podem ser commitadas no repositório (RNF-06).
- Se analytics/crash reporting for adicionado em versão futura, exigirá aviso ao usuário e minimização/anonimização (fora do MVP).

## 8. Premissas

| ID | Premissa |
|---|---|
| P1 | O MVP segue a nota de engenharia do escopo: script de pré-curadoria offline gera um catálogo JSON estático hospedado em CDN (ex.: Cloudflare R2 / GitHub Pages) com apenas obras horizontais verificadas, reduzindo latência e consumo de API na TV. Decisão final (catálogo estático vs. integração direta às APIs) na Etapa 3 (Arquitetura). |
| P2 | As 5–8 obras do Starter Pack são selecionadas pela equipe de desenvolvimento a partir de acervos CC0, em WebP otimizado. |
| P3 | O temporizador do cartão informativo é de 20 s por obra por padrão (Q2; R60-12/v1.9). |
| P4 | Dispositivos-alvo: Android TV / Google TV (API 21+); desenvolvimento com Android Studio, emulador e/ou TV física. Leanback UI vs. Compose for TV é decisão da Etapa 3. |
| P5 | A duração do crossfade é de ~1,5 s (⚠ Q3). |
| P6 | Distribuição: APK sideload e/ou loja de apps aberta (definir na Etapa 8 — DevOps); não há exigência de Google Play Billing (RN-01). |

## 9. Dúvidas em Aberto (⚠)

> Nenhuma dúvida abaixo bloqueia itens obrigatórios. Q2 e Q3 foram confirmadas pelo usuário (2026-12-22).

| ID | Dúvida | Situação |
|---|---|---|
| Q1 | Qual a licença open source do código? | **Em aberto (não bloqueante)** — decidir antes da publicação (Etapa 8). Candidatas: MIT ou Apache-2.0. As obras das fontes permanecem CC0/domínio público, independentemente da licença do código. |
| Q2 | Temporizador padrão do cartão informativo | ✅ Confirmada: 10 s por obra; **atualizado para 20 s** no código (R60-12) — docs/labels alinhados na rodada 91 (v1.9) |
| Q3 | Duração do crossfade entre obras | ✅ Confirmada: ~1,5 s (RNF-10) |
| Q4 | Estratégia de catálogo no MVP: JSON estático em CDN (recomendado pela nota de engenharia) vs. integração direta às 3 APIs | Decisão na Etapa 3 (Arquitetura), com base em P1 |

---

*Documento gerado na Etapa 1 da esteira SDLC (skill `sdlc-requisitos`). Etapa 1 aprovada em 2026-12-22. Próxima etapa: Etapa 2 — UX/UI + protótipo.*