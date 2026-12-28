# Etapa 8 — Deploy (DevOps)

**Data:** 2026-12-26 · **Skill:** `sdlc-devops` · **Entradas:** `docs/03-arquitetura.md`, `docs/06-testes.md` (matriz §3), `docs/07-seguranca.md`, perfil `sdlc-arquitetura/stacks/android-tv.md` §"Distribuição".

**Natureza:** cliente Android TV puro (open source, sem servidor). "Deploy" aqui = **publicação do artefato** (GitHub Release); não há servidor próprio para deployar. **Atualização 2026-12-28:** o pipeline CI foi **removido do projeto e a esteira de CI/CD foi declarada NÃO aplicável por decisão do usuário** ("Deixe o CI fora desse projeto, não é necessário") — a publicação passa a ser **manual** (§3) e o gate de qualidade é a matriz local de testes (§1 / `docs/06-testes.md` §7.3). Regra da skill: **nenhuma ação de produção/deploy sem confirmação do usuário** — por isso nenhum Release foi criado nesta etapa (pendência §6).

---

## 1. Pipeline (`.github/workflows/ci.yml`)

> **Removido em 2026-12-28 (decisão do usuário):** o workflow não existe mais; a tabela abaixo é registro histórico do pipeline que existiu até então. Gate atual = matriz local (`testDebugUnitTest`, `ktlintCheck`, `lintDebug`, `jacocoTestReport`, `assembleDebug`).

Ordem da matriz (`docs/06-testes.md` §3), com falha em qualquer etapa bloqueando as seguintes (`needs`):

| # | Job | Comando | Quando roda |
|---|---|---|---|
| 1 | `ktlint` | `./gradlew ktlintCheck` | push/PR/tag |
| 2 | `unit` | `./gradlew testDebugUnitTest` | push/PR/tag |
| 3 | `android-lint` | `./gradlew lintDebug` | push/PR/tag |
| 4 | `connected` | `./gradlew connectedDebugAndroidTest` (emulador TV 1080p API 30, `ReactiveCircus/android-emulator-runner@v2`) | **tag / dispatch / agendamento semanal** (não em push/PR — orçamento de minutos; KVM só em runners maiores) |
| 5 | `coverage` | `./gradlew jacocoTestReport` + **gate LINE domain+data ≥ 70%** | push/PR/tag |
| 6 | `dependency-audit` | `python3 scripts/osv-audit.py` (OSV; substitui dependency-check sem chave NVD — `docs/07-seguranca.md` F-03) | push/PR/tag |
| 7 | `build` | `assembleDebug` + `bundleRelease` (assinado **se** segredos de chave presentes; senão não assinado) + upload de artefatos (retenção 14 dias) | push/PR/tag |
| 8 | `publish` | GitHub Release com APK+AAB via `gh release create` | **apenas tag `v*`** |

- Java 17 (Temurin), cache Gradle (`gradle/actions/setup-gradle@v5`), checkout `@v6`.
- `concurrency` cancela execuções obsoletas do mesmo ref.
- Permissões mínimas: `contents: read` por padrão; `contents: write` só no job `publish`.

## 2. Custo (antes de criar recursos — regra da skill)

- **CI removido (2026-12-28, decisão do usuário):** sem custo de Actions (nenhum workflow existe); gate = matriz local (máquina do desenvolvedor) + auditoria OSV manual (`scripts/osv-audit.py`). Registro histórico abaixo (pipeline que existiu até 2026-12-28):
- **GitHub Free, repositório privado:** 2.000 min/mês de Actions + 500 MB de artefatos (github.com/pricing). Jobs 1–3, 5–7 ≈ 3–6 min cada com cache; job 4 ≈ 10–15 min.
- Se o repo tornar-se **público**, minutos e armazenamento ficam ilimitados (runners Linux maiores disponíveis).
- Nenhuma infraestrutura externa criada nesta etapa (sem servidor, sem CDN pago). Catálogo remoto (F-05) = decisão §6.

## 3. Como publicar

1. **Assinatura de release (F-04):** a chave **nunca** entra no repositório. Com o CI removido (2026-12-28), a assinatura usa **gradle properties locais** (`app/build.gradle.kts`: `AIF_KEYSTORE` = caminho do keystore, `AIF_KEYSTORE_PASSWORD`, `AIF_KEY_ALIAS`, `AIF_KEY_PASSWORD`), passadas via `gradle.properties` local (gitignored) ou `-P` na linha de comando. Sem as properties, `bundleRelease` sai **não assinado** — aceitável para APK de sideload debug, **não** para Play.
   - Gerar a chave localmente (fora do repo): `keytool -genkeypair -v -keystore release.jks -alias art-in-frame -keyalg RSA -keysize 2048 -validity 10000`. **Nunca commitar `release.jks`** (verificado na Etapa 7: varredura de histórico = 0 arquivos de chave).
2. **Tag e Release (manual após a remoção do CI, 2026-12-28):** rodar a matriz local (§1) + `python scripts/osv-audit.py` (auditoria de dependências — substitui o job OSV do CI removido; ver `docs/07-seguranca.md` §9.3) → `git tag v0.x.y && git push origin v0.x.y` → criar o GitHub Release manualmente (`gh release create v0.x.y <apk> <aab>` ou UI do GitHub) com `app-debug.apk` + `app-release.aab`.
3. **Rollback:** `gh release delete v0.x.y --cleanup-tag` + apagar a tag (`git push origin :refs/tags/v0.x.y`); para código: `git revert` + nova tag. Artefato: rebuild a partir da tag anterior (matriz local + `bundleRelease`) ou re-upload do artefato anterior, se disponível localmente (sem retenção de artefatos de CI após 2026-12-28).
4. **Teste de restauração:** clonar o repo limpo (`git clone`), rodar `./gradlew testDebugUnitTest bundleRelease` e comparar o SHA-256 do AAB com o registrado nas **notas de release** (manuais — não há mais log de pipeline). **Pendente:** primeiro Release real (ação de produção — exige confirmação do usuário, §6).

## 4. Backup

- **Código/histórico:** o próprio GitHub (repo remoto) é o backup; tag anotada `v0.1.0` já publicada (aponta para a raiz `d8e1102`, válida após a reescrita do histórico para inglês em 2026-12-28 — o remoto é a fonte da verdade).
- **Artefatos:** assets do GitHub Release (permanentes — upload manual; sem retenção de artefatos de CI após a remoção do pipeline em 2026-12-28).
- **Segredos:** somente fora do repo (keystore de release local, gitignored); nada no repo (verificado na Etapa 7: varredura de histórico reescrito = 0).

## 5. Monitoramento e alertas

- **Sem telemetria no app** (RNF-07 zero dados pessoais — decisão de produto): não há health check de servidor nem crash reporting embutido.
- Monitoramento ativo = **GitHub** (Releases/tags do repo + notificações); sem CI/CD após 2026-12-28 (não há workflows cujas falhas alertar).
- HTTPS/abuse: quando o catálogo remoto (F-05) existir, hospedar em CDN com HTTPS por padrão (GitHub Pages/raw já são HTTPS); sem WAF necessário (arquivo estático público, sem mutação).

## 6. Decisões do usuário (2026-12-26, junto com a aprovação da Etapa 8)

> **Atualização 2026-12-28:** as decisões abaixo seguem válidas, exceto a parte de CI — o pipeline foi **removido e a esteira de CI/CD declarada NÃO aplicável** ao projeto; o repositório tornará-se **público** (portfólio pessoal — decisão do usuário).

1. **Canal de distribuição: GitHub Releases** (sideload APK — padrão open source, gratuito; publicação manual §3 após a remoção do CI). Play (AAB + conta dev + faixas de teste) e F-Droid ficam como opções futuras.
2. **Repo: será tornado público** (decisão do usuário 2026-12-28 — portfólio pessoal). Renome (repo/pacote) é decisão futura do usuário.
3. **Chave de release: manter não assinado por ora.** Procedimento para ativar quando fizer sentido: §3.1 (gerar `release.jks` fora do repo + gradle properties locais).
4. **Catálogo remoto (F-05): bloqueado pelo repo privado** — release asset e `raw.githubusercontent` exigem autenticação que o app não tem; GitHub Pages exige repo público. Adiado até o repo tornar-se público (ou o usuário fornecer host). Endurecimento do lado app já preparado na Etapa 7 (whitelist `res:`/`https://`).
5. **Verificação em dispositivo físico** (RNF-01 re-medição, trigger de dream pelo sistema, D-pad avançado): roteiro §7, execução no aparelho do usuário.
6. **Rollback real: primeiro Release** (ação de produção com confirmação separada — aprovado pelo usuário adiar o teste para esse momento).

## 7. Roteiro de verificação em dispositivo físico (usuário)

```bash
adb connect <IP-da-TV>:5555            # ou USB
adb install -r app/build/outputs/apk/debug/app-debug.apk
# 1. Launcher: app aparece na home da TV (LEANBACK_LAUNCHER) e abre em paisagem.
# 2. Dream: Configurações do sistema > Tela de proteção > "Art in Frame"; aguardar 1 ciclo.
# 3. D-pad: navegação home → hub → submenus → Voltar com o controle remoto físico.
# 4. RNF-01: cronometrar abertura da 1ª obra (rede) e troca seguinte (cache); meta da matriz.
# 5. RF-13/RF-04: legenda e scrim visíveis a 3 m; pixel-shift após 30 min; dim após 60 min.
```

## 8. Primeira execução real do pipeline (2026-12-26)

Run **52040509815** (commit `b0c8a21`, push em `main`), saída real:

| Job | Resultado | Duração |
|---|---|---|
| `ktlint` | ✓ | 37 s |
| `unit` | ✓ (44 testes) | 56 s |
| `coverage` | ✓ gate LINE ≥ 70% | 47 s |
| `android-lint` | ✓ | 45 s |
| `dependency-audit` | ✓ OSV 0 vulns | 10 s |
| `build` | ✓ APK + AAB **não assinado** (`::notice::` esperado sem segredos) | 5 m 43 s |
| `connected` | — pulado em push (por design: tag/dispatch/semanal) | — |
| `publish` | — pulado em push (só tag `v*`) | — |

Iterações registradas (falhas reais corrigidas no pipeline):
- Run 51899406415: `ktlintCheck` exit 126 — `gradlew` sem bit de execução no git → corrigido em `429122f` (`git update-index --chmod=+x gradlew`).
- Run 52039800852: gate de cobertura `FileNotFoundError` — o XML do JaCoCo sai como `jacocoTestReport.xml` (nome da task), não `report.xml` → corrigido em `b0c8a21` (gate aceita os dois nomes).

## 9. Critério de saída da etapa

- Deploy repetível a partir do repositório: ✔ pipeline **verde em execução real** (§8: run 52040509815 — ktlint, unit, coverage, lint, OSV, build) + comandos da matriz verdes localmente.
- Rollback testado: **procedimento documentado (§3.3–3.4); teste real pendente do primeiro Release** (ação de produção — aguarda confirmação do usuário; sem Release criado nesta etapa).
- Monitoramento ativo: ✔ pipeline + notificações GitHub; sem telemetria no app por decisão RNF-07.
- `docs/08-deploy.md` publicado: ✔.