package br.edu.ifsp.pep.ui;

import br.edu.ifsp.pep.model.Carta;
import br.edu.ifsp.pep.model.OrganelaInfo;
import br.edu.ifsp.pep.model.OrganelaInfo.CategoriaEstrutura;
import br.edu.ifsp.pep.service.GlossarioService;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.net.URL;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Modal de glossário reutilizável (menu inicial e Fase 1) com abas de
 * organelas/estruturas e cartas, busca textual e filtros por categoria/reino.
 */
public final class GlossarioModal {

    private static final String MODAL_ID = "glossarioModal";
    private static final Map<String, Image> IMAGE_CACHE = new HashMap<>();

    private GlossarioModal() {
    }

    public static void exibir(StackPane rootPane, GlossarioService glossarioService, List<Carta> cartas) {
        VBox card = new VBox(14);
        card.getStyleClass().add("modal-card");
        card.setMaxSize(960, 660);
        card.setPrefSize(920, 640);
        card.setAlignment(Pos.TOP_CENTER);

        Label titulo = new Label("Glossário — Célula Secreta");
        titulo.getStyleClass().add("modal-title");

        TabPane tabs = new TabPane();
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        VBox.setVgrow(tabs, Priority.ALWAYS);

        Tab tabOrganelas = new Tab("Organelas & Estruturas", buildOrganelasTab(glossarioService));
        Tab tabCartas = new Tab("Cartas", buildCartasTab(glossarioService, cartas));
        tabs.getTabs().addAll(tabOrganelas, tabCartas);

        Button btnFechar = new Button("Fechar");
        btnFechar.getStyleClass().add("round-button");
        btnFechar.setDefaultButton(true);
        btnFechar.setStyle("-fx-padding: 8 36 8 36;");

        card.getChildren().addAll(titulo, tabs, btnFechar);

        StackPane backdrop = UIAlert.mostrarModal(rootPane, MODAL_ID, card, () -> {});
        btnFechar.setOnAction(e -> UIAlert.fecharModal(rootPane, backdrop));
        Platform.runLater(btnFechar::requestFocus);
    }

    private static VBox buildOrganelasTab(GlossarioService glossarioService) {
        TextField searchField = new TextField();
        searchField.setPromptText("Buscar organela ou estrutura...");

        FlowPane chips = new FlowPane(8, 8);
        VBox listBox = new VBox(10);
        listBox.setFillWidth(true);

        ScrollPane scroll = new ScrollPane(listBox);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background-color: transparent; -fx-padding: 6;");
        VBox.setVgrow(scroll, Priority.ALWAYS);

        CategoriaEstrutura[] selected = {null};
        Runnable refresh = () -> {
            listBox.getChildren().clear();
            String termo = searchField.getText() == null ? "" : searchField.getText().trim().toLowerCase(Locale.ROOT);
            List<OrganelaInfo> base = selected[0] == null
                    ? glossarioService.listarTodos()
                    : glossarioService.listarPorCategoria(selected[0]);

            List<OrganelaInfo> filtrados = base.stream()
                    .filter(info -> termo.isEmpty()
                            || info.nome().toLowerCase(Locale.ROOT).contains(termo)
                            || info.definicao().toLowerCase(Locale.ROOT).contains(termo)
                            || info.token().toLowerCase(Locale.ROOT).contains(termo))
                    .toList();

            if (filtrados.isEmpty()) {
                Label vazio = new Label("Nenhuma estrutura encontrada para este filtro.");
                vazio.getStyleClass().add("chat-msg-system");
                vazio.setWrapText(true);
                listBox.getChildren().add(vazio);
                return;
            }

            for (OrganelaInfo info : filtrados) {
                Label nome = new Label(info.nome());
                nome.getStyleClass().add("tutorial-section-title");
                nome.setWrapText(true);

                Label cat = new Label(info.categoria().getRotulo());
                cat.setStyle("-fx-font-size: 12px; -fx-text-fill: #99b8b1; -fx-font-weight: bold;");

                Label def = new Label(info.definicao());
                def.getStyleClass().add("modal-subtitle");
                def.setStyle("-fx-font-size: 14px;");
                def.setWrapText(true);
                def.setMaxWidth(Double.MAX_VALUE);

                HBox header = new HBox(12, nome, cat);
                header.setAlignment(Pos.CENTER_LEFT);

                VBox itemCard = new VBox(4, header, def);
                itemCard.getStyleClass().add("glossary-card");
                listBox.getChildren().add(itemCard);
            }
        };

        Button chipTodas = createFilterChip("Todas", true);
        chips.getChildren().add(chipTodas);
        chipTodas.setOnAction(e -> {
            selected[0] = null;
            updateChipSelection(chips, chipTodas);
            refresh.run();
        });

        for (CategoriaEstrutura cat : CategoriaEstrutura.values()) {
            Button chip = createFilterChip(cat.getRotulo(), false);
            chip.setOnAction(e -> {
                selected[0] = cat;
                updateChipSelection(chips, chip);
                refresh.run();
            });
            chips.getChildren().add(chip);
        }

        searchField.textProperty().addListener((obs, oldV, newV) -> refresh.run());
        refresh.run();

        VBox container = new VBox(10, searchField, chips, scroll);
        container.setStyle("-fx-padding: 12 4 4 4;");
        return container;
    }

    private static VBox buildCartasTab(GlossarioService glossarioService, List<Carta> cartas) {
        TextField searchField = new TextField();
        searchField.setPromptText("Buscar carta por nome, descrição ou função...");

        Map<String, String> reinos = new LinkedHashMap<>();
        for (Carta carta : cartas) {
            if (carta.getReino() != null) {
                reinos.putIfAbsent(carta.getReino().getNome(), carta.getReino().getDescricao());
            }
        }

        FlowPane chips = new FlowPane(8, 8);
        Label reinoDescLabel = new Label("Todos os reinos representados no jogo.");
        reinoDescLabel.getStyleClass().add("chat-msg-system");
        reinoDescLabel.setWrapText(true);

        VBox listBox = new VBox(10);
        listBox.setFillWidth(true);

        ScrollPane scroll = new ScrollPane(listBox);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background-color: transparent; -fx-padding: 6;");
        VBox.setVgrow(scroll, Priority.ALWAYS);

        String[] selectedReino = {null};
        Runnable refresh = () -> {
            listBox.getChildren().clear();
            String termo = searchField.getText() == null ? "" : searchField.getText().trim().toLowerCase(Locale.ROOT);
            if (selectedReino[0] == null) {
                reinoDescLabel.setText("Todos os reinos representados no jogo.");
            } else {
                reinoDescLabel.setText(selectedReino[0] + ": " + reinos.getOrDefault(selectedReino[0], ""));
            }

            List<Carta> filtradas = cartas.stream()
                    .filter(c -> selectedReino[0] == null
                            || (c.getReino() != null && selectedReino[0].equals(c.getReino().getNome())))
                    .filter(c -> termo.isEmpty()
                            || c.getNome().toLowerCase(Locale.ROOT).contains(termo)
                            || (c.getDescricao() != null && c.getDescricao().toLowerCase(Locale.ROOT).contains(termo))
                            || (c.getFuncoes() != null && c.getFuncoes().stream().anyMatch(f -> f.toLowerCase(Locale.ROOT).contains(termo))))
                    .toList();

            if (filtradas.isEmpty()) {
                Label vazio = new Label("Nenhuma carta encontrada para este filtro.");
                vazio.getStyleClass().add("chat-msg-system");
                listBox.getChildren().add(vazio);
                return;
            }

            for (Carta carta : filtradas) {
                ImageView thumb = new ImageView(loadImage("/images/carta_menor/" + carta.getNomeImagem() + ".png"));
                thumb.setFitHeight(120);
                thumb.setPreserveRatio(true);

                Label nome = new Label(carta.getNome());
                nome.getStyleClass().add("tutorial-section-title");
                nome.setWrapText(true);

                String reinoNome = carta.getReino() != null ? carta.getReino().getNome() : "—";
                Label meta = new Label("Reino: " + reinoNome + "  •  " + formatarDificuldade(carta.getNivelDificuldade()));
                meta.setStyle("-fx-font-size: 12px; -fx-text-fill: #99b8b1; -fx-font-weight: bold;");
                meta.setWrapText(true);

                Label desc = new Label(carta.getDescricao() != null ? carta.getDescricao() : "");
                desc.setStyle("-fx-font-size: 13px; -fx-text-fill: #e0e5e4;");
                desc.setWrapText(true);

                String funcoesTxt = (carta.getFuncoes() == null || carta.getFuncoes().isEmpty())
                        ? "—"
                        : String.join("; ", carta.getFuncoes());
                Label funcoes = new Label("Funções: " + funcoesTxt);
                funcoes.setStyle("-fx-font-size: 13px; -fx-text-fill: #cfe4df;");
                funcoes.setWrapText(true);

                List<OrganelaInfo> itensCarta = glossarioService.listarDaCarta(carta);
                String estruturasTxt = itensCarta.stream()
                        .map(OrganelaInfo::nome)
                        .reduce((a, b) -> a + ", " + b)
                        .orElse("—");
                Label estruturas = new Label("Representado na carta: " + estruturasTxt);
                estruturas.setStyle("-fx-font-size: 12px; -fx-text-fill: #b4cec8;");
                estruturas.setWrapText(true);

                VBox textoBox = new VBox(5, nome, meta, desc, funcoes, estruturas);
                textoBox.setFillWidth(true);
                HBox.setHgrow(textoBox, Priority.ALWAYS);

                HBox row = new HBox(14, thumb, textoBox);
                row.setAlignment(Pos.CENTER_LEFT);
                row.getStyleClass().add("glossary-card");
                listBox.getChildren().add(row);
            }
        };

        Button chipTodos = createFilterChip("Todos", true);
        chips.getChildren().add(chipTodos);
        chipTodos.setOnAction(e -> {
            selectedReino[0] = null;
            updateChipSelection(chips, chipTodos);
            refresh.run();
        });

        for (String reinoNome : reinos.keySet()) {
            Button chip = createFilterChip(reinoNome, false);
            chip.setOnAction(e -> {
                selectedReino[0] = reinoNome;
                updateChipSelection(chips, chip);
                refresh.run();
            });
            chips.getChildren().add(chip);
        }

        searchField.textProperty().addListener((obs, oldV, newV) -> refresh.run());
        refresh.run();

        VBox container = new VBox(10, searchField, chips, reinoDescLabel, scroll);
        container.setStyle("-fx-padding: 12 4 4 4;");
        return container;
    }

    private static Button createFilterChip(String label, boolean selected) {
        Button chip = new Button(label);
        chip.getStyleClass().add("filter-chip");
        if (selected) {
            chip.getStyleClass().add("selected");
        }
        return chip;
    }

    private static void updateChipSelection(FlowPane chips, Button active) {
        chips.getChildren().forEach(node -> node.getStyleClass().remove("selected"));
        active.getStyleClass().add("selected");
    }

    private static String formatarDificuldade(int nivel) {
        return switch (nivel) {
            case 1 -> "Nível 1 (Básico)";
            case 2 -> "Nível 2 (Intermediário)";
            case 3 -> "Nível 3 (Avançado)";
            default -> "Nível " + nivel;
        };
    }

    private static Image loadImage(String path) {
        return IMAGE_CACHE.computeIfAbsent(path, p -> {
            URL url = GlossarioModal.class.getResource(p);
            if (url == null) {
                System.err.println("Recurso de imagem ausente no glossário: " + p);
                return null;
            }
            return new Image(url.toExternalForm());
        });
    }
}
