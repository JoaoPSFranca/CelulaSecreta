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
        assertThrows(UnsupportedOperationException.class, () -> gm.getPerguntasJaFeitas().clear());
    }

    @Test
    void verificarPalpiteEIniciarNovoJogoDevemAtualizarEResetarEstado() {
        GameManager gm = new GameManager(new OpponentAI());
        assertFalse(gm.verificarPalpite(null, true));

        gm.alternarModoPalpite();
        assertTrue(gm.isModoPalpite());

        boolean acertou = gm.verificarPalpite(gm.getEquipeOponente().cartaSecreta(), true);
        assertTrue(acertou);
        assertTrue(gm.isJogoFinalizado());
        assertThrows(IllegalStateException.class,
                () -> gm.processarRespostaDoOponente(gm.getBancoDePerguntas().get(0)));

        gm.iniciarNovoJogo();
        assertFalse(gm.isJogoFinalizado());
        assertFalse(gm.isEsperandoRespostaDoJogador());
        assertFalse(gm.isModoPalpite());
        assertTrue(gm.getPerguntasJaFeitas().isEmpty());
        assertEquals(gm.getTurnoAtual() == Turno.JOGADOR, gm.isMyTurn());
    }

    @Test
    void opponentAIDeveVencerTodasAsCartasNoLimiteLogaritmico() {
        GameManager gm = new GameManager(new OpponentAI());
        List<Carta> todas = gm.getTodasAsCartas();
        int maxEsperado = (int) Math.ceil(Math.log(todas.size()) / Math.log(2.0)) + 1;

        for (Carta alvo : todas) {
            gm.iniciarNovoJogo();
            gm.definirCartaSecretaJogador(alvo);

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
                    throw new AssertionError("IA retornou ação nula para " + alvo.nome());
                }
            }

            assertTrue(venceu, "IA não acertou a carta " + alvo.nome());
            assertTrue(turnos <= maxEsperado,
                    "IA precisou de " + turnos + " turnos para " + alvo.nome() + " (máximo esperado: " + maxEsperado + ").");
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
        assertNull(ai.escolherProximaAcao(gmRede.getBancoDePerguntas()));
        ai.iniciarNovaPartida(gmRede.getTodasAsCartas());

        Pergunta p29 = gmRede.getBancoDePerguntas().stream().filter(p -> p.id() == 29).findFirst().orElseThrow();
        Pergunta p30 = gmRede.getBancoDePerguntas().stream().filter(p -> p.id() == 30).findFirst().orElseThrow();
        ai.processarRespostaDoJogador(p29, true);
        ai.processarRespostaDoJogador(p30, true);
        assertNull(ai.escolherProximaAcao(gmRede.getBancoDePerguntas()));

        ai.iniciarNovaPartida(gmRede.getTodasAsCartas());
        assertNotNull(ai.escolherProximaAcao(gmRede.getBancoDePerguntas()));
    }
}
