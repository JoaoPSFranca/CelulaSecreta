package br.edu.ifsp.pep.logic;

import br.edu.ifsp.pep.model.Carta;
import br.edu.ifsp.pep.model.Equipe;
import br.edu.ifsp.pep.model.Pergunta;
import br.edu.ifsp.pep.model.Turno;
import br.edu.ifsp.pep.service.CartaService;
import br.edu.ifsp.pep.service.PerguntaService;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

public class GameManager {

    // --- Atributos de Estado e Dados ---
    private Equipe suaEquipe;
    private Equipe equipeOponente;
    private Turno turnoAtual = Turno.OPONENTE;
    private boolean esperandoRespostaDoJogador = false;
    private boolean modoPalpite = false;
    private boolean jogoFinalizado = false;
    private final List<Carta> todasAsCartas;
    private final List<Pergunta> bancoDePerguntas;
    private final Set<Pergunta> perguntasJaFeitas = new LinkedHashSet<>();

    // --- Lógica do Oponente (Abstraída) ---
    private final Opponent opponent;

    public GameManager(Opponent opponent) {
        CartaService cartaService = new CartaService();
        PerguntaService perguntaService = new PerguntaService();
        this.todasAsCartas = List.copyOf(cartaService.carregarCartas());
        this.bancoDePerguntas = List.copyOf(perguntaService.carregarPerguntas());
        this.opponent = opponent;

        iniciarNovoJogo();
    }

    public void iniciarNovoJogo() {
        perguntasJaFeitas.clear();
        esperandoRespostaDoJogador = false;
        modoPalpite = false;
        jogoFinalizado = false;

        List<Carta> baralhoParaSorteio = new ArrayList<>(todasAsCartas);
        Collections.shuffle(baralhoParaSorteio);

        suaEquipe = new Equipe(baralhoParaSorteio.removeFirst());
        equipeOponente = new Equipe(baralhoParaSorteio.removeFirst());

        if (this.opponent != null) {
            opponent.iniciarNovaPartida(todasAsCartas);
        }

        turnoAtual = ThreadLocalRandom.current().nextBoolean() ? Turno.JOGADOR : Turno.OPONENTE;
    }

    // --- Getters de Estado (para o Controller ler) ---
    public Turno getTurnoAtual() { return turnoAtual; }
    public boolean isEsperandoRespostaDoJogador() { return esperandoRespostaDoJogador; }
    public boolean isModoPalpite() { return modoPalpite; }
    public List<Carta> getTodasAsCartas() { return todasAsCartas; }
    public List<Pergunta> getBancoDePerguntas() { return bancoDePerguntas; }
    public Set<Pergunta> getPerguntasJaFeitas() { return Collections.unmodifiableSet(perguntasJaFeitas); }
    public Equipe getSuaEquipe() { return suaEquipe; }
    public Equipe getEquipeOponente() { return equipeOponente; }
    public boolean isJogoFinalizado() { return jogoFinalizado; }

    public void definirCartaSecretaJogador(Carta carta) {
        this.suaEquipe = new Equipe(carta);
    }

    public void definirCartaSecretaOponente(Carta carta) {
        this.equipeOponente = new Equipe(carta);
    }

    /**
     * Fonte única de verdade para o turno: derivada diretamente de {@link #turnoAtual}.
     */
    public boolean isMyTurn() { return turnoAtual == Turno.JOGADOR; }

    public void setMyTurn(boolean myTurn) {
        this.turnoAtual = myTurn ? Turno.JOGADOR : Turno.OPONENTE;
    }

    // --- Ações do Jogo (chamadas pelo Controller) ---

    public void alternarModoPalpite() {
        this.modoPalpite = !this.modoPalpite;
    }

    public void finalizarRespostaDoJogador() {
        this.esperandoRespostaDoJogador = false;
        this.turnoAtual = Turno.JOGADOR;
    }

    public boolean verificarPalpite(Carta cartaDoPalpite, boolean isMyGuess) {
        if (cartaDoPalpite == null) {
            return false;
        }
        Carta cartaAlvo = isMyGuess ? equipeOponente.cartaSecreta() : suaEquipe.cartaSecreta();
        this.jogoFinalizado = true;
        return cartaAlvo != null && cartaDoPalpite.id() == cartaAlvo.id();
    }

    public RespostaOponente processarRespostaDoOponente(Pergunta perguntaFeita) {
        if (perguntaFeita == null) {
            throw new IllegalArgumentException("A pergunta feita não pode ser nula.");
        }
        if (jogoFinalizado) {
            throw new IllegalStateException("Não é possível processar perguntas após o fim da partida.");
        }
        boolean resposta = perguntaFeita.testar(equipeOponente.cartaSecreta());
        this.turnoAtual = Turno.OPONENTE;
        return new RespostaOponente(resposta);
    }

    public void processarRespostaDoJogador(Pergunta perguntaFeitaPeloOponente, boolean resposta) {
        if (perguntaFeitaPeloOponente == null) {
            throw new IllegalArgumentException("A pergunta do oponente não pode ser nula.");
        }
        if (opponent != null) {
            opponent.processarRespostaDoJogador(perguntaFeitaPeloOponente, resposta);
        }
        this.esperandoRespostaDoJogador = false;
        this.turnoAtual = Turno.JOGADOR;
    }

    public ResultadoTurnoOponente executarTurnoOponente() {
        if (jogoFinalizado || opponent == null) {
            return new ResultadoTurnoOponente(null, null);
        }

        List<Pergunta> perguntasDisponiveis = new ArrayList<>(bancoDePerguntas);
        perguntasDisponiveis.removeAll(perguntasJaFeitas);

        AcaoOponente acao = opponent.escolherProximaAcao(perguntasDisponiveis);

        if (acao == null) {
            return new ResultadoTurnoOponente(null, null);
        }

        if (acao.isPergunta()) {
            Pergunta perguntaEscolhida = acao.getPergunta();
            perguntasJaFeitas.add(perguntaEscolhida);
            this.esperandoRespostaDoJogador = true;
            this.turnoAtual = Turno.JOGADOR;
            return new ResultadoTurnoOponente(perguntaEscolhida, null);
        }

        if (acao.isPalpite()) {
            Carta palpite = acao.getPalpite();
            boolean acertou = verificarPalpite(palpite, false);
            this.jogoFinalizado = true;
            return new ResultadoTurnoOponente(null, new PalpiteOponente(palpite, acertou));
        }

        return new ResultadoTurnoOponente(null, null);
    }

    public record RespostaOponente(boolean resposta) {}
    public record ResultadoTurnoOponente(Pergunta pergunta, PalpiteOponente palpite) {}
    public record PalpiteOponente(Carta carta, boolean acertou) {}
}
