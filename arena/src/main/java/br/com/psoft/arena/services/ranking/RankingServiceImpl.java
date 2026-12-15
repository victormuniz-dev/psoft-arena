package br.com.psoft.arena.services.ranking;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.psoft.arena.dtos.ranking.ItemRankingDto;
import br.com.psoft.arena.dtos.ranking.PontuacaoEstudanteDto;
import br.com.psoft.arena.dtos.ranking.RankingResponseDto;
import br.com.psoft.arena.exception.AcessoNegadoException;
import br.com.psoft.arena.exception.BusinessRuleException;
import br.com.psoft.arena.models.atividade.AtividadeModel;
import br.com.psoft.arena.models.estudante.EstudanteModel;
import br.com.psoft.arena.models.submissao.SubmissaoModel;
import br.com.psoft.arena.models.turma.TurmaModel;
import br.com.psoft.arena.repositories.atividade.AtividadeRepository;
import br.com.psoft.arena.repositories.avaliacao.AvaliacaoRepository;
import br.com.psoft.arena.repositories.submissao.SubmissaoRepository;
import br.com.psoft.arena.repositories.turma.TurmaRepository;
import lombok.RequiredArgsConstructor;

/**
 * 
 * RankingServiceImpl
 * Implementação do serviço de consulta e cálculo de ranking de atividade e turmas 
 * Aplicar validação de permissao de acesso por turma e tratemento consistentes de empates 
 * segundo o padrão de competição (ex: (ex.: 1º, 2º, 2º, 4º...). 
 * 
 */
@Service 
@RequiredArgsConstructor 
public class RankingServiceImpl implements  RankingService {

    private final TurmaRepository turmaRepository; 
    private final AtividadeRepository atividadeRepository;
    private final SubmissaoRepository submissaoRepository; 
    private  final AvaliacaoRepository avaliacaoRepository;  


    /**    
     * {@inheritDoc}
     * 
     * @throws BusinessRuleException Se a atividade ou turma associadas não foram encontradas 
     * @throws AcesseNegadoException Se o usuario não for o professor responsável nem estudante da turma
     */
    @Override
    @Transactional (readOnly = true)
    public RankingResponseDto consultarRankingAtividade(Long atividadeId, Long usuarioId) {
        AtividadeModel atividade = atividadeRepository.findById(atividadeId)
                        .orElseThrow(() -> new BusinessRuleException("Atividade não encontrada.")); 
        
        TurmaModel turma = turmaRepository.buscarComEstudantes(atividade.getTurma().getId())
                    .orElseThrow(() -> new BusinessRuleException("Turma não encontrada. ")); 

        validarPermissaoAcesso(turma, usuarioId); 

        List<SubmissaoModel> ultimaSubmissoes = submissaoRepository.findUltimasVersoesPorAtividade(atividadeId);
        List<Long> submissaoIds = ultimaSubmissoes.stream().map(SubmissaoModel::getId).toList(); 

        Map<Long, BigDecimal> notaPorSubmissao = new HashMap<>();
        if (!submissaoIds.isEmpty()) {
            avaliacaoRepository.findBySubmissaoIdIn(submissaoIds).stream()
                    .filter(av -> av.getNotaFinal() != null && av.getNotaFinal().getNota() != null)
                    .forEach(av -> notaPorSubmissao.put(
                            av.getSubmissao().getId(),
                            av.getNotaFinal().getNota()
                    ));
        }
        
        List<PontuacaoEstudanteDto> pontuacao = ultimaSubmissoes.stream()
                                        .filter(sub -> notaPorSubmissao.containsKey(sub.getId()))
                                        .map(sub -> new PontuacaoEstudanteDto(
                                            sub.getEstudante().getId(),
                                            sub.getEstudante().getNome(),
                                            notaPorSubmissao.get(sub.getId())
                                        ))
                                        .toList(); 

           return RankingResponseDto.builder()
           .referenciaId(atividade.getId())
           .titulo(atividade.getTitulo())
           .tipo("ATIVIDADE")
           .classificacao(calcularPosicoesComEmpate(pontuacao))
           .build(); 
     
            
        }       

    /**\
     * {@inheritDoc}
     * 
     * @throws BusinessRuleException se a turma não for encontrada
     * @throws AcessoNegadoException se o usuário não for o professor responsável  nem estudante da turma
     */
    @Override
    @Transactional (readOnly = true)
    public RankingResponseDto consultarRankingTurma(Long turmaId, Long usuarioId) {
        TurmaModel turma = turmaRepository.buscarComEstudantes(turmaId)
                    .orElseThrow(() -> new BusinessRuleException("Turma não encontrada. ")); 

        validarPermissaoAcesso(turma, usuarioId); 

        Map<Long, BigDecimal> somaNotasPorEstudante = new HashMap<>(); 

        for(EstudanteModel est : turma.getEstudantes()){
            somaNotasPorEstudante.put(est.getId(), BigDecimal.ZERO); 
        }

        List<AtividadeModel> atividades = atividadeRepository.findByTurmaId(turmaId); 
        for (AtividadeModel atv : atividades){
            List<SubmissaoModel> ultimas = submissaoRepository.findUltimasVersoesPorAtividade(atv.getId()); 
            List<Long> ids = ultimas.stream().map(SubmissaoModel::getId).toList(); 

            if (!ids.isEmpty()) {
                Map<Long, BigDecimal> notas = avaliacaoRepository.findBySubmissaoIdIn(ids).stream()
                    .filter(av -> av.getNotaFinal() != null && av.getNotaFinal().getNota() != null)
                    .collect(Collectors.toMap(
                            av -> av.getSubmissao().getId(),
                            av -> av.getNotaFinal().getNota()
                    ));
                for (SubmissaoModel sub : ultimas) {
                    BigDecimal nota = notas.get(sub.getId());
                    if (nota != null && somaNotasPorEstudante.containsKey(sub.getEstudante().getId())) {
                        somaNotasPorEstudante.merge(sub.getEstudante().getId(), nota, BigDecimal::add);
                    }
                }   
            } 

        }
        List<PontuacaoEstudanteDto> pontuacao = turma.getEstudantes().stream()
            .map(est -> new PontuacaoEstudanteDto(
                est.getId(),
                est.getNome(),
                somaNotasPorEstudante.getOrDefault(est.getId(), BigDecimal.ZERO)
            ))
            .toList(); 
        return  RankingResponseDto.builder()
                    .referenciaId(turma.getId())
                    .titulo(turma.getNome())
                    .tipo("TURMA")
                    .classificacao(calcularPosicoesComEmpate(pontuacao))
                    .build(); 
    }
    /**
     * Verifica se o usuário solicitante possui permissão para vizualizar ranking da turma. 
     * Apenas o professor respónsavel pela turma ou estudantes nela matriculados têm acesso.
     * 
     * @param turma turma cujo o ranking está sendo consultado 
     * @param usuarioId identificador do usuário não tenha vínculo válido com a turma
     * @throws AcessoNegadoException caso o usuário solicitante não tenha vínculo válido com a turma 
     */
    private void validarPermissaoAcesso(TurmaModel turma, Long usuarioId) {
        boolean isProfessorResponsavel = turma.getProfessorResponsavel() != null 
                &&  turma.getProfessorResponsavel().getId().equals(usuarioId); 
        
        boolean isEstudanteMatriculado = turma.getEstudantes().stream()
                .anyMatch(e -> e.getId().equals(usuarioId));
        
        if (!isProfessorResponsavel && !isEstudanteMatriculado) {
            throw new AcessoNegadoException("Usuário não tem permissão para consultar o ranking desta turma."); 
            
        }
        
        
    }

    /**
     * Ordena as pontuações de forma descrescente e atribui as posições no ranking. 
     * Estudantes com pontuaçôes idênticas recebem a mesma posição,avançado a numeração
     * subsequente conforme a quentidade de empatados(ex.: 1,2,2,4). 
     * 
     * @param pontuacao lista de pontuações dos estudantes
     * @return lista ordenada de {@link ItemRanking} com posições calculadas
     */
    private List<ItemRankingDto> calcularPosicoesComEmpate(List<PontuacaoEstudanteDto> pontuacao) {
        List<PontuacaoEstudanteDto> ordenado = pontuacao.stream()
                                    .sorted(Comparator.comparing(PontuacaoEstudanteDto::getPontuacao).reversed()
                                    .thenComparing(PontuacaoEstudanteDto::getNome, String.CASE_INSENSITIVE_ORDER))
                                    .toList(); 
        List<ItemRankingDto> resultado = new ArrayList<>(); 
        int posicaoAtual = 1; 

        for(int i = 0 ; i <  ordenado.size(); i++){
            PontuacaoEstudanteDto item = ordenado.get(i); 
            if (i > 0 && item.getPontuacao().compareTo(ordenado.get(i -1).getPontuacao()) != 0) {
                posicaoAtual =  i + 1; 
                
            }
            resultado.add(ItemRankingDto.builder()
                      .posicao(posicaoAtual)
                      .estudanteId(item.getEstudanteId())
                      .estudanteNome(item.getNome())
                      .pontuacao(item.getPontuacao())
                      .build()); 
        }
        return  resultado; 
        
    }
}
