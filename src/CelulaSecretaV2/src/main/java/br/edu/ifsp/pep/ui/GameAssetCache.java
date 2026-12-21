package br.edu.ifsp.pep.ui;

import javafx.scene.image.Image;

import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Cache thread-safe compartilhado de imagens da interface JavaFX.
 * Não armazena valores {@code null} (recursos ausentes registram aviso via JUL e retornam {@code null}).
 */
public final class GameAssetCache {

    private static final Logger LOG = Logger.getLogger(GameAssetCache.class.getName());

    private static final String CARTA_MENOR_DIR = "/images/carta_menor/";
    private static final String CARTA_MAIOR_DIR = "/images/carta_maior/";
    private static final String CARTA_SORTEADA_DIR = "/images/carta_sorteada/";
    private static final String VERSO_PATH = "/images/verso.png";
    private static final String ICON_PATH = "/images/icon.png";

    private final ConcurrentHashMap<String, Image> cache = new ConcurrentHashMap<>();

    public Image getImage(String resourcePath) {
        if (resourcePath == null || resourcePath.isBlank()) {
            return null;
        }
        Image cached = cache.get(resourcePath);
        if (cached != null) {
            return cached;
        }

        try (InputStream stream = GameAssetCache.class.getResourceAsStream(resourcePath)) {
            if (stream == null) {
                LOG.warning(() -> "Recurso de imagem não encontrado: " + resourcePath);
                return null;
            }
            Image image = new Image(stream);
            if (image.isError()) {
                LOG.log(Level.WARNING, "Falha ao decodificar imagem: " + resourcePath, image.getException());
                return null;
            }
            Image existing = cache.putIfAbsent(resourcePath, image);
            return existing != null ? existing : image;
        } catch (IOException e) {
            LOG.log(Level.WARNING, "Erro de I/O ao carregar imagem: " + resourcePath, e);
            return null;
        }
    }

    /** Carrega miniatura de carta; {@code nomeImagem} pode omitir ou incluir a extensão {@code .png}. */
    public Image getCartaMenor(String nomeImagem) {
        return getCardImage(CARTA_MENOR_DIR, nomeImagem);
    }

    /** Carrega imagem ampliada de carta; {@code nomeImagem} pode omitir ou incluir a extensão {@code .png}. */
    public Image getCartaMaior(String nomeImagem) {
        return getCardImage(CARTA_MAIOR_DIR, nomeImagem);
    }

    /** Carrega imagem da carta secreta; {@code nomeImagem} pode omitir ou incluir a extensão {@code .png}. */
    public Image getCartaSorteada(String nomeImagem) {
        return getCardImage(CARTA_SORTEADA_DIR, nomeImagem);
    }

    public Image getVerso() {
        return getImage(VERSO_PATH);
    }

    public Image getIcon() {
        return getImage(ICON_PATH);
    }

    private Image getCardImage(String directory, String nomeImagem) {
        if (nomeImagem == null || nomeImagem.isBlank()) {
            return null;
        }
        String fileName = nomeImagem.endsWith(".png") ? nomeImagem : nomeImagem + ".png";
        return getImage(directory + fileName);
    }
}
