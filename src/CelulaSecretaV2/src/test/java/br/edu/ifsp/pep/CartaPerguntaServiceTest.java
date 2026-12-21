package br.edu.ifsp.pep;

import br.edu.ifsp.pep.model.Carta;
import br.edu.ifsp.pep.model.EstruturaCelular;
import br.edu.ifsp.pep.model.Pergunta;
import br.edu.ifsp.pep.service.CartaService;
import br.edu.ifsp.pep.service.PerguntaService;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CartaPerguntaServiceTest {

    private final List<Carta> cartas = new CartaService().carregarCartas();
    private final List<Pergunta> perguntas = new PerguntaService().carregarPerguntas();

    @Test
    void invariantesGenericasDeCartasEPerguntas() {
        assertFalse(cartas.isEmpty());
        assertFalse(perguntas.isEmpty());
        List<Integer> idsCartas = cartas.stream().map(Carta::id).sorted().toList();
        assertEquals(IntStream.rangeClosed(1, cartas.size()).boxed().toList(), idsCartas);
        assertTrue(cartas.stream().allMatch(Carta::celula));

        List<Integer> idsPerguntas = perguntas.stream().map(Pergunta::id).sorted().toList();
        assertEquals(IntStream.rangeClosed(1, perguntas.size()).boxed().toList(), idsPerguntas);
        for (Pergunta p : perguntas) {
            assertNotNull(p.categoria(), "Categoria nula na pergunta " + p.id());
            assertNotNull(p.texto());
            assertFalse(p.texto().isBlank(), "Texto vazio na pergunta " + p.id());
        }
    }

    @Test
    void nenhumaPerguntaDeveCasarComZeroOuTodasAsCartas() {
        for (Pergunta p : perguntas) {
            long matches = cartas.stream().filter(p::testar).count();
            assertTrue(matches > 0 && matches < cartas.size(),
                    "Pergunta P" + p.id() + " (" + p.texto() + ") casou com " + matches + "/" + cartas.size() + " cartas.");
        }
    }

    @Test
    void assinaturasBooleanasDasCartasDevemSerUnicas() {
        Map<String, String> assinaturaParaCarta = new HashMap<>();
        for (Carta c : cartas) {
            String assinatura = perguntas.stream()
                    .map(p -> p.testar(c) ? "1" : "0")
                    .collect(Collectors.joining());
            String existente = assinaturaParaCarta.put(assinatura, c.nome());
            assertNull(existente, "Colisão de assinatura booleana entre " + existente + " e " + c.nome());
        }
        assertEquals(cartas.size(), assinaturaParaCarta.size());
    }

    @Test
    void snapshotCatalogoAtual20Cartas40PerguntasEContagens() {
        assertEquals(20, cartas.size());
        assertEquals(40, perguntas.size());
        Map<Integer, Long> esperados = Map.ofEntries(
                Map.entry(6, 10L),
                Map.entry(11, 5L),
                Map.entry(13, 8L),
                Map.entry(16, 3L),
                Map.entry(26, 1L),
                Map.entry(29, 1L),
                Map.entry(30, 1L),
                Map.entry(37, 9L),
                Map.entry(38, 9L),
                Map.entry(39, 8L),
                Map.entry(40, 6L)
        );
        for (Map.Entry<Integer, Long> e : esperados.entrySet()) {
            Pergunta p = perguntas.stream()
                    .filter(item -> item.id() == e.getKey())
                    .findFirst()
                    .orElseThrow();
            assertEquals(e.getValue(), cartas.stream().filter(p::testar).count(),
                    "Contagem inesperada para P" + e.getKey() + ": " + p.texto());
        }
    }

    @Test
    void equalsEHashCodeDevemBasearSeNoId() {
        Carta c1 = cartas.get(0);
        Carta c1Clone = new Carta(c1.id(), "Outro Nome", "OutraImg", "Outra desc",
                true, 2, c1.reino(), List.of(), List.of(), List.of());
        Carta c2 = cartas.get(1);

        assertEquals(c1, c1Clone);
        assertEquals(c1.hashCode(), c1Clone.hashCode());
        assertNotEquals(c1, c2);
        assertNotEquals(c1, null);

        Pergunta p1 = perguntas.get(0);
        Pergunta p1Clone = new Pergunta(p1.id(), "Outro texto", c -> false);
        Pergunta p2 = perguntas.get(1);

        assertEquals(p1, p1Clone);
        assertEquals(p1.hashCode(), p1Clone.hashCode());
        assertEquals(Pergunta.CategoriaPergunta.ESTRUTURAS_GERAIS, p1Clone.categoria());
        assertNotEquals(p1, p2);
        assertNotEquals(p1, null);
        assertEquals(1, new HashSet<>(List.of(p1, p1Clone)).size());
    }

    @Test
    void predicatesTipadosPorEstruturaDevemSerExatos() {
        var reino = cartas.get(0).reino();
        Carta soNucleolo = new Carta(901, "Ficticia1", "Img", "Desc", true, 1, reino,
                List.of(), List.of(), List.of(EstruturaCelular.NUCLEOLO));
        Carta normalizada = new Carta(902, "Ficticia2", "Img", "Desc", true, 1, reino,
                List.of(" eucarionte "), List.of(), List.of(EstruturaCelular.MITOCONDRIA));

        Pergunta p1 = perguntas.stream().filter(p -> p.id() == 1).findFirst().orElseThrow();
        Pergunta p6 = perguntas.stream().filter(p -> p.id() == 6).findFirst().orElseThrow();
        Pergunta p7 = perguntas.stream().filter(p -> p.id() == 7).findFirst().orElseThrow();
        Pergunta p16 = perguntas.stream().filter(p -> p.id() == 16).findFirst().orElseThrow();

        assertTrue(p16.testar(soNucleolo));
        assertFalse(p6.testar(soNucleolo), "NUCLEOLO não deve casar com a pergunta de núcleo (P6).");
        assertTrue(p1.testar(normalizada), "Propriedade deve ignorar espaços e maiúsculas.");
        assertTrue(p7.testar(normalizada));
    }

    @Test
    void carregarDeStreamDeveRejeitarEntradasInvalidas() {
        assertThrows(IllegalArgumentException.class, () -> CartaService.carregarDeStream(null));
        assertThrows(IllegalArgumentException.class, () -> carregarJson("{json invalido"));
        assertThrows(IllegalArgumentException.class, () -> carregarJson("""
                {"reinos":[{"id":1,"nome":"A","descricao":"D"}],"cartas":[],"extra":1}"""));
        assertThrows(IllegalArgumentException.class, () -> carregarJson("""
                {"reinos":[{"id":1,"nome":"A","descricao":"D"}],"cartas":[
                  {"id":1,"nome":"C","nomeImagem":"I","descricao":"D","celula":true,"nivelDificuldade":1,"reinoId":99,"propriedades":[],"funcoes":[],"organelas":["dna"]}
                ]}"""));
        assertThrows(IllegalArgumentException.class, () -> carregarJson("""
                {"reinos":[{"id":1,"nome":"A","descricao":"D"}],"cartas":[
                  {"id":1,"nome":"C1","nomeImagem":"I1","descricao":"D","celula":true,"nivelDificuldade":1,"reinoId":1,"propriedades":[],"funcoes":[],"organelas":["dna"]},
                  {"id":1,"nome":"C2","nomeImagem":"I2","descricao":"D","celula":true,"nivelDificuldade":1,"reinoId":1,"propriedades":[],"funcoes":[],"organelas":["dna"]}
                ]}"""));
        assertThrows(IllegalArgumentException.class, () -> carregarJson("""
                {"reinos":[{"id":1,"nome":"A","descricao":"D"}],"cartas":[
                  {"id":1,"nome":"C","nomeImagem":"I","descricao":"D","celula":true,"nivelDificuldade":1,"reinoId":1,"propriedades":[],"funcoes":[],"organelas":["token_inexistente"]}
                ]}"""));
    }

    private static List<Carta> carregarJson(String json) {
        return CartaService.carregarDeStream(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)));
    }
}
