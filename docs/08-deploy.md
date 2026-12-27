# Etapa 8 — Deploy (DevOps)

**Data:** 2026-12-26 · **Skill:** `sdlc-devops` · **Entradas:** `docs/03-arquitetura.md`, `docs/06-testes.md` (matriz §3), `docs/07-seguranca.md`, perfil `sdlc-arquitetura/stacks/android-tv.md` §"Distribuição".

**Natureza:** cliente Android TV puro (open source, sem servidor). "Deploy" aqui = **publicação do artefato** (GitHub Release) + **pipeline CI repetível**; não há servidor próprio para deployar. Regra da skill: **nenhuma ação de produção/deploy sem confirmação do usuário** — por isso nenhum Release foi criado nesta etapa (pendência §6).

---

## 1. Pipeline (`.github/workflows/ci.yml`)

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

- **GitHub Free, repositório privado:** 2.000 min/mês de Actions + 500 MB de artefatos (github.com/pricing). Jobs 1–3, 5–7 ≈ 3–6 min cada com cache; job 4 ≈ 10–15 min.
- Estimativa: pushes diários sem `connected` ≈ 20–30 min/dia → cabe no orçamento; `connected` semanal + por tag adiciona ~15 min cada.
- Se o repo tornar-se **público**, minutos e armazenamento ficam ilimitados (runners Linux maiores disponíveis).
- Nenhuma infraestrutura externa criada nesta etapa (sem servidor, sem CDN pago). Catálogo remoto (F-05) = decisão §6.

## 3. Como publicar

1. **Assinatura de release (F-04):** a chave **nunca** entra no repositório. Segredos esperados no cofre do provedor (GitHub Actions secrets): `AIF_KEYSTORE_BASE64`, `AIF_KEYSTORE_PASSWORD`, `AIF_KEY_ALIAS`, `AIF_KEY_PASSWORD`. Sem eles, `bundleRelease` sai **não assinado** (aviso `::notice::` no log) — aceitável para APK de sideload debug, **não** para Play.
   - Gerar a chave localmente (fora do repo): `keytool -genkeypair -v -keystore release.jks -alias art-in-frame -keyalg RSA -keysize 2048 -validity 10000`; exportar base64 e colar nos secrets. **Nunca commitar `release.jks`.**
2. **Tag e Release:** `git tag v0.x.y && git push origin v0.x.y` → pipeline roda completo (incl. `connected` na tag) → job `publish` cria o GitHub Release com `app-debug.apk` + `app-release.aab`.
3. **Rollback:** `gh release delete v0.x.y --cleanup-tag` e re-publicar a tag anterior re-executando o `publish` (disparo manual na tag antiga) ou restaurando o artefato da release anterior (retenção 14 dias). Para código: `git revert` + nova tag.
4. **Teste de restauração:** clonar o repo limpo (`git clone`), rodar `./gradlew testDebugUnitTest connectedDebugAndroidTest bundleRelease` e comparar SHA-256 do AAB com o registrado no log do pipeline. **Pendente:** primeiro Release real (ação de produção — exige confirmação do usuário, §6).

## 4. Backup

- **Código/histórico:** o próprio GitHub (repo remoto) é o backup; tag anotada `v0.1.0` já publicada.
- **Artefatos:** uploads do job `build` (14 dias) + assets do Release (permanentes).
- **Segredos:** somente no cofre do provedor; nada no repo (verificado na Etapa 7: varredura de histórico = 0).

## 5. Monitoramento e alertas

- **Sem telemetria no app** (RNF-07 zero dados pessoais — decisão de produto): não há health check de servidor nem crash reporting embutido.
- Monitoramento ativo = **status do pipeline** (aba Actions) + notificações do GitHub para falhas de workflow (habilitar watch do repo → Actions). Alertas de falha do `publish`/`connected` chegam por e-mail/notification do GitHub.
- HTTPS/abuse: quando o catálogo remoto (F-05) existir, hospedar em CDN com HTTPS por padrão (GitHub Pages/raw já são HTTPS); sem WAF necessário (arquivo estático público, sem mutação).

## 6. Decisões pendentes do usuário (bloqueiam etapas finais)

1. **Canal de distribuição:** (a) GitHub Releases (sideload APK — padrão open source, gratuito); (b) Google Play (AAB obrigatório TV-G1, conta dev US$ 25, faixas de teste interna/fechada antes de produção TV-G2); (c) F-Droid (repo público + build reproduzível). Perfil `android-tv`: AAB só é obrigatório **se** Play.
2. **Repo público agora?** Badge de CI e minutos ilimitados dependem disso; rename (repo/pacote) é decisão futura do usuário.
3. **Segredos de chave:** gerar `release.jks` localmente e popular os 4 secrets (para AAB assinado) ou manter não assinado até a decisão de distribuição.
4. **Catálogo remoto (F-05):** escolher CDN (GitHub Pages exige repo público; release asset; outro) e então ligar o fetch com endurecimento (HTTPS forçado + limite de tamanho — já preparado na Etapa 7).
5. **Verificação em dispositivo físico** (RNF-01 re-medição, trigger de dream pelo sistema, D-pad avançado): roteiro §7, execução no aparelho do usuário.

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