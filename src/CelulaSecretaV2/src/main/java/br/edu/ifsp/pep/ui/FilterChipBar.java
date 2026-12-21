package br.edu.ifsp.pep.ui;

import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.layout.FlowPane;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Barra reutilizável de botões (chips) de filtro com seleção exclusiva,
 * estilizada exclusivamente via classes CSS {@code .filter-chip} e {@code .filter-chip-active}.
 */
public final class FilterChipBar<T> {

    private static final String CHIP_CLASS = "filter-chip";
    private static final String CHIP_ACTIVE_CLASS = "filter-chip-active";

    private record ChipEntry<T>(T value, Button button) {}

    private final FlowPane container = new FlowPane(8, 8);
    private final List<ChipEntry<T>> entries = new ArrayList<>();
    private final Consumer<T> onSelect;
    private T selected;

    public FilterChipBar(List<T> items, Function<T, String> labelProvider, Consumer<T> onSelect) {
        this("Todas", items, labelProvider, null, onSelect);
    }

    /**
     * @param allLabel         rótulo do chip que representa {@code null} (omita com {@code null}/vazio)
     * @param items            itens exibidos em ordem
     * @param labelProvider    função que gera o texto de cada chip
     * @param initialSelection item inicialmente marcado (pode ser {@code null})
     * @param onSelect         callback disparado ao clicar em um chip
     */
    public FilterChipBar(String allLabel,
                         List<T> items,
                         Function<T, String> labelProvider,
                         T initialSelection,
                         Consumer<T> onSelect) {
        Objects.requireNonNull(items, "items");
        Objects.requireNonNull(labelProvider, "labelProvider");
        this.onSelect = Objects.requireNonNull(onSelect, "onSelect");
        this.container.setAlignment(Pos.CENTER_LEFT);

        if (allLabel != null && !allLabel.isBlank()) {
            addChip(null, allLabel);
        }
        for (T item : items) {
            addChip(item, labelProvider.apply(item));
        }
        select(initialSelection);
    }

    public T getSelected() {
        return selected;
    }

    /** Atualiza o estado visual e o valor selecionado sem disparar {@code onSelect}. */
    public void select(T value) {
        this.selected = value;
        for (ChipEntry<T> entry : entries) {
            Button button = entry.button();
            button.getStyleClass().remove(CHIP_ACTIVE_CLASS);
            if (Objects.equals(entry.value(), value)) {
                button.getStyleClass().add(CHIP_ACTIVE_CLASS);
            }
        }
    }

    public FlowPane getNode() {
        return container;
    }

    private void addChip(T value, String label) {
        Button chip = new Button(label);
        chip.getStyleClass().add(CHIP_CLASS);
        chip.setOnAction(e -> {
            select(value);
            onSelect.accept(value);
        });
        entries.add(new ChipEntry<>(value, chip));
        container.getChildren().add(chip);
    }
}
