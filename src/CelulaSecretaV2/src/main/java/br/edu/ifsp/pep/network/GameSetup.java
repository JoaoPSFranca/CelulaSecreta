package br.edu.ifsp.pep.network;

/**
 * Configuração inicial de uma partida (solo, host multiplayer ou cliente multiplayer).
 */
public record GameSetup(GameMode mode, String roomCode) {
    public static GameSetup singlePlayer() {
        return new GameSetup(GameMode.SINGLE_PLAYER, null);
    }

    public static GameSetup host() {
        return new GameSetup(GameMode.MULTIPLAYER_HOST, null);
    }

    public static GameSetup join(String roomCode) {
        return new GameSetup(GameMode.MULTIPLAYER_CLIENT, roomCode);
    }
}
