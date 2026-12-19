package br.edu.ifsp.pep;

import br.edu.ifsp.pep.model.Carta;
import br.edu.ifsp.pep.service.CartaService;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AssetIntegrityTest {

    private static Path resolveImagesDir() {
        Path direct = Path.of("src/main/resources/images");
        if (Files.isDirectory(direct)) {
            return direct;
        }
        Path fromRoot = Path.of("src/CelulaSecretaV2/src/main/resources/images");
        assertTrue(Files.isDirectory(fromRoot), "Diretório de imagens não encontrado.");
        return fromRoot;
    }

    private static Set<String> listExactFileNames(Path dir) throws IOException {
        try (Stream<Path> stream = Files.list(dir)) {
            return stream
                    .filter(Files::isRegularFile)
                    .map(p -> p.getFileName().toString())
                    .collect(Collectors.toCollection(TreeSet::new));
        }
    }

    @Test
    void todasAsImagensDeCartasDevemExistirComCaseExatoESemExtras() throws IOException {
        Path imagesDir = resolveImagesDir();
        List<Carta> cartas = new CartaService().carregarCartas();
        Set<String> expectedFiles = cartas.stream()
                .map(c -> c.getNomeImagem() + ".png")
                .collect(Collectors.toCollection(TreeSet::new));

        assertEquals(cartas.size(), expectedFiles.size(), "Nomes de imagem duplicados em CartaService.");

        for (String pasta : List.of("carta_menor", "carta_maior", "carta_sorteada")) {
            Path subDir = imagesDir.resolve(pasta);
            assertTrue(Files.isDirectory(subDir), "Pasta ausente: " + pasta);
            Set<String> actualFiles = listExactFileNames(subDir);

            Set<String> faltantes = new TreeSet<>(expectedFiles);
            faltantes.removeAll(actualFiles);
            Set<String> extras = new TreeSet<>(actualFiles);
            extras.removeAll(expectedFiles);

            assertTrue(faltantes.isEmpty(), "PNGs faltantes (ou case divergente) em " + pasta + ": " + faltantes);
            assertTrue(extras.isEmpty(), "PNGs extras não referenciados em " + pasta + ": " + extras);
        }
    }

    @Test
    void imagensAuxiliaresDevemExistirESemArquivosOrfaos() throws IOException {
        Path imagesDir = resolveImagesDir();
        Set<String> rootFiles = listExactFileNames(imagesDir);

        assertTrue(rootFiles.contains("background.png"), "background.png ausente.");
        assertTrue(rootFiles.contains("icon.png"), "icon.png ausente.");
        assertTrue(rootFiles.contains("verso.png"), "verso.png ausente.");
        assertFalse(rootFiles.contains("enter.png"), "Arquivo órfão enter.png não deveria existir.");
        assertFalse(rootFiles.contains("dark_enter.png"), "Arquivo órfão dark_enter.png não deveria existir.");
    }
}
