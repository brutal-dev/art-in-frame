package dev.brutal.artinframe.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Rodada 91 (bug do usuário): o diálogo "Ativar screensaver" não sumia depois
 * de o Art in Frame ser ativado nas opções de proteção de tela quando o
 * usuário chegou às opções por outro caminho que não o botão do diálogo
 * (HOME do controle remoto / hint da home). Regression: o fechamento não pode
 * depender do botão ter sido tocado — basta o usuário ter saído do app e
 * voltado.
 */
class DreamDialogPolicyTest {
    @Test
    fun fecha_ao_retornar_apos_sair_sem_tocar_botao() {
        val policy = DreamDialogPolicy()
        policy.onStopped()
        assertTrue(
            "retorno após sair deve fechar o diálogo independentemente do caminho",
            policy.onResumed(),
        )
    }

    @Test
    fun nao_fecha_no_primeiro_resume_sem_saida() {
        val policy = DreamDialogPolicy()
        assertFalse("primeiro resume (arranque) não fecha o diálogo", policy.onResumed())
    }

    @Test
    fun fecha_um_unico_resume_por_saida() {
        val policy = DreamDialogPolicy()
        policy.onStopped()
        assertTrue(policy.onResumed())
        assertFalse("resume seguinte, sem nova saída, não fecha de novo", policy.onResumed())
    }

    @Test
    fun multiplos_stops_convergemos_em_um_resume() {
        val policy = DreamDialogPolicy()
        policy.onStopped()
        policy.onStopped()
        assertTrue(policy.onResumed())
        assertFalse(policy.onResumed())
    }
}
