package br.edu.ifsp.pep.protocol;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class ChallengeBankTest {

    private static ByteArrayInputStream utf8(String json) {
        return new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void carregaOs39DesafiosDoJsonComIntegridadeEOrdemExata() {
        List<ChallengeItemData> todos = ChallengeBank.carregarTodos();
        assertEquals(39, todos.size());
        assertEquals(
                IntStream.rangeClosed(1, 39).boxed().toList(),
                todos.stream().map(ChallengeItemData::id).toList()
        );
        // Confere caracteres especiais UTF-8 preservados fielmente (Ca²⁺, H₂O₂, CO₂, acentos)
        assertTrue(ChallengeBank.buscarPorId(7).orElseThrow().explicacao().contains("Ca²⁺"));
        assertTrue(ChallengeBank.buscarPorId(12).orElseThrow().explicacao().contains("H₂O₂"));
        assertTrue(ChallengeBank.buscarPorId(33).orElseThrow().explicacao().contains("CO₂"));
        assertEquals("Hemifusoma", ChallengeBank.buscarPorId(38).orElseThrow().respostaCorreta());
        assertEquals("Autólise", ChallengeBank.buscarPorId(39).orElseThrow().respostaCorreta());
    }

    @Test
    void rejeitaStreamNuloJsonMalformadoEListaVazia() {
        assertThrows(IllegalArgumentException.class, () -> ChallengeBank.carregarDeStream(null));
        assertThrows(IllegalArgumentException.class, () -> ChallengeBank.carregarDeStream(utf8("{malformado")));
        assertThrows(IllegalArgumentException.class, () -> ChallengeBank.carregarDeStream(utf8("[]")));
        assertThrows(IllegalArgumentException.class, () -> ChallengeBank.carregarDeStream(utf8("null")));
        assertThrows(IllegalArgumentException.class, () -> ChallengeBank.carregarDeStream(utf8("[null]")));
    }

    @Test
    void rejeitaPropriedadeDesconhecida() {
        String withExtra = """
                [
                  {
                    "id": 1,
                    "pergunta": "Pergunta?",
                    "opcoes": ["A", "B", "C", "D"],
                    "respostaCorreta": "A",
                    "explicacao": "Exp.",
                    "topico": "Topico",
                    "dificuldade": 1,
                    "campoInesperado": true
                  }
                ]
                """;
        assertThrows(IllegalArgumentException.class, () -> ChallengeBank.carregarDeStream(utf8(withExtra)));
    }

    @Test
    void rejeitaIdDuplicado() {
        String duplicateId = """
                [
                  {
                    "id": 1,
                    "pergunta": "P1?",
                    "opcoes": ["A", "B", "C", "D"],
                    "respostaCorreta": "A",
                    "explicacao": "Exp 1.",
                    "topico": "T1",
                    "dificuldade": 1
                  },
                  {
                    "id": 1,
                    "pergunta": "P2?",
                    "opcoes": ["A", "B", "C", "D"],
                    "respostaCorreta": "B",
                    "explicacao": "Exp 2.",
                    "topico": "T2",
                    "dificuldade": 2
                  }
                ]
                """;
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> ChallengeBank.carregarDeStream(utf8(duplicateId)));
        assertTrue(ex.getMessage().contains("duplicado"));
    }

    @Test
    void rejeitaChallengeItemDataInvalido() {
        // respostaCorreta fora das opcoes
        String wrongAnswer = """
                [
                  {
                    "id": 1,
                    "pergunta": "P?",
                    "opcoes": ["A", "B", "C", "D"],
                    "respostaCorreta": "Z",
                    "explicacao": "Exp.",
                    "topico": "T",
                    "dificuldade": 1
                  }
                ]
                """;
        assertThrows(IllegalArgumentException.class, () -> ChallengeBank.carregarDeStream(utf8(wrongAnswer)));

        // dificuldade fora da faixa 1..3
        String badDiff = """
                [
                  {
                    "id": 1,
                    "pergunta": "P?",
                    "opcoes": ["A", "B", "C", "D"],
                    "respostaCorreta": "A",
                    "explicacao": "Exp.",
                    "topico": "T",
                    "dificuldade": 4
                  }
                ]
                """;
        assertThrows(IllegalArgumentException.class, () -> ChallengeBank.carregarDeStream(utf8(badDiff)));
    }
}
