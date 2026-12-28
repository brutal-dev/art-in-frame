# Etapa 7 — Segurança

**Data:** 2026-12-26 · **Skill:** `sdlc-seguranca` · **Entradas:** `docs/03-arquitetura.md` §7 (STRIDE), `docs/01-requisitos.md` (RNF-06/RNF-07), **OWASP Top 10:2025** (top10.owasp.org, conferido em 2026-12-26), ASVS como checklist de revisão.

**Natureza do app:** cliente Android puro (TV screensaver) — **sem servidor, sem API HTTP, sem contas, sem banco**. Itens de servidor (CORS, rate limiting, cabeçalhos HTTP, sessão/autenticação) são **N/A** e justificados em §4. Testes de entrada maliciosa executados **somente no ambiente próprio** (repositório + emulador `tvtest`), conforme regra da skill.

---

## 1. Escopo e método

1. Verificação de cada mitigação da modelagem STRIDE (`docs/03-arquitetura.md` §7) — §3.
2. Revisão do código contra OWASP Top 10:2025 com ASVS como checklist — §4.
3. Dependências vulneráveis (RNF-07) + segredos no código e no histórico — §2.
4. Teste de entradas maliciosas no ambiente autorizado (próprio) — §6.
5. Registro de achados com severidade, evidência, correção e reteste — §5.

## 2. Evidências coletadas (comandos e saída real, 2026-12-26)

| Verificação | Comando / fonte | Resultado |
|---|---|---|
| Vulnerabilidades de dependências | `POST https://api.osv.dev/v1/query` (ecossistemas `Android` e `Maven`) para as **12 dependências diretas** de `app/build.gradle.kts` | **0 vulnerabilidades** em todas (tabela §2.1) |
| Dependabot alerts (GitHub) | `gh api repos/brutal-dev/art-in-frame/dependabot/alerts?state=open` | **HTTP 403 — "Dependabot alerts are disabled for this repository"** → alerta desabilitado no repo; OSV usado como alternativa (§5 F-03) |
| OWASP dependency-check | Decisão do usuário 2026-12-26 (adiado para esta etapa). Docs oficiais (github.com/dependency-check/DependencyCheck): desde **9.0.0 (jan/2024)** usa a **NVD API**; chave de API **"Highly Recommended"**; sem chave, rate limit ≈ 1 requisição/8 s → sync inicial inviável | **Não executado sem chave NVD** (§5 F-03); alternativa OSV + recomendações |
| Segredos no histórico | `git grep -I -n -E "(AKIA[0-9A-Z]{16}\|ghp_[A-Za-z0-9]{36}\|github_pat_[A-Za-z0-9_]{20}\|sk-[A-Za-z0-9]{20}\|BEGIN (RSA\|EC\|OPENSSH )?PRIVATE KEY)" $(git rev-list --all)` | **0 ocorrências** em todas as revisões |
| Arquivos de chave no tree | `git ls-files \| grep -E "\.(jks\|keystore\|pem\|p12\|pfx\|key)$"` | **0 arquivos** |
| Logs no app | `grep -E "Log\.\|println\|print\(\|Timber\|android\.util\.Log" app/src/main` | **0 ocorrências** (RNF-07: nada vaza; A09 N/A) |
| Permissões e exports | `app/src/main/AndroidManifest.xml` | Apenas **`INTERNET`** (RNF-06); exports mínimos (§3) |

### 2.1 OSV — dependências diretas (todas com 0 vulns)

| Dependência | Versão | OSV (Android/Maven) |
|---|---|---|
| androidx.core:core-ktx | 1.13.1 | 0 / 0 |
| androidx.activity:activity-compose | 1.9.2 | 0 / 0 |
| androidx.compose.ui:ui | 1.13.1 | 0 / 0 |
| androidx.compose.foundation:foundation | 1.13.1 | 0 / 0 |
| androidx.compose.material3:material3 | 1.5.0 | 0 / 0 |
| androidx.tv:tv-material | 1.1.0 | 0 / 0 |
| androidx.tv:tv-foundation | 1.0.0 | 0 / 0 |
| io.coil-kt.coil3:coil-compose | 3.7.0 | 0 / 0 |
| io.coil-kt.coil3:coil-network-okhttp | 3.7.0 | 0 / 0 |
| org.jetbrains.kotlinx:kotlinx-serialization-json | 1.13.0 | 0 / 0 |
| org.jetbrains.kotlinx:kotlinx-coroutines-android | 1.11.0 | 0 / 0 |
| androidx.datastore:datastore-preferences | 1.3.0 | 0 / 0 |

## 3. Verificação STRIDE (`docs/03-arquitetura.md` §7)

| Ameaça | Mitigação planejada | Verificação em código (evidência) |
|---|---|---|
| **S**poofing (CDN ↔ app) | HTTPS somente; validação de schema; fallback embutido | **Validado + reforçado (F-02):** `CatalogModels.toDomainOrNull` agora restringe referências de imagem a `res:` ou `https://` (rejeita `file://`, `content://`, `http://`); `CatalogRepository.parseCatalog` valida schemaVersion e exclui obras inválidas individualmente (RN-02/RN-04); fallback RF-10/RN-07 testado (`CatalogRepositoryTest`). Fetch remoto do CDN = Etapa 8 (esquema já endurecido). |
| **T**ampering (APK; cache) | Assinatura de release no CI; schema + limite de decode; LRU | **Parcial:** assinatura de release = Etapa 8 (F-04, keystore debug até lá); decode limitado por `ImageRequest.size` (RF-09, F6) e cache LRU com teto (`ImageLoaderFactory` 300 MB default); cache grava **somente bytes de imagem pública**. |
| **R**epudiation | Sem telemetria/servidor | **Validado:** 0 logs no código (§2); nenhuma dependência de analytics/telemetria em `build.gradle.kts`. |
| **I**nformation disclosure | Segredos só no gerenciador do CI; cache só bytes públicos; permissão mínima | **Validado:** varredura de segredos no histórico e no tree = 0 (§2); cache em `cacheDir` só com bytes de imagem; manifest com apenas `INTERNET`. |
| **D**enial of service | 3 camadas de fallback (RF-10/RNF-03) | **Validado:** `CatalogRepository.resolve` (Remote → Embedded → Unavailable) coberto por teste unitário; falha de parse nunca derruba o app (A10). |
| **E**levation of privilege | Sandbox; sem root; `INTERNET` + dream/launcher | **Validado:** manifest exporta apenas `ArtDreamService` (protegido por permissão de sistema `BIND_DREAM_SERVICE`) e `MainActivity` (launcher obrigatório); sem content provider; `allowBackup=false`. |

## 4. OWASP Top 10:2025 — revisão com ASVS como checklist

| # | Risco | Status | Evidência / justificativa |
|---|---|---|---|
| A01 | Broken Access Control | **OK** | Exports mínimos (§3); sem provider/intent com dados sensíveis; dados do app isolados no sandbox (sem permissão de storage). |
| A02 | Security Misconfiguration | **Corrigido (F-01)** | `allowBackup=false`; **`usesCleartextTraffic="false"` adicionado** (API 24–27 permitia cleartext por padrão; 28+ já bloqueia no targetSdk 36). Sem `networkSecurityConfig` desnecessário. |
| A03 | Software Supply Chain Failures | **Limitação aceita (F-03)** | Versões pinadas exatas em `build.gradle.kts`; OSV 0 vulns; `NOTICE.md` para assets. Lacunas: Dependabot desabilitado no repo; dependency-check sem chave NVD inviável agora → Etapa 8 (CI + Dependabot/chave). |
| A04 | Cryptographic Failures | **N/A OK** | App não guarda segredos nem dados sensíveis; cache = bytes públicos; DataStore guarda apenas preferências de UI (RNF-09). Nenhuma criptografia própria necessária. |
| A05 | Injection | **Corrigido (F-02) + limitado** | Sem SQL/WebView/eval de código; parse JSON tipado + validação de domínio; **whitelist de esquema de imagem** (`res:`/`https://`) com teste regressivo. Limite de tamanho de resposta do fetch remoto = Etapa 8 (F-05). |
| A06 | Insecure Design | **OK** | Modelo STRIDE (§3); fallbacks em camadas; **zero dados pessoais** por design (RNF-07/LGPD). |
| A07 | Authentication Failures | **N/A** | Sem contas, sem servidor, sem sessão. |
| A08 | Software or Data Integrity Failures | **Parcial (F-04)** | Gate de schemaVersion + validação por obra no parse; **assinatura de release pendente (Etapa 8)** — keystore debug até lá. |
| A09 | Security Logging and Alerting Failures | **N/A OK** | Nenhum log (nada vaza); cliente offline sem servidor para alertar. |
| A10 | Mishandling of Exceptional Conditions | **OK** | Falha de parse/catálogo → cadeia de fallback, nunca tela de erro (testado: malformado/futuro/null); falha de carregamento de imagem não interrompe o slideshow (RF-09 "sem erro visível"). |

## 5. Achados, correções e reteste

| ID | Severidade | Achado | Correção | Reteste |
|---|---|---|---|---|
| **F-01** | Baixa | Cleartext HTTP permitido por padrão em API 24–27 (minSdk 24); alvo futuro could downgrade para HTTP | `android:usesCleartextTraffic="false"` no manifest | Build + 44 unitários + connected verdes (§6) |
| **F-02** | Baixa | Esquema de URL de imagem irrestrito no parse: catálogo remoto malicioso/comprometido poderia apontar o Coil para `file://`, `content://` ou `http://` | Whitelist `res:`/`https://` em `ArtworkDto.toDomainOrNull`; obra com esquema inseguro é excluída | Novo teste `catalogo_rejeita_obras_com_esquema_de_imagem_nao_seguro` (file/content/http rejeitados; https aceito) — 44/44 verdes |
| **F-03** | Info (limitação) | OWASP dependency-check inviável sem chave NVD (sync inicial com rate limit ~8 s/requisição); Dependabot desabilitado no repo | Alternativa executada: OSV (0 vulns, §2.1). Recomendações: **habilitar Dependabot alerts** (usuário, aba Security) ou **chave NVD no CI (Etapa 8)** | — (aceitação do risco pendente do usuário) |
| **F-04** | Info (limitação) | Release assinado com keystore **debug** até a Etapa 8 (STRIDE T) | Etapa 8: chave de release nos segredos do CI + assinatura do AAB | — (Etapa 8) |
| **F-05** | Info (limitação) | Fetch remoto do catálogo (CDN) ainda não existe (`resolve(null, embedded)`); ao habilitar na Etapa 8: exigir HTTPS na URL do catálogo + limite de tamanho de resposta | Endurecimento do lado imagem já antecipado (F-02) | — (Etapa 8) |
| **F-06** | Info (correção de fixture) | Fixture `catalog-embedded.json` usava `asset://`, esquema que o app **nunca resolveu** (dados mortos); catálogo embutido real usa `res:` | Fixture alinhada ao catálogo real (`res:starter_temeraire`) | `resolve_prefere_remoto_e_cai_para_embutido` verde |

**Reteste consolidado (pós-correções, 2026-12-26):** `testDebugUnitTest` **44 testes, 0 falhas** (43 anteriores + 1 novo); `connectedDebugAndroidTest` verde em `tvtest(AVD) - 11`; `lintDebug` **0 erros / 14 avisos** (mesma baseline da Etapa 6, nenhum do código do app); APK debug reinstalado no emulador após connected.

## 6. Teste de entradas maliciosas (ambiente autorizado = próprio)

- **Esquemas de imagem maliciosos** (`file://`, `content://`, `http://`): rejeitados no parse — teste unitário regressivo (§5 F-02).
- **JSON malformado / schemaVersion futuro / nulo:** fallback em camadas sem erro visível — testes existentes (`json_malformado_e_fatal_para_fallback`, `schema_version_futuro_e_fatal_para_fallback`, `resolve_prefere_remoto_e_cai_para_embutido`).
- **Obra inválida individual** (proporção, período, licença fora de PD/CC0): excluída sem derrubar o catálogo — `parse_valido_mantem_obras_validas_e_exclui_invalidas`.
- **Acesso a recursos de outro usuário:** sem provider/permissão de storage; cache isolado em `cacheDir`; `allowBackup=false` — verificado por manifest (§3).
- Não executado: ataques a terceiros, DoS, fuzzing remoto (fetch CDN = Etapa 8).

## 7. Riscos restantes (aceitação do usuário pendente)

1. **F-03** — sem SCA baseado em NVD rodando localmente (Dependabot desabilitado; dependency-check sem chave NVD). Mitigação parcial: OSV limpo hoje + recomendações para Etapa 8.
2. **F-04** — assinatura de release debug até a Etapa 8.
3. **F-05** — fetch remoto do catálogo pendente (Etapa 8), com endurecimento já preparado.
4. Verificações em **dispositivo físico** (RNF-01, dream do sistema, D-pad avançado) = Etapa 8, como na Etapa 6.

## 8. Nota obrigatória

> Esta revisão foi conduzida por IA com checklists (OWASP Top 10:2025, ASVS, STRIDE) e evidências reprodutíveis. **Não substitui um pentest profissional** antes da publicação pública do repositório/apk.

## Critério de saída

- Nenhuma falha **alta ou crítica** aberta: ✔ (F-01/F-02 corrigidas e retestadas; demais achados = limitações/risks registrados).
- Riscos restantes aceitos pelo usuário: **pendente de aprovação nesta sessão** (§7).

---

## 9. Re-revisão — 2026-12-28 (deltas: R57–87, remoção do CI, reescrita do histórico, repo público)

**Escopo:** mudanças desde a revisão de 2026-12-26 — rodadas R57–87 (foco D-pad, `AifDialog`, molduras HD, stack da home, opções de material), acervo 18 obras (R62), assets HD (R59/R65–81), **remoção do CI** (decisão do usuário: "Deixe o CI fora desse projeto, não é necessário"), **reescrita do histórico de commits para inglês** + force-push, repositório se tornando **público** (portfólio pessoal).

### 9.1 Evidências (comandos e saída real, 2026-12-28)

| Verificação | Comando / fonte | Resultado |
|---|---|---|
| Segredos estritos no histórico **reescrito** (43 commits) | `git grep -I -n -E "(AKIA…\|ghp_…\|github_pat_…\|sk-…\|xox…\|BEGIN … PRIVATE KEY\|AIza…\|ya29.)"` em cada rev de `git rev-list main` | **0 ocorrências** |
| Referências a **nomes** de segredos (não são segredos) | `AIF_KEYSTORE` (checagem de gradle property em `build.gradle.kts`) e `secrets.AIF_KEYSTORE_BASE64` (`ci.yml` já removido, presente no histórico) | **Inocuo** — só nomes; valores nunca commitados (prática padrão) |
| Arquivos de chave no tree | `git ls-files \| grep -E "\.(jks\|keystore\|pem\|p12\|pfx\|key)$"` | **0 arquivos** |
| Logs no app (case-sensitive) | `Select-String -CaseSensitive "Log\.[dviwe]\(\|println\(\|Timber\|android\.util\.Log"` em `app/src/main` | **0 ocorrências** (RNF-07/A09 válidos) |
| Manifest | sem mudança desde a revisão | apenas `INTERNET`; `allowBackup=false`; `usesCleartextTraffic=false`; dream = `BIND_DREAM_SERVICE`; `MainActivity` = launcher |
| Acervo R62 (18 obras) | parse de `assets/starter-pack/catalog.json` | esquemas **100% `res:`**; licenças **100% PD**; whitelist F-02 intacta (`isSafeImageRef` — `CatalogModels.kt:77`) |
| Dependências | `git log -- app/build.gradle.kts` | **inalteradas** desde a revisão (tabela §2.1 segue válida) |
| OSV **manual** (substitui o job do CI removido) | `python scripts/osv-audit.py` | **0 vulnerabilidades** nas 13 dependências diretas |
| IP LAN em arquivos commitados | `git grep -E "10\.0\.0\.[0-9]+\|192\.168\.[0-9]+\|172\.(16-31)\.[0-9]+"` | **1 ocorrência** → corrigida (**F-07**) |

### 9.2 Achado da re-revisão

| ID | Severidade | Achado | Correção | Reteste |
|---|---|---|---|---|
| **F-07** | Baixa → **corrigida** | IP LAN da tvbox (mascarado aqui: `10.0.0.x:5555`) commitado em `docs/09-audit-tvbox.md` — o repositório se tornará público (portfólio) | Substituído por descrição genérica ("conectada por adb na LAN do usuário — IP não registrado no repo"); o IP também foi mascarado nesta tabela | Varredura de faixas IP no working tree = **0** (após mascarar esta tabela) |

### 9.3 Impacto da remoção do CI nos achados

- **F-03:** recomendação "chave NVD no CI" fica sem objeto; `scripts/osv-audit.py` permanece para execução **manual** (re-executado em 2026-12-28 = 0 vulns). Aceitação do risco inalterada.
- **F-04:** assinatura de release via secrets do CI → procedimento **manual** (`docs/08-deploy.md` §3); keystore continua fora do repo; keystore debug até assinar.
- **A03 (cadeia de suprimentos):** gate OSV automático no CI não existe mais → auditoria manual entra no **checklist de Release** (`docs/08-deploy.md` §3 passo 2).
- **A08 (integridade):** inalterado (parcial, F-04).

### 9.4 Critério de saída da re-revisão

- Nenhuma falha **alta ou crítica** aberta: ✔ (F-07 corrigida e retestada; deltas R57–87 são UI/render — sem nova superfície de rede/permissão; manifest, whitelist e parse inalterados).
- Riscos restantes: F-03/F-04/F-05 (aceitação inalterada) + F-07 (corrigida). **Pendente de aprovação do usuário.**
- Nota §8 vigente: revisão por IA **não substitui pentest profissional** — mais relevante agora que o repo se torna público.