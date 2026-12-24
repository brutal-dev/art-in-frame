# Contrato de API — Art in Frame

**Versão:** 1.0 · **Data:** 2026-12-22 · **Etapa:** 3 (Arquitetura)

## 1. Escopo do contrato

O app é um **cliente puro** (Android TV): **não expõe API HTTP** → **OpenAPI: n/a** (motivo: não há servidor no produto; não há rotas, autenticação de servidor ou paginação de servidor).

O contrato do produto é composto por:
1. **JSON do catálogo** (seção 2) — documento estático hospedado em CDN (decisão ADR-0002), gerado pelo script de curadoria (`curation/`), consumido pelo app em runtime;
2. **URLs de imagem** por resolução (seção 3);
3. **Adaptadores de fonte da curadoria** (seção 4) — usados apenas offline pelo script de curadoria, nunca pelo app;
4. **Semântica de erro/fallback** (seção 5).

## 2. Schema do catálogo (`catalog.json`)

```json
{
  "schemaVersion": 1,
  "generatedAt": "2026-12-22T00:00:00Z",
  "artworks": [
    {
      "id": "turner-fighting-temeraire-1839",
      "title": "The Fighting Téméraire",
      "artist": "J. M. W. Turner",
      "year": 1839,
      "museum": "National Gallery",
      "period": "ROMANTISMO",
      "license": "PD",
      "attribution": "Domínio público — National Gallery, Londres",
      "aspectRatio": 1.62,
      "source": "wikimedia-commons",
      "images": {
        "720": "https://cdn.example/art/turner-720.webp",
        "1080": "https://cdn.example/art/turner-1080.webp",
        "2160": "https://cdn.example/art/turner-2160.webp"
      }
    }
  ]
}
```

| Campo | Tipo | Regra |
|---|---|---|
| `schemaVersion` | int | Versionamento do schema (seção 6); app rejeita versões futuras com fallback |
| `generatedAt` | string ISO-8601 | Metadado de curadoria |
| `artworks[].id` | string slug | Único; chave de cache |
| `artworks[].title/artist/year/museum` | string/string/int/string | Valores da fonte (RN-05: não localizados) |
| `artworks[].period` | enum | `RENASCIMENTO` \| `BARROCO` \| `ROMANTISMO` \| `MODERNISMO` (RF-14 v1.5) |
| `artworks[].license` | enum | `PD` \| `CC0` (RN-02) |
| `artworks[].attribution` | string | Crédito preservado conforme termos da fonte (RN-02; cartão/legenda) |
| `artworks[].aspectRatio` | float | **Deve** estar em [1.3, 2.1] e largura > altura (RN-04); curadoria valida e app revalida no parse |
| `artworks[].source` | string | Origem declarada (RN-03) |
| `artworks[].images` | object | URLs por resolução (seção 3); podem faltar chaves acima do teto disponível (RF-09) |

**Paginação:** n/a — documento único de tamanho curado limitado (dezenas de obras); sem `page`/`cursor`.

## 3. URLs de imagem

- Uma URL por resolução (`720`/`1080`/`2160`), formato preferido WebP otimizado;
- O app solicita apenas resoluções **≤ teto de exibição** (RF-09: 720/1080/2160 ou nativo da TV com teto 2160p);
- Se a resolução solicitada não existir no acervo, usa a maior disponível abaixo do teto (RF-09) — a curadoria pode omitir chaves;
- HTTPS somente; cache LRU no cliente (RNF-09).

## 4. Adaptadores de fonte (curadoria, offline)

| Fonte | Situação verificada (Etapa 2, rodada 18) | Uso na curadoria |
|---|---|---|
| Rijksmuseum API | Ativa (CC0) | Adapter primário |
| The Met API | **Descontinuada — HTTP 410** | Excluída de runtime; obras PD do Met via arquivos diretos/Commons |
| Art Institute of Chicago API | Vazia na verificação | Curadoria manual de arquivos PD |
| Wikimedia Commons (PD/CC0) | Ativa | Curadoria manual (ex.: Turner, Constable, Memling já usados no protótipo) |

Chaves de API de terceiros: somente no CI de curadoria (RNF-06), nunca commitadas.

## 5. Semântica de erro e fallback

| Falha | Comportamento |
|---|---|
| CDN indisponível / timeout | Cópia embutida do catálogo no APK (RF-10 camada 1) |
| Obra sem imagem baixada | Cache LRU (camada 2) → transição silenciosa para obra local (camada 3) |
| JSON inválido / `schemaVersion` futuro | Ignora catálogo remoto; usa cópia embutida; nenhuma tela de erro (RN-07) |
| Proporção fora de [1.3, 2.1] no parse | Obra excluída do slideshow (RN-04) |

## 6. Versionamento

- `schemaVersion` incremental (1, 2, …); mudanças adicionais = bump menor sem quebra; remoção/renomeação = bump maior;
- App suporta `schemaVersion` ≤ sua versão corrente; futuras → fallback (seção 5);
- O script de curadoria e o app compartilham o schema como fonte única (`curation/schema.json` na Etapa 4).

---

*Contrato da Etapa 3 da esteira SDLC. Sem API HTTP de servidor: OpenAPI n/a por design (cliente puro).*