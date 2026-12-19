package br.edu.ifsp.pep.docs;

import br.edu.ifsp.pep.model.Carta;
import br.edu.ifsp.pep.model.ChallengeItem;
import br.edu.ifsp.pep.model.OrganelaInfo;
import br.edu.ifsp.pep.model.Pergunta;
import br.edu.ifsp.pep.service.CartaService;
import br.edu.ifsp.pep.service.ChallengeService;
import br.edu.ifsp.pep.service.GlossarioService;
import br.edu.ifsp.pep.service.PerguntaService;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Gerador automático de catálogos Markdown em {@code docs/} a partir dos serviços reais do jogo.
 * Permanece em {@code src/test/} para não ser empacotado no Fat JAR nem na imagem jlink/jpackage.
 */
public class GameDocsGenerator {

    private static final List<String> PASTAS_CARTAS = List.of("carta_menor", "carta_maior", "carta_sorteada");

    public static void main(String[] args) throws IOException {
        Path projectDir = resolveProjectDir();
        Path outputDir = args.length > 0 ? Path.of(args[0]) : resolveDefaultDocsDir(projectDir);
        Path imagesDir = projectDir.resolve("src/main/resources/images");

        Files.createDirectories(outputDir);

        List<Carta> cartas = new CartaService().carregarCartas();
        List<Pergunta> perguntas = new PerguntaService().carregarPerguntas();
        List<ChallengeItem> desafios = new ChallengeService().carregarDesafios();
        GlossarioService glossarioService = new GlossarioService();

        Files.writeString(outputDir.resolve("CATALOGO_CARTAS.md"),
                gerarCatalogoCartas(cartas, imagesDir), StandardCharsets.UTF_8);
        Files.writeString(outputDir.resolve("CATALOGO_PERGUNTAS.md"),
                gerarCatalogoPerguntas(perguntas, cartas), StandardCharsets.UTF_8);
        Files.writeString(outputDir.resolve("CATALOGO_DESAFIOS.md"),
                gerarCatalogoDesafios(desafios), StandardCharsets.UTF_8);
        Files.writeString(outputDir.resolve("GLOSSARIO.md"),
                gerarGlossario(glossarioService, cartas), StandardCharsets.UTF_8);

        System.out.println("Documentação gerada em: " + outputDir.toAbsolutePath());
    }

    private static Path resolveProjectDir() {
        Path cwd = Path.of("").toAbsolutePath();
        if (Files.isDirectory(cwd.resolve("src/main/resources/images"))) {
            return cwd;
        }
        Path sub = cwd.resolve("src/CelulaSecretaV2");
        if (Files.isDirectory(sub.resolve("src/main/resources/images"))) {
            return sub;
        }
        throw new IllegalStateException("Não foi possível localizar src/CelulaSecretaV2 a partir de " + cwd);
    }

    private static Path resolveDefaultDocsDir(Path projectDir) {
        if (projectDir.getFileName().toString().equals("CelulaSecretaV2")
                && projectDir.getParent() != null
                && projectDir.getParent().getParent() != null) {
            return projectDir.getParent().getParent().resolve("docs");
        }
        return projectDir.resolve("docs");
    }

    private static Set<String> listExactNames(Path dir) throws IOException {
        try (Stream<Path> s = Files.list(dir)) {
            return s.filter(Files::isRegularFile)
                    .map(p -> p.getFileName().toString())
                    .collect(Collectors.toCollection(TreeSet::new));
        }
    }

    private static String escapeCell(String text) {
        return text == null ? "" : text.replace("|", "\\|").replace("\n", " ");
    }

    private static String gerarCatalogoCartas(List<Carta> cartas, Path imagesDir) throws IOException {
        Map<String, Set<String>> arquivosPorPasta = new LinkedHashMap<>();
        for (String pasta : PASTAS_CARTAS) {
            arquivosPorPasta.put(pasta, listExactNames(imagesDir.resolve(pasta)));
        }

        Map<String, Long> porReino = new TreeMap<>();
        Map<Integer, Long> porDificuldade = new TreeMap<>();
        int pngsOk = 0;
        for (Carta c : cartas) {
            porReino.merge(c.getReino().getNome(), 1L, Long::sum);
            porDificuldade.merge(c.getNivelDificuldade(), 1L, Long::sum);
        }

        StringBuilder sb = new StringBuilder();
        sb.append("# Catálogo de Cartas — Célula Secreta\n\n");
        sb.append("> Gerado automaticamente por `GameDocsGenerator` a partir de `CartaService`. Não edite manualmente.\n\n");
        sb.append("## Resumo\n\n");
        sb.append("- **Total de cartas:** ").append(cartas.size()).append('\n');
        sb.append("- **Por reino:** ");
        sb.append(porReino.entrySet().stream()
                .map(e -> e.getKey() + " (" + e.getValue() + ")")
                .collect(Collectors.joining(", "))).append('\n');
        sb.append("- **Por dificuldade:** ");
        sb.append(porDificuldade.entrySet().stream()
                .map(e -> "Nível " + e.getKey() + " (" + e.getValue() + ")")
                .collect(Collectors.joining(", "))).append("\n\n");

        sb.append("## Cartas\n\n");
        sb.append("| ID | Nome | Reino | Dif. | Descrição | Funções | Tokens (`organelas`) | PNG | Status PNGs |\n");
        sb.append("|---:|---|---|---:|---|---|---|---|---|\n");
        for (Carta c : cartas) {
            String arquivo = c.getNomeImagem() + ".png";
            boolean okTodas = PASTAS_CARTAS.stream()
                    .allMatch(p -> arquivosPorPasta.get(p).contains(arquivo));
            if (okTodas) {
                pngsOk++;
            }
            String status = okTodas ? "OK (3/3)" : "FALTANTE";
            sb.append("| ").append(c.getId())
                    .append(" | ").append(escapeCell(c.getNome()))
                    .append(" | ").append(escapeCell(c.getReino().getNome()))
                    .append(" | ").append(c.getNivelDificuldade())
                    .append(" | ").append(escapeCell(c.getDescricao()))
                    .append(" | ").append(escapeCell(String.join("; ", c.getFuncoes())))
                    .append(" | `").append(String.join("`, `", c.getOrganelas())).append("`")
                    .append(" | `").append(arquivo).append("`")
                    .append(" | ").append(status)
                    .append(" |\n");
        }
        sb.append("\n- **Validação case-sensitive de PNGs:** ")
                .append(pngsOk).append('/').append(cartas.size())
                .append(" cartas presentes em `carta_menor/`, `carta_maior/` e `carta_sorteada/`.\n");
        return sb.toString();
    }

    private static String gerarCatalogoPerguntas(List<Pergunta> perguntas, List<Carta> cartas) {
        Map<Pergunta.CategoriaPergunta, Long> porCategoria = new LinkedHashMap<>();
        for (Pergunta p : perguntas) {
            porCategoria.merge(p.getCategoria(), 1L, Long::sum);
        }

        StringBuilder sb = new StringBuilder();
        sb.append("# Catálogo de Perguntas (Fase 1) — Célula Secreta\n\n");
        sb.append("> Gerado automaticamente por `GameDocsGenerator` a partir de `PerguntaService` e `CartaService`. Não edite manualmente.\n\n");
        sb.append("## Resumo\n\n");
        sb.append("- **Total de perguntas:** ").append(perguntas.size()).append('\n');
        sb.append("- **Por categoria:** ");
        sb.append(porCategoria.entrySet().stream()
                .map(e -> e.getKey().name() + " (" + e.getValue() + ")")
                .collect(Collectors.joining(", "))).append("\n\n");

        sb.append("| ID | Categoria | Enunciado | `true` | `false` | Alerta | Cartas correspondentes |\n");
        sb.append("|---:|---|---|---:|---:|---|---|\n");
        for (Pergunta p : perguntas) {
            List<String> casam = cartas.stream()
                    .filter(p::testar)
                    .map(Carta::getNome)
                    .toList();
            int nTrue = casam.size();
            int nFalse = cartas.size() - nTrue;
            String alerta = (nTrue == 0 || nTrue == cartas.size()) ? "REVISAR" : "OK";
            sb.append("| ").append(p.getId())
                    .append(" | `").append(p.getCategoria().name()).append("`")
                    .append(" | ").append(escapeCell(p.getTexto()))
                    .append(" | ").append(nTrue)
                    .append(" | ").append(nFalse)
                    .append(" | ").append(alerta)
                    .append(" | ").append(escapeCell(String.join(", ", casam)))
                    .append(" |\n");
        }
        return sb.toString();
    }

    private static String gerarCatalogoDesafios(List<ChallengeItem> desafios) {
        Map<Integer, Long> porDificuldade = new TreeMap<>();
        Map<String, Long> porTopico = new TreeMap<>();
        int[] posicaoCorreta = new int[4];
        for (ChallengeItem item : desafios) {
            porDificuldade.merge(item.dificuldade(), 1L, Long::sum);
            porTopico.merge(item.topico(), 1L, Long::sum);
            int idx = item.opcoes().indexOf(item.respostaCorreta());
            if (idx >= 0 && idx < 4) {
                posicaoCorreta[idx]++;
            }
        }

        StringBuilder sb = new StringBuilder();
        sb.append("# Catálogo de Desafios (Fase 2) — Célula Secreta\n\n");
        sb.append("> **Aviso:** material destinado a **professores e desenvolvedores** — contém gabarito e explicações. Não exibir este arquivo diretamente ao aluno durante a partida.\n");
        sb.append("> Gerado automaticamente por `GameDocsGenerator` a partir de `ChallengeService`. Não edite manualmente.\n\n");

        sb.append("## Estatísticas\n\n");
        sb.append("- **Total de questões:** ").append(desafios.size()).append('\n');
        sb.append("- **Por dificuldade:** ");
        sb.append(porDificuldade.entrySet().stream()
                .map(e -> "Nível " + e.getKey() + " (" + e.getValue() + ")")
                .collect(Collectors.joining(", "))).append('\n');
        sb.append("- **Por tópico (").append(porTopico.size()).append("):** ");
        sb.append(porTopico.entrySet().stream()
                .map(e -> e.getKey() + " (" + e.getValue() + ")")
                .collect(Collectors.joining(", "))).append('\n');
        sb.append("- **Posição da resposta correta antes do embaralhamento:** ")
                .append("A=").append(posicaoCorreta[0])
                .append(", B=").append(posicaoCorreta[1])
                .append(", C=").append(posicaoCorreta[2])
                .append(", D=").append(posicaoCorreta[3])
                .append(" *(em tempo de execução, `obterDesafiosAleatorios` embaralha as 4 opções)*\n\n");

        sb.append("## Questões\n\n");
        for (ChallengeItem item : desafios) {
            sb.append("### #").append(item.id()).append(" — ").append(item.topico())
                    .append(" (Nível ").append(item.dificuldade()).append(")\n\n");
            sb.append(item.pergunta()).append("\n\n");
            char letra = 'A';
            for (String opcao : item.opcoes()) {
                boolean correta = opcao.equals(item.respostaCorreta());
                sb.append("- ").append(letra++).append(") ")
                        .append(correta ? "**" + opcao + "** *(correta)*" : opcao)
                        .append('\n');
            }
            sb.append("\n**Explicação:** ").append(item.explicacao()).append("\n\n");
        }
        return sb.toString();
    }

    private static String gerarGlossario(GlossarioService glossarioService, List<Carta> cartas) {
        List<OrganelaInfo> todos = glossarioService.listarTodos();
        Map<OrganelaInfo.CategoriaEstrutura, Long> porCategoria = new LinkedHashMap<>();
        for (OrganelaInfo info : todos) {
            porCategoria.merge(info.categoria(), 1L, Long::sum);
        }

        Set<String> tokensCartas = new TreeSet<>();
        for (Carta c : cartas) {
            tokensCartas.addAll(c.getOrganelas());
        }
        long cobertos = tokensCartas.stream()
                .filter(t -> glossarioService.buscarPorToken(t).isPresent())
                .count();

        StringBuilder sb = new StringBuilder();
        sb.append("# Glossário de Estruturas e Organelas — Célula Secreta\n\n");
        sb.append("> Gerado automaticamente por `GameDocsGenerator` a partir de `GlossarioService` e `CartaService`. Não edite manualmente.\n\n");
        sb.append("## Resumo\n\n");
        sb.append("- **Total de entradas:** ").append(todos.size()).append('\n');
        sb.append("- **Cobertura de tokens das cartas:** ").append(cobertos).append('/').append(tokensCartas.size()).append('\n');
        sb.append("- **Por categoria:** ");
        sb.append(porCategoria.entrySet().stream()
                .map(e -> e.getKey().getRotulo() + " (" + e.getValue() + ")")
                .collect(Collectors.joining(", "))).append("\n\n");

        sb.append("| Token | Nome | Categoria | Definição |\n");
        sb.append("|---|---|---|---|\n");
        for (OrganelaInfo info : todos) {
            sb.append("| `").append(info.token()).append("`")
                    .append(" | ").append(escapeCell(info.nome()))
                    .append(" | ").append(escapeCell(info.categoria().getRotulo()))
                    .append(" | ").append(escapeCell(info.definicao()))
                    .append(" |\n");
        }
        return sb.toString();
    }
}
