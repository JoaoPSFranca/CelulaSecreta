package br.edu.ifsp.pep;

import br.edu.ifsp.pep.model.Carta;
import br.edu.ifsp.pep.model.Pergunta;
import br.edu.ifsp.pep.service.CartaService;
import br.edu.ifsp.pep.service.PerguntaService;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CartaPerguntaServiceTest {

    private final List<Carta> cartas = new CartaService().carregarCartas();
    private final List<Pergunta> perguntas = new PerguntaService().carregarPerguntas();

    @Test
    void cartasDevemTerIdsUnicos1A20EFlagCelulaTrue() {
        assertEquals(20, cartas.size());
        List<Integer> idsOrdenados = cartas.stream().map(Carta::getId).sorted().toList();
        assertEquals(IntStream.rangeClosed(1, 20).boxed().toList(), idsOrdenados);
        assertTrue(cartas.stream().allMatch(Carta::isCelula), "Todas as 20 cartas são células/organismos (celula=true).");
    }

    @Test
    void perguntasDevemTerIdsUnicos1A39ECategoriaNaoNula() {
        assertEquals(39, perguntas.size());
        List<Integer> idsOrdenados = perguntas.stream().map(Pergunta::getId).sorted().toList();
        assertEquals(IntStream.rangeClosed(1, 39).boxed().toList(), idsOrdenados);
        for (Pergunta p : perguntas) {
            assertNotNull(p.getCategoria(), "Categoria nula na pergunta " + p.getId());
            assertNotNull(p.getTexto());
            assertTrue(!p.getTexto().isBlank(), "Texto vazio na pergunta " + p.getId());
        }
    }

    @Test
    void nenhumaPerguntaDeveCasarComZeroOuTodasAsCartas() {
        for (Pergunta p : perguntas) {
            long matches = cartas.stream().filter(p::testar).count();
            assertTrue(matches > 0 && matches < cartas.size(),
                    "Pergunta P" + p.getId() + " (" + p.getTexto() + ") casou com " + matches + "/" + cartas.size() + " cartas.");
        }
    }

    @Test
    void assinaturasBooleanasDas20CartasDevemSerUnicas() {
        Map<String, String> assinaturaParaCarta = new HashMap<>();
        for (Carta c : cartas) {
            String assinatura = perguntas.stream()
                    .map(p -> p.testar(c) ? "1" : "0")
                    .collect(Collectors.joining());
            String existente = assinaturaParaCarta.put(assinatura, c.getNome());
            assertEquals(null, existente,
                    "Colisão de assinatura booleana entre " + existente + " e " + c.getNome());
        }
        assertEquals(cartas.size(), assinaturaParaCarta.size());
    }

    @Test
    void contagensEsperadasDePerguntasCorrigidasEReincluidas() {
        Map<Integer, Long> esperados = Map.of(
                6, 15L,
                11, 5L,
                13, 8L,
                16, 3L,
                26, 1L,
                29, 1L,
                30, 1L,
                37, 9L,
                38, 9L,
                39, 8L
        );
        for (Map.Entry<Integer, Long> e : esperados.entrySet()) {
            Pergunta p = perguntas.stream()
                    .filter(item -> item.getId() == e.getKey())
                    .findFirst()
                    .orElseThrow();
            long count = cartas.stream().filter(p::testar).count();
            assertEquals(e.getValue(), count, "Contagem inesperada para P" + e.getKey() + ": " + p.getTexto());
        }
    }

    @Test
    void equalsEHashCodeDevemBasearSeNoId() {
        Carta c1 = cartas.get(0);
        Carta c1Clone = new Carta(c1.getId(), "Outro Nome", "OutraImg", "Outra desc",
                true, 2, c1.getReino(), List.of(), List.of(), List.of());
        Carta c2 = cartas.get(1);

        assertEquals(c1, c1Clone);
        assertEquals(c1.hashCode(), c1Clone.hashCode());
        assertNotEquals(c1, c2);
        assertNotEquals(c1, null);

        Pergunta p1 = perguntas.get(0);
        Pergunta p1Clone = new Pergunta(p1.getId(), "Outro texto", c -> false);
        Pergunta p2 = perguntas.get(1);

        assertEquals(p1, p1Clone);
        assertEquals(p1.hashCode(), p1Clone.hashCode());
        assertEquals(Pergunta.CategoriaPergunta.ESTRUTURAS_GERAIS, p1Clone.getCategoria());
        assertNotEquals(p1, p2);
        assertNotEquals(p1, null);
        assertEquals(1, new HashSet<>(List.of(p1, p1Clone)).size());
    }

    @Test
    void matchingDeTokensDeveSerExatoENormalizadoSemSubstringAmbigua() {
        var reino = cartas.get(0).getReino();
        Carta soNucleolo = new Carta(901, "Ficticia1", "Img", "Desc", true, 1, reino,
                List.of(), List.of(), List.of("nucleolo"));
        Carta tokenFalso = new Carta(902, "Ficticia2", "Img", "Desc", true, 1, reino,
                List.of(), List.of(), List.of("nucleo_falso", "reticulo_falso", "vacuolo_estranho"));
        Carta normalizada = new Carta(903, "Ficticia3", "Img", "Desc", true, 1, reino,
                List.of(" eucarionte "), List.of(), List.of("  MITOCONDRIA "));

        Pergunta p1 = perguntas.stream().filter(p -> p.getId() == 1).findFirst().orElseThrow();
        Pergunta p6 = perguntas.stream().filter(p -> p.getId() == 6).findFirst().orElseThrow();
        Pergunta p7 = perguntas.stream().filter(p -> p.getId() == 7).findFirst().orElseThrow();
        Pergunta p12 = perguntas.stream().filter(p -> p.getId() == 12).findFirst().orElseThrow();
        Pergunta p13 = perguntas.stream().filter(p -> p.getId() == 13).findFirst().orElseThrow();
        Pergunta p16 = perguntas.stream().filter(p -> p.getId() == 16).findFirst().orElseThrow();
        Pergunta p30 = perguntas.stream().filter(p -> p.getId() == 30).findFirst().orElseThrow();

        assertTrue(p16.testar(soNucleolo));
        assertTrue(!p6.testar(soNucleolo), "nucleolo não deve casar por substring com a pergunta de núcleo (P6).");

        assertTrue(!p6.testar(tokenFalso), "nucleo_falso não deve casar por substring com P6.");
        assertTrue(!p30.testar(tokenFalso), "nucleo_falso não deve casar por substring com P30.");
        assertTrue(!p12.testar(tokenFalso), "reticulo_falso não deve casar por substring com P12.");
        assertTrue(!p13.testar(tokenFalso), "vacuolo_estranho não deve casar por substring com P13.");

        assertTrue(p1.testar(normalizada), "Propriedade deve ignorar espaços e maiúsculas.");
        assertTrue(p7.testar(normalizada), "Token de organela deve ignorar espaços e maiúsculas.");
    }
}
