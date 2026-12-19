package br.edu.ifsp.pep;

import br.edu.ifsp.pep.model.ChallengeItem;
import br.edu.ifsp.pep.service.ChallengeService;
import br.edu.ifsp.pep.utills.ChallengeAnswerSubmission;
import br.edu.ifsp.pep.utills.ChallengeCancel;
import br.edu.ifsp.pep.utills.ChallengeQuestion;
import br.edu.ifsp.pep.utills.ChallengeResult;
import br.edu.ifsp.pep.utills.ChallengeReviewItem;
import br.edu.ifsp.pep.utills.ChallengeSetup;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChallengeServiceTest {

    private final ChallengeService service = new ChallengeService();

    @Test
    void bancoDeDesafiosDeveEstarCompletoEValido() {
        List<ChallengeItem> desafios = service.carregarDesafios();
        assertEquals(39, desafios.size());
        assertEquals(
                IntStream.rangeClosed(1, 39).boxed().toList(),
                desafios.stream().map(ChallengeItem::id).sorted().toList()
        );
        for (ChallengeItem item : desafios) {
            assertEquals(4, item.opcoes().size());
            assertEquals(4, new HashSet<>(item.opcoes()).size());
            assertTrue(item.opcoes().contains(item.respostaCorreta()));
            assertFalse(item.explicacao().isBlank());
            assertFalse(item.topico().isBlank());
            assertTrue(item.dificuldade() >= 1 && item.dificuldade() <= 3);
        }
    }

    @Test
    void embaralhamentoDeOpcoesDeveSerEstatisticamenteBalanceado() {
        int[] contagemPorPosicao = new int[4];
        int rodadas = 400;
        int total = rodadas * 39;

        for (int r = 0; r < rodadas; r++) {
            for (ChallengeItem item : service.obterDesafiosAleatorios(39)) {
                int idx = item.opcoes().indexOf(item.respostaCorreta());
                assertTrue(idx >= 0 && idx < 4);
                contagemPorPosicao[idx]++;
            }
        }

        for (int i = 0; i < 4; i++) {
            double proporcao = contagemPorPosicao[i] / (double) total;
            assertTrue(proporcao >= 0.15 && proporcao <= 0.35,
                    "Posição " + i + " fora da faixa balanceada: " + proporcao);
        }
    }

    @Test
    void sorteioEBuscaPorIdECorrecaoDevemFuncionar() {
        assertThrows(IllegalArgumentException.class, () -> service.obterDesafiosAleatorios(0));
        assertThrows(IllegalArgumentException.class, () -> service.obterDesafiosAleatorios(-1));
        assertThrows(IllegalArgumentException.class, () -> service.obterDesafiosAleatorios(5, 0));
        assertThrows(IllegalArgumentException.class, () -> service.obterDesafiosAleatorios(5, 4));

        List<ChallengeItem> basicos = service.obterDesafiosAleatorios(10, 1);
        assertEquals(10, basicos.size());
        assertTrue(basicos.stream().allMatch(i -> i.dificuldade() == 1));
        assertEquals(39, service.obterDesafiosAleatorios(100).size());

        List<Integer> ids = basicos.stream().map(ChallengeItem::id).toList();
        List<ChallengeItem> resolvidos = service.obterItensPorIds(ids);
        assertEquals(ids, resolvidos.stream().map(ChallengeItem::id).toList());
        assertTrue(service.buscarPorId(1).isPresent());
        assertTrue(service.buscarPorId(999).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> service.obterItensPorIds(List.of(999)));

        List<String> respostas = new ArrayList<>();
        respostas.add(basicos.get(0).respostaCorreta());
        respostas.add(null);
        for (int i = 2; i < basicos.size(); i++) {
            respostas.add("Alternativa incorreta");
        }
        List<ChallengeReviewItem> revisao = service.corrigirDesafios(basicos, respostas);
        assertEquals(basicos.size(), revisao.size());
        assertTrue(revisao.get(0).acertou());
        assertNull(revisao.get(1).alternativaMarcada());
        assertFalse(revisao.get(1).acertou());
        assertFalse(revisao.get(2).acertou());
    }

    @Test
    void invariantesDosDtosDevemSerValidadas() {
        ChallengeItem item = service.buscarPorId(3).orElseThrow();
        ChallengeQuestion question = ChallengeQuestion.from(item);
        assertEquals(item.id(), question.id());
        assertEquals(item.opcoes(), question.opcoes());

        ChallengeSetup setup = new ChallengeSetup(List.of(question), false);
        assertFalse(setup.cronometrado());
        assertEquals(1, setup.perguntas().size());

        ChallengeAnswerSubmission sub = new ChallengeAnswerSubmission(
                List.of(item.id()), List.of(item.respostaCorreta()), false, null);
        assertEquals(1, sub.questionIds().size());

        ChallengeResult resEstudo = new ChallengeResult(
                1, null, false, List.of(item.id()), List.of(item.respostaCorreta()), List.of(true));
        assertEquals(1, resEstudo.acertos());

        assertEquals("", new ChallengeCancel(null).motivo());
        assertEquals("cancelado", new ChallengeCancel("cancelado").motivo());

        assertThrows(IllegalArgumentException.class, () -> new ChallengeItem(
                1, "P", List.of("A", "A", "C", "D"), "A", "Exp", "Top", 1));
        assertThrows(IllegalArgumentException.class, () -> new ChallengeItem(
                1, "P", List.of("A", "B", "C", "D"), "Z", "Exp", "Top", 1));
        assertThrows(IllegalArgumentException.class, () -> new ChallengeItem(
                1, "P", List.of("A", "B", "C", "D"), "A", " ", "Top", 1));
        assertThrows(IllegalArgumentException.class, () -> new ChallengeItem(
                1, "P", List.of("A", "B", "C", "D"), "A", "Exp", "Top", 4));
        assertThrows(IllegalArgumentException.class, () -> new ChallengeQuestion(
                0, "P", List.of("A", "B", "C", "D"), "Top", 1));
        assertThrows(IllegalArgumentException.class, () -> new ChallengeAnswerSubmission(
                List.of(1), List.of("A"), true, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> new ChallengeAnswerSubmission(
                List.of(1, 2), List.of("A"), false, null));
        assertThrows(IllegalArgumentException.class, () -> new ChallengeResult(
                0, 1.0, true, List.of(1), List.of("A"), List.of(true)));
        assertThrows(IllegalArgumentException.class, () -> new ChallengeResult(
                1, -0.5, true, List.of(1), List.of("A"), List.of(true)));
        assertThrows(IllegalArgumentException.class, () -> new ChallengeResult(
                1, null, true, List.of(1), List.of("A"), List.of(true)));
        assertThrows(IllegalArgumentException.class, () -> new ChallengeReviewItem(
                1, "P", "A", "B", false, ""));
    }
}
