package br.com.psoft.arena.services.ranking;
import br.com.psoft.arena.dtos.ranking.RankingResponseDto;


/**
 * 
 * RankingService
 * Contrato de Serviço respónsavel pela consulta e cálculo de rankins de 
 * atividades e turmas. 
 */
public interface RankingService {
    /**
     * Consulta o ranking de desempenho participantes de uma atividade especifica. 
     * 
     * @param atividadeId identificador daa atividade consulta
     * @param usuarioId identificador de usuário solicitante (professor respónsavel ou estudante matriculado)
     * @return {@link RankingResponseDto} contento a classificação ordenada da atividade
     */
    RankingResponseDto consultarRankingAtividade(Long atividadeId, Long usuarioId);

    /**
     * Consulta o ranking dos estudantes matriculados em uma turma,
     * considerando a soma das notas obtidas nas atividades avaliadas da turma. 
     * 
     * @param turmaId identificador da turma consultada 
     * @param UsuarioId identificador  do  usuário solicitante (Professor responsável ou estudante matriculado da turma)
     * @return {@link RankingResponseDto} contento a classificação geral da turma
     */
    RankingResponseDto consultarRankingTurma(Long turmaId, Long usuarioId);  

    
}
