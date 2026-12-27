package dev.brutal.artinframe.domain

/**
 * Preferências persistidas (RF-14). Regra RF-14 v1.5: com [fillMode] = [FillMode.PREENCHER_TELA_CROP],
 * [matteEnabled]/[matteWidth] são ignorados na renderização (row desabilitada na UI — Etapa 5).
 */
data class AppSettings(
    val frameStyle: FrameStyle = FrameStyle.NOGUEIRA,
    val preset: Preset = Preset.ORIGINAL,
    val fillMode: FillMode = FillMode.AJUSTAR_COM_PASSEPARTOUT,
    val matteEnabled: Boolean = true,
    val matteWidth: MatteWidthLevel = MatteWidthLevel.MEDIA,
    val resolutionMode: ResolutionMode = ResolutionMode.AUTOMATICO,
    val captionVisible: Boolean = true,
    // Rodada 60 (R60-12): 10 → 20 s (feedback: legenda precisa de mais tempo). Constante de
    // domínio — sem controle na UI, não persistida (SettingsRepository usa este default).
    val captionTimerSeconds: Int = 20,
    val dimEnabled: Boolean = true, // RF-13 ligado por padrão
    val workType: WorkTypeFilter = WorkTypeFilter.TODAS_ALEATORIO,
    val language: UiLanguage = UiLanguage.PT_BR,
) {
    /** RF-14 v1.5: passepartout só se aplica fora do modo crop. */
    val matteActive: Boolean get() = matteEnabled && fillMode == FillMode.AJUSTAR_COM_PASSEPARTOUT
}
