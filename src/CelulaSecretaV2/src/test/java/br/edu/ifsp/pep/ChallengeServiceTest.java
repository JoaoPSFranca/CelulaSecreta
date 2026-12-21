package br.edu.ifsp.pep;

import br.edu.ifsp.pep.protocol.ChallengeItemData;
import br.edu.ifsp.pep.protocol.ChallengeQuestion;
import br.edu.ifsp.pep.protocol.ChallengeReviewItem;
import br.edu.ifsp.pep.service.ChallengeService;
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
        List<ChallengeItemData> desafios = service.carregarDesafios();
        assertEquals(39, desafios.size());
        assertEquals(
                IntStream.rangeClosed(1, 39).boxed().toList(),
                desafios.stream().map(ChallengeItemData::id).sorted().toList()
        );
        for (ChallengeItemData item : desafios) {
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
            for (ChallengeItemData item : service.obterDesafiosAleatorios(39)) {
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
    void sorteioBuscaPorIdECorrecaoViaProtocoloDevemFuncionar() {
        assertThrows(IllegalArgumentException.class, () -> service.obterDesafiosAleatorios(0));
        assertThrows(IllegalArgumentException.class, () -> service.obterDesafiosAleatorios(-1));
        assertThrows(IllegalArgumentException.class, () -> service.obterDesafiosAleatorios(5, 0));
        assertThrows(IllegalArgumentException.class, () -> service.obterDesafiosAleatorios(5, 4));

        List<ChallengeItemData> basicos = service.obterDesafiosAleatorios(10, 1);
        assertEquals(10, basicos.size());
        assertTrue(basicos.stream().allMatch(i -> i.dificuldade() == 1));
        assertEquals(39, service.obterDesafiosAleatorios(100).size());

        List<Integer> ids = basicos.stream().map(ChallengeItemData::id).toList();
        List<ChallengeItemData> resolvidos = service.obterItensPorIds(ids);
        assertEquals(ids, resolvidos.stream().map(ChallengeItemData::id).toList());
        assertTrue(service.buscarPorId(1).isPresent());
        assertTrue(service.buscarPorId(999).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> service.obterItensPorIds(List.of(999)));

        ChallengeQuestion q = ChallengeQuestion.fromItem(basicos.get(0));
        assertEquals(basicos.get(0).id(), q.id());
        assertEquals(basicos.get(0).opcoes(), q.opcoes());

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
}
