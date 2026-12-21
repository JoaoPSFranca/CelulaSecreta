package br.edu.ifsp.pep;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Helpers compartilhados de localização de diretórios do repositório para testes e geradores.
 */
public final class ProjectPaths {

    private ProjectPaths() {
    }

    public static Path resolveRepoRoot() {
        Path cwd = Path.of("").toAbsolutePath();
        if (Files.isDirectory(cwd.resolve("src/CelulaSecretaV2/src/main/resources/images"))) {
            return cwd;
        }
        if ("CelulaSecretaV2".equals(cwd.getFileName().toString())
                && cwd.getParent() != null
                && cwd.getParent().getParent() != null
                && Files.isDirectory(cwd.resolve("src/main/resources/images"))) {
            return cwd.getParent().getParent();
        }
        throw new IllegalStateException("Não foi possível localizar a raiz do repositório a partir de " + cwd);
    }

    public static Path resolveImagesDir() {
        Path imagesDir = resolveRepoRoot().resolve("src/CelulaSecretaV2/src/main/resources/images");
        if (!Files.isDirectory(imagesDir)) {
            throw new IllegalStateException("Diretório de imagens não encontrado: " + imagesDir);
        }
        return imagesDir;
    }

    public static Set<String> listExactFileNames(Path dir) throws IOException {
        try (Stream<Path> stream = Files.list(dir)) {
            return stream
                    .filter(Files::isRegularFile)
                    .map(p -> p.getFileName().toString())
                    .collect(Collectors.toCollection(TreeSet::new));
        }
    }
}
