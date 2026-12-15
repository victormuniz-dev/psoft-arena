package br.com.psoft.arena.models.feedback;

/**
 * Indicação do estudante sobre o resultado da avaliação (US19): se ele concorda
 * ou discorda da avaliação realizada.
 *
 * <p>Segue o padrão dos demais enums de domínio do projeto (US9, US4, US6), que
 * carregam uma descrição legível exposta nas respostas da API.
 */
public enum PosicaoFeedback {
    CONCORDO("Concordo"),
    DISCORDO("Discordo");

    private final String descricao;

    PosicaoFeedback(String descricao) {
        this.descricao = descricao;
    }

    public String getDescricao() {
        return descricao;
    }
}
