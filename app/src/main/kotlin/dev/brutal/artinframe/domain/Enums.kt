package dev.brutal.artinframe.domain

/**
 * RF-05: 5 estilos de moldura (docs/02-ux-ui.md §2). Rótulos = nomes do protótipo
 * (decisão do usuário, 2026-12-23): Sem moldura · Preta · Carvalho · Nogueira · Dourada barroca.
 */
enum class FrameStyle {
    SEM_MOLDURA,
    PRETA,
    CARVALHO,
    NOGUEIRA,
    DOURADA_BARROCA,
}

/** RF-08: 4 presets de cor / efeito canvas. */
enum class Preset {
    ORIGINAL,
    TELA_MATTE,
    LUZ_QUENTE,
    ALTO_CONTRASTE,
}

/** RF-07: modos de preenchimento. */
enum class FillMode {
    PREENCHER_TELA_CROP,
    AJUSTAR_COM_PASSEPARTOUT,
}

/** RF-09: modos de resolução. */
enum class ResolutionMode {
    AUTOMATICO,
    P720,
    P1080,
    P2160,
}

/** RF-14 v1.5: seleção única de tipo de obra (taxonomia paralela). */
enum class WorkTypeFilter {
    TODAS_ALEATORIO,
    RENASCIMENTO,
    BARROCO,
    ROMANTISMO,
    MODERNISMO,
}

/** RF-06: largura do passepartout em 3 níveis (decisão H7 da heurística, docs/02-ux-ui.md §7). */
enum class MatteWidthLevel {
    FINA,
    MEDIA,
    GROSSA,
}

/** RF-15: idiomas da interface. */
enum class UiLanguage {
    PT_BR,
    EN,
    ES,
}
