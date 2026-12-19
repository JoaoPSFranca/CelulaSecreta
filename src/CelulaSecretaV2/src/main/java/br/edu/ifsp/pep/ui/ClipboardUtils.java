package br.edu.ifsp.pep.ui;

import javafx.animation.PauseTransition;
import javafx.scene.control.Button;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.util.Duration;

import java.util.WeakHashMap;

/**
 * Helper para copiar textos para a área de transferência com feedback visual
 * seguro contra cliques repetidos e sem criar threads adicionais.
 */
public final class ClipboardUtils {

    private static final String ORIGINAL_TEXT_KEY = "clipboard.originalText";
    private static final String FEEDBACK_TEXT = "Copiado!";
    private static final WeakHashMap<Button, PauseTransition> ACTIVE_TIMERS = new WeakHashMap<>();

    private ClipboardUtils() {
    }

    public static void copyWithFeedback(String text, Button button) {
        if (text == null || text.isEmpty() || button == null) {
            return;
        }

        Clipboard clipboard = Clipboard.getSystemClipboard();
        ClipboardContent content = new ClipboardContent();
        content.putString(text);
        clipboard.setContent(content);

        String originalText = (String) button.getProperties().computeIfAbsent(
                ORIGINAL_TEXT_KEY, k -> button.getText());
        button.setText(FEEDBACK_TEXT);

        PauseTransition anterior = ACTIVE_TIMERS.remove(button);
        if (anterior != null) {
            anterior.stop();
        }

        PauseTransition restore = new PauseTransition(Duration.seconds(2));
        restore.setOnFinished(e -> {
            button.setText(originalText);
            ACTIVE_TIMERS.remove(button);
        });
        ACTIVE_TIMERS.put(button, restore);
        restore.play();
    }
}
