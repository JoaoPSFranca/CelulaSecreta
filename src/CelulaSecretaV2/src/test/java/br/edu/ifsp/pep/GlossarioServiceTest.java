package br.edu.ifsp.pep;

import br.edu.ifsp.pep.model.Carta;
import br.edu.ifsp.pep.model.EstruturaCelular;
import br.edu.ifsp.pep.model.OrganelaInfo;
import br.edu.ifsp.pep.model.OrganelaInfo.CategoriaEstrutura;
import br.edu.ifsp.pep.service.CartaService;
import br.edu.ifsp.pep.service.GlossarioService;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GlossarioServiceTest {

    private final GlossarioService glossarioService = new GlossarioService();
    private final List<Carta> cartas = new CartaService().carregarCartas();

    @Test
    void deveCobrirExatamenteTodasAsEstruturasDoEnumEDasCartas() {
        Set<EstruturaCelular> dasCartas = EnumSet.noneOf(EstruturaCelular.class);
        for (Carta c : cartas) {
            dasCartas.addAll(c.organelas());
        }
        Set<EstruturaCelular> doGlossario = EnumSet.noneOf(EstruturaCelular.class);
        for (OrganelaInfo info : glossarioService.listarTodos()) {
            doGlossario.add(info.estrutura());
        }

        assertEquals(Set.of(EstruturaCelular.values()), doGlossario);
        assertEquals(dasCartas, doGlossario);
        assertEquals(EstruturaCelular.values().length, glossarioService.listarTodos().size());
    }

    @Test
    void buscaEFiltrosPorCategoriaEDaCartaDevemFuncionar() {
        assertTrue(glossarioService.buscar(EstruturaCelular.MITOCONDRIA).isPresent());
        assertTrue(glossarioService.buscar((EstruturaCelular) null).isEmpty());
        assertTrue(glossarioService.buscarPorToken("  MITOCONDRIA ").isPresent());
        assertTrue(glossarioService.buscarPorToken("inexistente").isEmpty());

        List<OrganelaInfo> organelas = glossarioService.listarPorCategoria(CategoriaEstrutura.ORGANELA);
        assertFalse(organelas.isEmpty());
        assertTrue(organelas.stream().allMatch(o -> o.categoria() == CategoriaEstrutura.ORGANELA));
        assertEquals(glossarioService.listarTodos().size(), glossarioService.listarPorCategoria(null).size());

        List<OrganelaInfo> sinonimo = glossarioService.buscar("sinônimo");
        assertEquals(2, sinonimo.size());

        Carta celulaBeta = cartas.stream().filter(c -> c.id() == 3).findFirst().orElseThrow();
        assertEquals(celulaBeta.organelas().size(), glossarioService.listarDaCarta(celulaBeta).size());
        assertTrue(glossarioService.listarDaCarta(null).isEmpty());
    }

    @Test
    void carregarDeStreamDeveRejeitarInvalidoDuplicadoDesconhecidoEIncompleto() {
        assertThrows(IllegalArgumentException.class, () -> GlossarioService.carregarDeStream(null));
        assertThrows(IllegalArgumentException.class, () -> carregarJson("nao-e-json"));
        assertThrows(IllegalArgumentException.class, () -> carregarJson("[]"));
        assertThrows(IllegalArgumentException.class, () -> carregarJson("""
                [{"token":"dna","nome":"DNA","definicao":"D","categoria":"NUCLEO_GENETICA"},
                 {"token":"dna","nome":"DNA","definicao":"D","categoria":"NUCLEO_GENETICA"}]"""));
        assertThrows(IllegalArgumentException.class, () -> carregarJson("""
                [{"token":"inexistente","nome":"X","definicao":"D","categoria":"ORGANELA"}]"""));
        assertThrows(IllegalArgumentException.class, () -> carregarJson("""
                [{"token":"dna","nome":"DNA","definicao":"D","categoria":"NUCLEO_GENETICA"}]"""));
    }

    private static List<OrganelaInfo> carregarJson(String json) {
        return GlossarioService.carregarDeStream(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)));
    }
}
