package br.edu.ifsp.pep.model;

import java.util.Objects;

public record OrganelaInfo(
        EstruturaCelular estrutura,
        String nome,
        String definicao,
        CategoriaEstrutura categoria
) {
    public enum CategoriaEstrutura {
        ENVOLTORIO_CITOPLASMA("Envoltórios e Citoplasma"),
        ORGANELA("Organelas"),
        NUCLEO_GENETICA("Núcleo e Material Genético"),
        ESTRUTURA_ESPECIALIZADA("Estruturas Especializadas"),
        MOLECULA_CANAL("Moléculas, Íons e Canais"),
        MORFOLOGIA_OUTROS("Morfologia e Outras Estruturas");

        private final String rotulo;

        CategoriaEstrutura(String rotulo) {
            this.rotulo = rotulo;
        }

        public String getRotulo() {
            return rotulo;
        }
    }

    public OrganelaInfo {
        Objects.requireNonNull(estrutura, "Estrutura não pode ser nula.");
        if (nome == null || nome.isBlank()) {
            throw new IllegalArgumentException("Nome não pode ser nulo ou vazio.");
        }
        if (definicao == null || definicao.isBlank()) {
            throw new IllegalArgumentException("Definição não pode ser nula ou vazia.");
        }
        if (categoria == null) {
            throw new IllegalArgumentException("Categoria não pode ser nula.");
        }
    }

    public String token() {
        return estrutura.token();
    }
}
