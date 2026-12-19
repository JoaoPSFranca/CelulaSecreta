package br.edu.ifsp.pep.logic;

import br.edu.ifsp.pep.model.Carta;
import br.edu.ifsp.pep.model.Pergunta;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

public class OpponentAI implements Opponent {

    private List<Carta> cartasCandidatas;

    @Override
    public void iniciarNovaPartida(List<Carta> todasAsCartas) {
        if (todasAsCartas == null) {
            this.cartasCandidatas = new ArrayList<>();
            return;
        }
        this.cartasCandidatas = new ArrayList<>(todasAsCartas);
    }

    /**
     * Escolhe a pergunta que melhor divide o conjunto de candidatas (divisão binária próxima de 50%).
     * Retorna {@code null} quando não há mais cartas candidatas (ex.: respostas inconsistentes do jogador).
     */
    @Override
    public AcaoOponente decidirAcao(List<Pergunta> perguntasDisponiveis, List<Carta> cartasAtivasNoTabuleiro) {
        if (this.cartasCandidatas == null || this.cartasCandidatas.isEmpty()) {
            return null;
        }

        if (cartasCandidatas.size() > 1 && perguntasDisponiveis != null && !perguntasDisponiveis.isEmpty()) {
            double alvo = cartasCandidatas.size() / 2.0;
            double menorDistancia = Double.MAX_VALUE;
            List<Pergunta> melhoresPerguntas = new ArrayList<>();

            for (Pergunta p : perguntasDisponiveis) {
                if (p == null) {
                    continue;
                }
                long countSim = this.cartasCandidatas.stream().filter(p::testar).count();
                if (countSim > 0 && countSim < this.cartasCandidatas.size()) {
                    double distancia = Math.abs(countSim - alvo);
                    if (distancia < menorDistancia - 1e-9) {
                        menorDistancia = distancia;
                        melhoresPerguntas.clear();
                        melhoresPerguntas.add(p);
                    } else if (Math.abs(distancia - menorDistancia) <= 1e-9) {
                        melhoresPerguntas.add(p);
                    }
                }
            }

            if (!melhoresPerguntas.isEmpty()) {
                int index = ThreadLocalRandom.current().nextInt(melhoresPerguntas.size());
                return AcaoOponente.criarAcaoDePergunta(melhoresPerguntas.get(index));
            }
        }

        int index = ThreadLocalRandom.current().nextInt(cartasCandidatas.size());
        return AcaoOponente.criarAcaoDePalpite(cartasCandidatas.get(index));
    }

    @Override
    public void processarRespostaDoJogador(Pergunta pergunta, boolean resposta) {
        if (pergunta == null || this.cartasCandidatas == null || this.cartasCandidatas.isEmpty()) {
            return;
        }

        this.cartasCandidatas = cartasCandidatas.stream()
                .filter(carta -> pergunta.testar(carta) == resposta)
                .collect(Collectors.toList());
    }
}
