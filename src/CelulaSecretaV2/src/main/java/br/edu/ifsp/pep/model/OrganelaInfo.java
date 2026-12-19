package br.edu.ifsp.pep.model;

import java.io.Serializable;

public record OrganelaInfo(
        String token,
        String nome,
        String definicao,
        CategoriaEstrutura categoria
) implements Serializable {
    private static final long serialVersionUID = 1L;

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
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("Token não pode ser nulo ou vazio.");
        }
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
}
