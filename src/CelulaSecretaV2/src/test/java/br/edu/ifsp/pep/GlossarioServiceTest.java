package br.edu.ifsp.pep;

import br.edu.ifsp.pep.model.Carta;
import br.edu.ifsp.pep.model.OrganelaInfo;
import br.edu.ifsp.pep.model.OrganelaInfo.CategoriaEstrutura;
import br.edu.ifsp.pep.service.CartaService;
import br.edu.ifsp.pep.service.GlossarioService;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GlossarioServiceTest {

    private final GlossarioService glossarioService = new GlossarioService();
    private final List<Carta> cartas = new CartaService().carregarCartas();

    @Test
    void deveCobrirExatamenteTodosOsTokensDeCartaService() {
        Set<String> tokensCartas = new TreeSet<>();
        for (Carta c : cartas) {
            tokensCartas.addAll(c.getOrganelas());
        }
        Set<String> tokensGlossario = new TreeSet<>();
        for (OrganelaInfo info : glossarioService.listarTodos()) {
            tokensGlossario.add(info.token());
        }

        Set<String> faltantes = new TreeSet<>(tokensCartas);
        faltantes.removeAll(tokensGlossario);
        Set<String> extras = new TreeSet<>(tokensGlossario);
        extras.removeAll(tokensCartas);

        assertTrue(faltantes.isEmpty(), "Tokens sem entrada no glossário: " + faltantes);
        assertTrue(extras.isEmpty(), "Tokens extras no glossário: " + extras);
        assertEquals(58, tokensGlossario.size());
    }

    @Test
    void buscaEFiltrosPorCategoriaEDaCartaDevemFuncionar() {
        assertTrue(glossarioService.buscarPorToken("  MITOCONDRIA ").isPresent());
        assertTrue(glossarioService.buscarPorToken("inexistente").isEmpty());

        List<OrganelaInfo> organelas = glossarioService.listarPorCategoria(CategoriaEstrutura.ORGANELA);
        assertFalse(organelas.isEmpty());
        assertTrue(organelas.stream().allMatch(o -> o.categoria() == CategoriaEstrutura.ORGANELA));
        assertEquals(glossarioService.listarTodos().size(), glossarioService.listarPorCategoria(null).size());

        List<OrganelaInfo> sinonimo = glossarioService.buscar("sinônimo");
        assertEquals(2, sinonimo.size());

        Carta celulaBeta = cartas.stream().filter(c -> c.getId() == 3).findFirst().orElseThrow();
        assertEquals(celulaBeta.getOrganelas().size(), glossarioService.listarDaCarta(celulaBeta).size());
        assertTrue(glossarioService.listarDaCarta(null).isEmpty());
    }
}
