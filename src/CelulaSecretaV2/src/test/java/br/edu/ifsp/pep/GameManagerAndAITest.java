package br.edu.ifsp.pep;

import br.edu.ifsp.pep.logic.GameManager;
import br.edu.ifsp.pep.logic.OpponentAI;
import br.edu.ifsp.pep.model.Carta;
import br.edu.ifsp.pep.model.Pergunta;
import br.edu.ifsp.pep.model.Turno;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameManagerAndAITest {

    @Test
    void turnoAtualEIsMyTurnDevemPermanecerSincronizadosEGettersImutaveis() {
        GameManager gm = new GameManager(new OpponentAI());
        assertEquals(gm.getTurnoAtual() == Turno.JOGADOR, gm.isMyTurn());

        gm.setMyTurn(false);
        assertFalse(gm.isMyTurn());
        assertEquals(Turno.OPONENTE, gm.getTurnoAtual());

        gm.setMyTurn(true);
        assertTrue(gm.isMyTurn());
        assertEquals(Turno.JOGADOR, gm.getTurnoAtual());

        assertThrows(UnsupportedOperationException.class, () -> gm.getTodasAsCartas().clear());
        assertThrows(UnsupportedOperationException.class, () -> gm.getBancoDePerguntas().clear());
    }

    @Test
    void verificarPalpiteEIniciarNovoJogoDevemAtualizarEResetarEstado() {
        GameManager gm = new GameManager(new OpponentAI());
        assertFalse(gm.verificarPalpite(null, true));

        gm.alternarModoPalpite();
        assertTrue(gm.isModoPalpite());

        boolean acertou = gm.verificarPalpite(gm.getEquipeOponente().getCartaSecreta(), true);
        assertTrue(acertou);
        assertTrue(gm.isJogoFinalizado());
        assertThrows(IllegalStateException.class,
                () -> gm.processarRespostaDoOponente(gm.getBancoDePerguntas().get(0)));

        gm.iniciarNovoJogo();
        assertFalse(gm.isJogoFinalizado());
        assertFalse(gm.isEsperandoRespostaDoJogador());
        assertFalse(gm.isModoPalpite());
        assertEquals(gm.getTurnoAtual() == Turno.JOGADOR, gm.isMyTurn());
    }

    @Test
    void opponentAIDeveVencerTodasAs20CartasEmAte6Turnos() {
        GameManager gm = new GameManager(new OpponentAI());
        List<Carta> todas = gm.getTodasAsCartas();

        for (Carta alvo : todas) {
            gm.iniciarNovoJogo();
            gm.getSuaEquipe().setCartaSecreta(alvo);

            int turnos = 0;
            boolean venceu = false;
            while (!gm.isJogoFinalizado() && turnos < 10) {
                GameManager.ResultadoTurnoOponente resultado = gm.executarTurnoOponente();
                turnos++;
                if (resultado.pergunta() != null) {
                    assertTrue(gm.isEsperandoRespostaDoJogador());
                    assertTrue(gm.isMyTurn());
                    boolean resposta = resultado.pergunta().testar(alvo);
                    gm.processarRespostaDoJogador(resultado.pergunta(), resposta);
                } else if (resultado.palpite() != null) {
                    venceu = resultado.palpite().acertou();
                } else {
                    throw new AssertionError("IA retornou ação nula para " + alvo.getNome());
                }
            }

            assertTrue(venceu, "IA não acertou a carta " + alvo.getNome());
            assertTrue(turnos <= 6, "IA precisou de " + turnos + " turnos para " + alvo.getNome() + " (máximo esperado: 6).");
        }
    }

    @Test
    void deveLidarComCandidatasVaziasEModoRedeSemOponente() {
        GameManager gmRede = new GameManager(null);
        GameManager.ResultadoTurnoOponente res = gmRede.executarTurnoOponente();
        assertNull(res.pergunta());
        assertNull(res.palpite());

        Pergunta p1 = gmRede.getBancoDePerguntas().get(0);
        gmRede.processarRespostaDoJogador(p1, true);
        assertEquals(Turno.JOGADOR, gmRede.getTurnoAtual());
        assertThrows(IllegalArgumentException.class, () -> gmRede.processarRespostaDoOponente(null));
        assertThrows(IllegalArgumentException.class, () -> gmRede.processarRespostaDoJogador(null, true));

        OpponentAI ai = new OpponentAI();
        assertNull(ai.decidirAcao(gmRede.getBancoDePerguntas(), List.of()));
        ai.iniciarNovaPartida(gmRede.getTodasAsCartas());

        Pergunta p29 = gmRede.getBancoDePerguntas().stream().filter(p -> p.getId() == 29).findFirst().orElseThrow();
        Pergunta p30 = gmRede.getBancoDePerguntas().stream().filter(p -> p.getId() == 30).findFirst().orElseThrow();
        ai.processarRespostaDoJogador(p29, true);
        ai.processarRespostaDoJogador(p30, true);
        assertNull(ai.decidirAcao(gmRede.getBancoDePerguntas(), List.of()));

        ai.iniciarNovaPartida(gmRede.getTodasAsCartas());
        assertNotNull(ai.decidirAcao(gmRede.getBancoDePerguntas(), List.of()));
    }
}
