package dev.brutal.artinframe.domain

/**
 * Rodada 91 (correção de bug): política pura do auto-fecho do diálogo de
 * orientação do screensaver.
 *
 * O fluxo de habilitação acontece fora do app e a API pública do SDK não
 * expõe a leitura do dream selecionado (IDreamManager é system-only), então o
 * sinal best effort de "conclusão do fluxo" é o usuário voltar ao app depois
 * de tê-lo deixado (ON_STOP seguido de ON_RESUME) — independentemente do
 * caminho usado para chegar às opções (botão do diálogo, HOME do controle
 * remoto ou hint da home). O sinal secundário é o início do dream nosso
 * (`ArtDreamService.dreaming`), tratado na UI.
 *
 * Bug corrigido: a implementação anterior só fechava o diálogo quando o botão
 * "Abrir configurações" do diálogo havia sido tocado (flag por botão); pelos
 * demais caminhos o diálogo permanecia aberto depois de o usuário ativar o
 * Art in Frame nas opções de proteção de tela (evidência tvbox:
 * `screensaver_components` selecionado e diálogo ainda visível ao voltar).
 */
class DreamDialogPolicy {
    private var leftApp = false

    /** ON_STOP: o usuário deixou o app (configurações, HOME etc.). */
    fun onStopped() {
        leftApp = true
    }

    /** ON_RESUME: devolve true quando o diálogo deve fechar (houve saída antes). */
    fun onResumed(): Boolean {
        if (!leftApp) return false
        leftApp = false
        return true
    }
}
