package br.edu.ifsp.pep.protocol;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChallengeValidatorTest {

    private final ChallengeValidator validator = new ChallengeValidator();

    @Test
    void challengeBankDeveConterAs39QuestoesValidas() {
        List<ChallengeItemData> todos = ChallengeBank.carregarTodos();
        assertEquals(39, todos.size());
        assertEquals(
                IntStream.rangeClosed(1, 39).boxed().toList(),
                todos.stream().map(ChallengeItemData::id).sorted().toList()
        );
        assertEquals(39, ChallengeBank.obterPorIds(IntStream.rangeClosed(1, 39).boxed().toList()).size());
        assertTrue(ChallengeBank.buscarPorId(3).orElseThrow().respostaCorreta().equals("Complexo de Golgi"));
        assertTrue(ChallengeBank.buscarPorId(999).isEmpty());
    }

    @Test
    void gerarSetupSemVazarGabaritoEComFiltroDeDificuldade() {
        NetPayload.ChallengeSetup setupBasico = validator.gerarSetup(10, 1, false);
        assertEquals(10, setupBasico.questoes().size());
        assertFalse(setupBasico.cronometrado());
        assertTrue(setupBasico.questoes().stream().allMatch(q -> q.dificuldade() == 1));

        assertThrows(IllegalArgumentException.class, () -> validator.gerarSetup(0, null, true));
        assertThrows(IllegalArgumentException.class, () -> validator.gerarSetup(5, 4, true));
    }

    @Test
    void avaliacaoEDesempatePorTempoEModoSemCronometro() {
        NetPayload.ChallengeSetup setupCronometrado = validator.gerarSetup(5, null, true);
        List<Integer> ids = setupCronometrado.questoes().stream().map(ChallengeQuestion::id).toList();
        List<String> gabaritos = ChallengeBank.obterPorIds(ids).stream().map(ChallengeItemData::respostaCorreta).toList();

        // A e B acertam todas (5/5), A é mais rápido (20s vs 35s) -> A vence no tempo
        NetPayload.ChallengeSubmit subA = new NetPayload.ChallengeSubmit(ids, gabaritos, true, 20.0);
        NetPayload.ChallengeSubmit subB = new NetPayload.ChallengeSubmit(ids, gabaritos, true, 35.0);

        var evalA = validator.avaliarSubmissao(setupCronometrado, subA, 20.0);
        var evalB = validator.avaliarSubmissao(setupCronometrado, subB, 35.0);
        var outcome = validator.compararEConstruirResultadoFinal("HOST", evalA, "GUEST", evalB);
        assertEquals("HOST", outcome.vencedorRole());
        assertEquals(5, outcome.resultForA().meuAcertos());
        assertEquals(5, outcome.resultForB().oponenteAcertos());
        assertEquals(5, outcome.resultForA().revisao().size());
        assertTrue(outcome.resultForA().revisao().stream().allMatch(r -> r.acertou() && !r.explicacao().isBlank()));

        // Empate exato de acertos e tempo -> EMPATE
        var outcomeEmpate = validator.compararEConstruirResultadoFinal("HOST", evalA, "GUEST",
                validator.avaliarSubmissao(setupCronometrado, subB, 20.0));
        assertEquals(ChallengeValidator.EMPATE, outcomeEmpate.vencedorRole());

        // Modo sem cronômetro: mesmo com tempo nulo/diferente, empate em acertos -> EMPATE
        NetPayload.ChallengeSetup setupEstudo = new NetPayload.ChallengeSetup(setupCronometrado.questoes(), false);
        var respostasComNulo = new ArrayList<>(gabaritos);
        respostasComNulo.set(0, null);
        var subEstudoA = new NetPayload.ChallengeSubmit(ids, respostasComNulo, false, null);
        var subEstudoB = new NetPayload.ChallengeSubmit(ids, respostasComNulo, false, 99.0);
        var evalEA = validator.avaliarSubmissao(setupEstudo, subEstudoA);
        var evalEB = validator.avaliarSubmissao(setupEstudo, subEstudoB);
        var outEstudo = validator.compararEConstruirResultadoFinal("HOST", evalEA, "GUEST", evalEB);
        assertEquals(ChallengeValidator.EMPATE, outEstudo.vencedorRole());
        assertNull(outEstudo.resultForA().meuTempoSegundos());
        assertNull(outEstudo.resultForA().revisao().get(0).alternativaMarcada());
        assertFalse(outEstudo.resultForA().revisao().get(0).acertou());
    }

    @Test
    void deveRejeitarSubmissaoForjadaOuInconsistente() {
        NetPayload.ChallengeSetup setup = validator.gerarSetup(3, null, true);
        List<Integer> ids = setup.questoes().stream().map(ChallengeQuestion::id).toList();
        List<String> validas = setup.questoes().stream().map(q -> q.opcoes().get(0)).toList();

        // Ordem trocada / ID forjado
        List<Integer> idsTrocados = List.of(ids.get(1), ids.get(0), ids.get(2));
        ProtocolException ex1 = assertThrows(ProtocolException.class, () ->
                validator.avaliarSubmissao(setup, new NetPayload.ChallengeSubmit(idsTrocados, validas, true, 10.0)));
        assertEquals(ErrorCode.INVALID_PAYLOAD, ex1.getCode());

        // Alternativa não pertencente à questão
        List<String> forgedAns = new ArrayList<>(validas);
        forgedAns.set(0, "RESPOSTA_FORJADA");
        ProtocolException ex2 = assertThrows(ProtocolException.class, () ->
                validator.avaliarSubmissao(setup, new NetPayload.ChallengeSubmit(ids, forgedAns, true, 10.0)));
        assertEquals(ErrorCode.INVALID_PAYLOAD, ex2.getCode());

        // Modo de cronômetro divergente
        ProtocolException ex3 = assertThrows(ProtocolException.class, () ->
                validator.avaliarSubmissao(setup, new NetPayload.ChallengeSubmit(ids, validas, false, null)));
        assertEquals(ErrorCode.INVALID_PAYLOAD, ex3.getCode());

        // Tempo validado pelo servidor sobrescreve tempo enviado pelo cliente (anti-cheat)
        var eval = validator.avaliarSubmissao(setup, new NetPayload.ChallengeSubmit(ids, validas, true, 0.01), 42.7);
        assertEquals(42.7, eval.tempoSegundos());
    }

    @Test
    void constantesValidacaoCompartilhadaEConversaoFromItem() {
        assertEquals("4.2.0", ProtocolConstants.CONTENT_VERSION);
        assertEquals(128, ProtocolConstants.DEFAULT_RING_BUFFER_SIZE);

        ChallengeItemData item = ChallengeBank.buscarPorId(1).orElseThrow();
        ChallengeQuestion question = ChallengeQuestion.fromItem(item);
        assertEquals(item.id(), question.id());
        assertEquals(item.pergunta(), question.pergunta());
        assertEquals(item.opcoes(), question.opcoes());
        assertEquals(item.topico(), question.topico());
        assertEquals(item.dificuldade(), question.dificuldade());

        assertThrows(IllegalArgumentException.class, () -> ProtocolValidation.requireNonBlank("  ", "campo"));
        assertThrows(IllegalArgumentException.class, () -> ProtocolValidation.validateTempo(true, null, "tempo"));
        assertThrows(IllegalArgumentException.class, () -> ProtocolValidation.validateTempo(true, -1.0, "tempo"));
        assertThrows(IllegalArgumentException.class, () -> ProtocolValidation.validateTempo(false, Double.POSITIVE_INFINITY, "tempo"));
    }
}
