package br.com.psoft.arena.services.feedback;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import br.com.psoft.arena.dtos.feedback.FeedbackRequestDto;
import br.com.psoft.arena.dtos.feedback.FeedbackResponseDto;
import br.com.psoft.arena.exception.AcessoNegadoException;
import br.com.psoft.arena.exception.BusinessRuleException;
import br.com.psoft.arena.exception.ResourceNotFoundException;
import br.com.psoft.arena.models.atividade.AtividadeModel;
import br.com.psoft.arena.models.avaliacao.AvaliacaoModel;
import br.com.psoft.arena.models.avaliacao.NotaFinal;
import br.com.psoft.arena.models.estudante.EstudanteModel;
import br.com.psoft.arena.models.feedback.FeedbackModel;
import br.com.psoft.arena.models.feedback.PosicaoFeedback;
import br.com.psoft.arena.models.professor.ProfessorModel;
import br.com.psoft.arena.models.submissao.StatusSubmissao;
import br.com.psoft.arena.models.submissao.SubmissaoModel;
import br.com.psoft.arena.models.turma.TurmaModel;
import br.com.psoft.arena.repositories.atividade.AtividadeRepository;
import br.com.psoft.arena.repositories.avaliacao.AvaliacaoRepository;
import br.com.psoft.arena.repositories.estudante.EstudanteRepository;
import br.com.psoft.arena.repositories.feedback.FeedbackRepository;
import br.com.psoft.arena.repositories.professor.ProfessorRepository;
import br.com.psoft.arena.repositories.submissao.SubmissaoRepository;
import br.com.psoft.arena.repositories.turma.TurmaRepository;

@ExtendWith(MockitoExtension.class)
@DisplayName("FeedbackServiceImpl (US19)")
class FeedbackServiceImplTest {

    private static final long ESTUDANTE_ID = 1L;
    private static final long OUTRO_ESTUDANTE_ID = 2L;
    private static final long PROFESSOR_ID = 10L;
    private static final long OUTRO_PROFESSOR_ID = 20L;
    private static final long TURMA_ID = 100L;
    private static final long OUTRA_TURMA_ID = 101L;
    private static final long ATIVIDADE_ID = 1000L;
    private static final long OUTRA_ATIVIDADE_ID = 1001L;
    private static final long SUBMISSAO_ID = 500L;
    private static final long OUTRA_SUBMISSAO_ID = 501L;
    private static final long AVALIACAO_ID = 900L;
    private static final long OUTRA_AVALIACAO_ID = 901L;

    @Mock
    private FeedbackRepository feedbackRepository;

    @Mock
    private EstudanteRepository estudanteRepository;

    @Mock
    private ProfessorRepository professorRepository;

    @Mock
    private SubmissaoRepository submissaoRepository;

    @Mock
    private AvaliacaoRepository avaliacaoRepository;

    @Mock
    private AtividadeRepository atividadeRepository;

    @Mock
    private TurmaRepository turmaRepository;

    @InjectMocks
    private FeedbackServiceImpl feedbackService;

    private EstudanteModel carlos;
    private SubmissaoModel submissao;
    private AvaliacaoModel avaliacao;
    private AtividadeModel atividade;
    private TurmaModel turma;

    @BeforeEach
    void setUp() {
        carlos = comId(new EstudanteModel("Carlos", "2026001", "c@arena.psoft.ufcg.edu.br"), ESTUDANTE_ID);

        ProfessorModel professor = comId(new ProfessorModel("Prof."), PROFESSOR_ID);
        turma = comId(new TurmaModel("Turma", "T1", "2026.2", professor), TURMA_ID);

        atividade = comId(new AtividadeModel("Atividade", "Descrição", LocalDateTime.now().plusDays(1)), ATIVIDADE_ID);
        atividade.setTurma(turma);

        submissao = submissaoDe(carlos, StatusSubmissao.CONCLUIDA, SUBMISSAO_ID, ATIVIDADE_ID);
        avaliacao = comId(new AvaliacaoModel(
            submissao,
            new NotaFinal(new BigDecimal("8.5"), "Evidências", "Justificativa")
        ), AVALIACAO_ID);

        // Cenário padrão: Carlos pertence à turma da atividade avaliada (cenário
        // feliz da US19). O envio também exige o vínculo com a turma, verificado
        // em garantirVinculoComATurma; os testes que exercitam essa regra
        // sobrescrevem o stub abaixo.
        //
        // O stub é leniente porque só o envio consulta a atividade: as consultas
        // (GETs) não passam por garantirVinculoComATurma e, com o modo estrito
        // padrão do MockitoExtension, o stub seria acusado de desnecessário.
        turma.adicionarEstudante(carlos);
        lenient().when(atividadeRepository.findById(ATIVIDADE_ID)).thenReturn(Optional.of(atividade));
    }

    @Nested
    @DisplayName("enviar")
    class Enviar {

        @Test
        @DisplayName("registra o feedback de uma avaliação concluída")
        void registraFeedback() {
            when(estudanteRepository.findById(ESTUDANTE_ID)).thenReturn(Optional.of(carlos));
            when(submissaoRepository.findById(SUBMISSAO_ID)).thenReturn(Optional.of(submissao));
            when(avaliacaoRepository.findBySubmissaoId(SUBMISSAO_ID)).thenReturn(Optional.of(avaliacao));
            when(feedbackRepository.save(any(FeedbackModel.class))).thenAnswer(invocacao -> {
                FeedbackModel feedback = invocacao.getArgument(0);
                ReflectionTestUtils.setField(feedback, "id", 77L);
                return feedback;
            });

            FeedbackResponseDto resposta = feedbackService.enviar(
                ESTUDANTE_ID,
                SUBMISSAO_ID,
                request(PosicaoFeedback.DISCORDO, "  A nota ignorou os testes. ")
            );

            assertThat(resposta.id()).isEqualTo(77L);
            assertThat(resposta.posicao()).isEqualTo(PosicaoFeedback.DISCORDO);
            assertThat(resposta.descricaoPosicao()).isEqualTo("Discordo");
            assertThat(resposta.comentario()).isEqualTo("A nota ignorou os testes.");
            assertThat(resposta.avaliacaoId()).isEqualTo(AVALIACAO_ID);
            assertThat(resposta.submissaoId()).isEqualTo(SUBMISSAO_ID);
            assertThat(resposta.estudanteId()).isEqualTo(ESTUDANTE_ID);
            assertThat(resposta.estudanteNome()).isEqualTo("Carlos");
            assertThat(resposta.estudanteMatricula()).isEqualTo("2026001");
            assertThat(resposta.maisRecente()).isTrue();
        }

        @Test
        @DisplayName("persiste o feedback com o autor, a avaliação, a indicação e o comentário informados")
        void persisteFeedbackComOsDadosDoRequest() {
            when(estudanteRepository.findById(ESTUDANTE_ID)).thenReturn(Optional.of(carlos));
            when(submissaoRepository.findById(SUBMISSAO_ID)).thenReturn(Optional.of(submissao));
            when(avaliacaoRepository.findBySubmissaoId(SUBMISSAO_ID)).thenReturn(Optional.of(avaliacao));
            when(feedbackRepository.save(any(FeedbackModel.class))).thenAnswer(invocacao -> invocacao.getArgument(0));

            feedbackService.enviar(
                ESTUDANTE_ID,
                SUBMISSAO_ID,
                request(PosicaoFeedback.CONCORDO, "Comentário")
            );

            ArgumentCaptor<FeedbackModel> captor = ArgumentCaptor.forClass(FeedbackModel.class);
            verify(feedbackRepository).save(captor.capture());
            FeedbackModel persistido = captor.getValue();

            assertThat(persistido.getAvaliacao()).isSameAs(avaliacao);
            assertThat(persistido.getEstudante()).isSameAs(carlos);
            assertThat(persistido.getPosicao()).isEqualTo(PosicaoFeedback.CONCORDO);
            assertThat(persistido.getComentario()).isEqualTo("Comentário");
            assertThat(persistido.getDataHoraEnvio()).isNotNull();
            // A avaliação foi buscada pela submissão informada.
            verify(avaliacaoRepository).findBySubmissaoId(SUBMISSAO_ID);
        }

        @Test
        @DisplayName("rejeita feedback quando a avaliação não foi concluída")
        void rejeitaAvaliacaoNaoConcluida() {
            SubmissaoModel emProcessamento = submissaoDe(carlos, StatusSubmissao.PROCESSANDO, SUBMISSAO_ID, ATIVIDADE_ID);
            AvaliacaoModel avaliacaoEmCurso = new AvaliacaoModel(
                emProcessamento,
                new NotaFinal(new BigDecimal("8.5"), "Evidências", "Justificativa")
            );

            when(estudanteRepository.findById(ESTUDANTE_ID)).thenReturn(Optional.of(carlos));
            when(submissaoRepository.findById(SUBMISSAO_ID)).thenReturn(Optional.of(emProcessamento));
            when(avaliacaoRepository.findBySubmissaoId(SUBMISSAO_ID)).thenReturn(Optional.of(avaliacaoEmCurso));

            BusinessRuleException erro = assertThrows(BusinessRuleException.class, () -> feedbackService.enviar(
                ESTUDANTE_ID, SUBMISSAO_ID, request(PosicaoFeedback.CONCORDO, "Ok")
            ));

            assertThat(erro.getMessage()).isEqualTo(FeedbackModel.MENSAGEM_AVALIACAO_NAO_CONCLUIDA);
            verify(feedbackRepository, never()).save(any());
        }

        @Test
        @DisplayName("rejeita feedback quando não há avaliação para a submissão, com a mesma mensagem")
        void rejeitaSemAvaliacao() {
            when(estudanteRepository.findById(ESTUDANTE_ID)).thenReturn(Optional.of(carlos));
            when(submissaoRepository.findById(SUBMISSAO_ID)).thenReturn(Optional.of(submissao));
            when(avaliacaoRepository.findBySubmissaoId(SUBMISSAO_ID)).thenReturn(Optional.empty());

            BusinessRuleException erro = assertThrows(BusinessRuleException.class, () -> feedbackService.enviar(
                ESTUDANTE_ID, SUBMISSAO_ID, request(PosicaoFeedback.CONCORDO, "Ok")
            ));

            assertThat(erro.getMessage()).isEqualTo(FeedbackModel.MENSAGEM_AVALIACAO_NAO_CONCLUIDA);
            verify(feedbackRepository, never()).save(any());
        }

        @Test
        @DisplayName("permite feedback de estudante removido da turma quando ele é autor da submissão (US5/US19)")
        void permiteEstudanteRemovidoDaTurmaQuandoAutorDaSubmissao() {
            turma.removerEstudante(carlos);

            when(estudanteRepository.findById(ESTUDANTE_ID)).thenReturn(Optional.of(carlos));
            when(submissaoRepository.findById(SUBMISSAO_ID)).thenReturn(Optional.of(submissao));
            when(avaliacaoRepository.findBySubmissaoId(SUBMISSAO_ID)).thenReturn(Optional.of(avaliacao));
            when(feedbackRepository.save(any(FeedbackModel.class))).thenAnswer(invocacao -> {
                FeedbackModel feedback = invocacao.getArgument(0);
                ReflectionTestUtils.setField(feedback, "id", 88L);
                return feedback;
            });

            FeedbackResponseDto resposta = feedbackService.enviar(
                ESTUDANTE_ID, SUBMISSAO_ID, request(PosicaoFeedback.DISCORDO, "Removido da turma, mas autor")
            );

            assertThat(resposta.id()).isEqualTo(88L);
            assertThat(resposta.estudanteId()).isEqualTo(ESTUDANTE_ID);
            assertThat(resposta.submissaoId()).isEqualTo(SUBMISSAO_ID);
            verify(feedbackRepository).save(any(FeedbackModel.class));
        }


        @Test
        @DisplayName("rejeita envio para submissão de outro estudante")
        void rejeitaSubmissaoDeOutroEstudante() {
            when(estudanteRepository.findById(OUTRO_ESTUDANTE_ID))
                .thenReturn(Optional.of(new EstudanteModel("Maria", "2026002", "m@arena.psoft.ufcg.edu.br")));
            when(submissaoRepository.findById(SUBMISSAO_ID)).thenReturn(Optional.of(submissao));

            AcessoNegadoException erro = assertThrows(AcessoNegadoException.class, () -> feedbackService.enviar(
                OUTRO_ESTUDANTE_ID, SUBMISSAO_ID, request(PosicaoFeedback.CONCORDO, "Ok")
            ));

            assertThat(erro.getMessage())
                .isEqualTo("O estudante " + OUTRO_ESTUDANTE_ID + " não é autor da submissão " + SUBMISSAO_ID + ".");
            verify(feedbackRepository, never()).save(any());
        }

        @Test
        @DisplayName("rejeita envio para submissão que não pertence a nenhum estudante")
        void rejeitaSubmissaoSemAutor() {
            SubmissaoModel orfa = submissaoDe(carlos, StatusSubmissao.CONCLUIDA, SUBMISSAO_ID, ATIVIDADE_ID);
            ReflectionTestUtils.setField(orfa, "estudante", null);

            when(estudanteRepository.findById(ESTUDANTE_ID)).thenReturn(Optional.of(carlos));
            when(submissaoRepository.findById(SUBMISSAO_ID)).thenReturn(Optional.of(orfa));

            assertThrows(AcessoNegadoException.class, () -> feedbackService.enviar(
                ESTUDANTE_ID, SUBMISSAO_ID, request(PosicaoFeedback.CONCORDO, "Ok")
            ));
        }

        @Test
        @DisplayName("o modelo rejeita comentário em branco que passasse pela validação do DTO")
        void rejeitaComentarioEmBrancoNoModelo() {
            when(estudanteRepository.findById(ESTUDANTE_ID)).thenReturn(Optional.of(carlos));
            when(submissaoRepository.findById(SUBMISSAO_ID)).thenReturn(Optional.of(submissao));
            when(avaliacaoRepository.findBySubmissaoId(SUBMISSAO_ID)).thenReturn(Optional.of(avaliacao));

            IllegalArgumentException erro = assertThrows(IllegalArgumentException.class, () -> feedbackService.enviar(
                ESTUDANTE_ID, SUBMISSAO_ID, request(PosicaoFeedback.CONCORDO, "   ")
            ));

            assertThat(erro.getMessage()).isEqualTo("O comentário é obrigatório.");
            verify(feedbackRepository, never()).save(any());
        }

        @Test
        @DisplayName("o modelo rejeita comentário ausente que passasse pela validação do DTO")
        void rejeitaComentarioAusenteNoModelo() {
            when(estudanteRepository.findById(ESTUDANTE_ID)).thenReturn(Optional.of(carlos));
            when(submissaoRepository.findById(SUBMISSAO_ID)).thenReturn(Optional.of(submissao));
            when(avaliacaoRepository.findBySubmissaoId(SUBMISSAO_ID)).thenReturn(Optional.of(avaliacao));

            assertThrows(IllegalArgumentException.class, () -> feedbackService.enviar(
                ESTUDANTE_ID, SUBMISSAO_ID, request(PosicaoFeedback.DISCORDO, null)
            ));

            verify(feedbackRepository, never()).save(any());
        }

        @Test
        @DisplayName("o modelo rejeita posição ausente que passasse pela validação do DTO")
        void rejeitaPosicaoAusente() {
            when(estudanteRepository.findById(ESTUDANTE_ID)).thenReturn(Optional.of(carlos));
            when(submissaoRepository.findById(SUBMISSAO_ID)).thenReturn(Optional.of(submissao));
            when(avaliacaoRepository.findBySubmissaoId(SUBMISSAO_ID)).thenReturn(Optional.of(avaliacao));

            IllegalArgumentException erro = assertThrows(IllegalArgumentException.class, () -> feedbackService.enviar(
                ESTUDANTE_ID, SUBMISSAO_ID, request(null, "Ok")
            ));

            assertThat(erro.getMessage())
                .isEqualTo("A indicação de concordância ou discordância é obrigatória.");
            verify(feedbackRepository, never()).save(any());
        }

        @Test
        @DisplayName("retorna 404 quando o estudante não existe")
        void estudanteInexistente() {
            when(estudanteRepository.findById(ESTUDANTE_ID)).thenReturn(Optional.empty());

            assertThrows(ResourceNotFoundException.class, () -> feedbackService.enviar(
                ESTUDANTE_ID, SUBMISSAO_ID, request(PosicaoFeedback.CONCORDO, "Ok")
            ));

            verify(submissaoRepository, never()).findById(anyLong());
        }

        @Test
        @DisplayName("retorna 404 quando a submissão não existe")
        void submissaoInexistente() {
            when(estudanteRepository.findById(ESTUDANTE_ID)).thenReturn(Optional.of(carlos));
            when(submissaoRepository.findById(SUBMISSAO_ID)).thenReturn(Optional.empty());

            ResourceNotFoundException erro = assertThrows(ResourceNotFoundException.class, () -> feedbackService.enviar(
                ESTUDANTE_ID, SUBMISSAO_ID, request(PosicaoFeedback.CONCORDO, "Ok")
            ));

            assertThat(erro.getMessage()).isEqualTo("Submissão não encontrado com id " + SUBMISSAO_ID);
        }
    }

    @ParameterizedTest
    @EnumSource(PosicaoFeedback.class)
    @DisplayName("aceita as duas indicações de posição")
    void aceitaAmbasAsPosicoes(PosicaoFeedback posicao) {
        when(estudanteRepository.findById(ESTUDANTE_ID)).thenReturn(Optional.of(carlos));
        when(submissaoRepository.findById(SUBMISSAO_ID)).thenReturn(Optional.of(submissao));
        when(avaliacaoRepository.findBySubmissaoId(SUBMISSAO_ID)).thenReturn(Optional.of(avaliacao));
        when(feedbackRepository.save(any(FeedbackModel.class))).thenAnswer(invocacao -> invocacao.getArgument(0));

        FeedbackResponseDto resposta = feedbackService.enviar(
            ESTUDANTE_ID, SUBMISSAO_ID, request(posicao, "Comentário")
        );

        assertThat(resposta.posicao()).isEqualTo(posicao);
        assertThat(resposta.descricaoPosicao()).isEqualTo(posicao.getDescricao());
    }

    @Nested
    @DisplayName("consultarDoEstudante")
    class ConsultarDoEstudante {

        @Test
        @DisplayName("marca apenas o último feedback de cada avaliação como mais recente")
        void marcaMaisRecentePorAvaliacao() {
            when(estudanteRepository.findById(ESTUDANTE_ID)).thenReturn(Optional.of(carlos));

            FeedbackModel primeiro = comId(feedbackEm(avaliacao, "Primeiro", 1), 1L);
            FeedbackModel segundo = comId(feedbackEm(avaliacao, "Segundo", 2), 2L);

            when(feedbackRepository.listarDoEstudante(ESTUDANTE_ID, null, null))
                .thenReturn(List.of(primeiro, segundo));

            List<FeedbackResponseDto> resposta = feedbackService.consultarDoEstudante(
                ESTUDANTE_ID, null, null
            );

            assertThat(resposta).extracting(FeedbackResponseDto::comentario)
                .containsExactly("Primeiro", "Segundo");
            assertThat(resposta).extracting(FeedbackResponseDto::maisRecente)
                .containsExactly(false, true);
        }

        @Test
        @DisplayName("calcula o mais recente por avaliação, sem deixar feedbacks de outras avaliações interferirem")
        void marcaMaisRecenteSeparadamentePorAvaliacao() {
            SubmissaoModel outraSubmissao =
                submissaoDe(carlos, StatusSubmissao.CONCLUIDA, OUTRA_SUBMISSAO_ID, ATIVIDADE_ID);
            AvaliacaoModel outraAvaliacao = comId(new AvaliacaoModel(
                outraSubmissao,
                new NotaFinal(new BigDecimal("7.0"), "Evidências", "Justificativa")
            ), OUTRA_AVALIACAO_ID);

            FeedbackModel daAvaliacao1 = comId(feedbackEm(avaliacao, "Avaliação 1", 1), 10L);
            FeedbackModel daAvaliacao2 = comId(feedbackEm(outraAvaliacao, "Avaliação 2", 2), 20L);

            when(estudanteRepository.findById(ESTUDANTE_ID)).thenReturn(Optional.of(carlos));
            when(feedbackRepository.listarDoEstudante(ESTUDANTE_ID, null, null))
                .thenReturn(List.of(daAvaliacao1, daAvaliacao2));

            List<FeedbackResponseDto> resposta = feedbackService.consultarDoEstudante(
                ESTUDANTE_ID, null, null
            );

            assertThat(resposta).extracting(FeedbackResponseDto::avaliacaoId)
                .containsExactly(AVALIACAO_ID, OUTRA_AVALIACAO_ID);
            assertThat(resposta).extracting(FeedbackResponseDto::maisRecente)
                .containsExactly(true, true);
        }

        @Test
        @DisplayName("um único feedback é o mais recente da sua avaliação")
        void unicoFeedbackEhMaisRecente() {
            when(estudanteRepository.findById(ESTUDANTE_ID)).thenReturn(Optional.of(carlos));
            when(feedbackRepository.listarDoEstudante(ESTUDANTE_ID, ATIVIDADE_ID, SUBMISSAO_ID))
                .thenReturn(List.of(comId(feedbackEm(avaliacao, "Único", 1), 5L)));

            List<FeedbackResponseDto> resposta = feedbackService.consultarDoEstudante(
                ESTUDANTE_ID, ATIVIDADE_ID, SUBMISSAO_ID
            );

            assertThat(resposta).singleElement()
                .satisfies(feedback -> assertThat(feedback.maisRecente()).isTrue());
        }

        @Test
        @DisplayName("repassa os filtros de atividade e submissão para o repositório")
        void repassaFiltros() {
            when(estudanteRepository.findById(ESTUDANTE_ID)).thenReturn(Optional.of(carlos));
            when(feedbackRepository.listarDoEstudante(ESTUDANTE_ID, ATIVIDADE_ID, SUBMISSAO_ID))
                .thenReturn(List.of());

            assertThat(feedbackService.consultarDoEstudante(ESTUDANTE_ID, ATIVIDADE_ID, SUBMISSAO_ID)).isEmpty();
        }

        @Test
        @DisplayName("retorna 404 quando o estudante não existe")
        void estudanteInexistente() {
            when(estudanteRepository.findById(ESTUDANTE_ID)).thenReturn(Optional.empty());

            assertThrows(ResourceNotFoundException.class, () -> feedbackService.consultarDoEstudante(
                ESTUDANTE_ID, null, null
            ));

            verify(feedbackRepository, never()).listarDoEstudante(anyLong(), any(), any());
        }

        @Test
        @DisplayName("permite consultar o próprio histórico mesmo após remoção da turma")
        void permiteConsultaHistoricaAposRemocaoDaTurma() {
            turma.removerEstudante(carlos);
            FeedbackModel feedback = comId(feedbackEm(avaliacao, "Histórico preservado", 1), 70L);

            when(estudanteRepository.findById(ESTUDANTE_ID)).thenReturn(Optional.of(carlos));
            when(feedbackRepository.listarDoEstudante(ESTUDANTE_ID, null, null))
                .thenReturn(List.of(feedback));

            List<FeedbackResponseDto> resposta = feedbackService.consultarDoEstudante(
                ESTUDANTE_ID, null, null
            );

            assertThat(resposta).singleElement()
                .satisfies(dto -> {
                    assertThat(dto.id()).isEqualTo(70L);
                    assertThat(dto.estudanteId()).isEqualTo(ESTUDANTE_ID);
                    assertThat(dto.maisRecente()).isTrue();
                });
        }
    }

    @Nested
    @DisplayName("consultarDoEstudantePorSubmissao")
    class ConsultarPorSubmissao {

        @Test
        @DisplayName("lista o histórico da própria submissão em ordem, com o mais recente indicado")
        void listaHistoricoDaPropriaSubmissao() {
            FeedbackModel primeiro = comId(feedbackEm(avaliacao, "Primeiro", 1), 1L);
            FeedbackModel segundo = comId(feedbackEm(avaliacao, "Segundo", 2), 2L);

            when(estudanteRepository.findById(ESTUDANTE_ID)).thenReturn(Optional.of(carlos));
            when(submissaoRepository.findById(SUBMISSAO_ID)).thenReturn(Optional.of(submissao));
            when(feedbackRepository.listarDoEstudantePorSubmissao(ESTUDANTE_ID, SUBMISSAO_ID))
                .thenReturn(List.of(primeiro, segundo));

            List<FeedbackResponseDto> resposta = feedbackService.consultarDoEstudantePorSubmissao(
                ESTUDANTE_ID, SUBMISSAO_ID
            );

            assertThat(resposta).extracting(FeedbackResponseDto::id).containsExactly(1L, 2L);
            assertThat(resposta).extracting(FeedbackResponseDto::maisRecente).containsExactly(false, true);
        }

        @Test
        @DisplayName("rejeita consulta de submissão de outro estudante")
        void rejeitaOutroEstudante() {
            when(estudanteRepository.findById(OUTRO_ESTUDANTE_ID)).thenReturn(Optional.of(carlos));
            when(submissaoRepository.findById(SUBMISSAO_ID)).thenReturn(Optional.of(submissao));

            assertThrows(AcessoNegadoException.class, () -> feedbackService
                .consultarDoEstudantePorSubmissao(OUTRO_ESTUDANTE_ID, SUBMISSAO_ID));

            verify(feedbackRepository, never()).listarDoEstudantePorSubmissao(anyLong(), anyLong());
        }

        @Test
        @DisplayName("retorna 404 para submissão inexistente")
        void submissaoInexistente() {
            when(estudanteRepository.findById(ESTUDANTE_ID)).thenReturn(Optional.of(carlos));
            when(submissaoRepository.findById(SUBMISSAO_ID)).thenReturn(Optional.empty());

            assertThrows(ResourceNotFoundException.class, () -> feedbackService
                .consultarDoEstudantePorSubmissao(ESTUDANTE_ID, SUBMISSAO_ID));
        }
    }

    @Nested
    @DisplayName("consultarDoEstudantePorId")
    class ConsultarPorId {

        @Test
        @DisplayName("retorna o feedback do próprio estudante")
        void retornaFeedbackDoProprioEstudante() {
            FeedbackModel doEstudante = comId(feedbackEm(avaliacao, "Meu feedback", 1), 15L);

            when(estudanteRepository.findById(ESTUDANTE_ID)).thenReturn(Optional.of(carlos));
            when(feedbackRepository.buscarComDetalhes(15L)).thenReturn(Optional.of(doEstudante));

            FeedbackResponseDto resposta = feedbackService.consultarDoEstudantePorId(ESTUDANTE_ID, 15L);

            assertThat(resposta.id()).isEqualTo(15L);
            assertThat(resposta.comentario()).isEqualTo("Meu feedback");
            assertThat(resposta.maisRecente()).isTrue();
        }

        @Test
        @DisplayName("não expõe feedback de outro estudante: 404 com a mensagem esperada")
        void naoExpoeFeedbackDeOutroEstudante() {
            EstudanteModel maria = comId(
                new EstudanteModel("Maria", "2026002", "m@arena.psoft.ufcg.edu.br"),
                OUTRO_ESTUDANTE_ID
            );
            FeedbackModel daMaria = comId(feedbackDe(avaliacao, maria, "Da Maria", 1), 15L);

            when(estudanteRepository.findById(ESTUDANTE_ID)).thenReturn(Optional.of(carlos));
            when(feedbackRepository.buscarComDetalhes(15L)).thenReturn(Optional.of(daMaria));

            ResourceNotFoundException erro = assertThrows(ResourceNotFoundException.class, () ->
                feedbackService.consultarDoEstudantePorId(ESTUDANTE_ID, 15L));

            assertThat(erro.getMessage())
                .isEqualTo("Feedback não encontrado para o estudante " + ESTUDANTE_ID + ": 15");
        }

        @Test
        @DisplayName("retorna 404 para feedback inexistente")
        void feedbackInexistente() {
            when(estudanteRepository.findById(ESTUDANTE_ID)).thenReturn(Optional.of(carlos));
            when(feedbackRepository.buscarComDetalhes(15L)).thenReturn(Optional.empty());

            assertThrows(ResourceNotFoundException.class, () ->
                feedbackService.consultarDoEstudantePorId(ESTUDANTE_ID, 15L));
        }

        @Test
        @DisplayName("retorna 404 quando o estudante não existe")
        void estudanteInexistente() {
            when(estudanteRepository.findById(ESTUDANTE_ID)).thenReturn(Optional.empty());

            assertThrows(ResourceNotFoundException.class, () ->
                feedbackService.consultarDoEstudantePorId(ESTUDANTE_ID, 15L));

            verify(feedbackRepository, never()).buscarComDetalhes(anyLong());
        }

        @Test
        @DisplayName("marca maisRecente de forma consistente no detalhe e na listagem histórica")
        void maisRecenteConsistenteEntreDetalheELista() {
            FeedbackModel primeiro = comId(feedbackEm(avaliacao, "Primeiro", 1), 10L);
            FeedbackModel segundo = comId(feedbackEm(avaliacao, "Segundo", 1), 11L);
            FeedbackModel terceiro = comId(feedbackEm(avaliacao, "Terceiro", 0), 12L);

            when(estudanteRepository.findById(ESTUDANTE_ID)).thenReturn(Optional.of(carlos));
            when(feedbackRepository.buscarComDetalhes(10L)).thenReturn(Optional.of(primeiro));
            when(feedbackRepository.buscarComDetalhes(12L)).thenReturn(Optional.of(terceiro));
            when(feedbackRepository.findTopByAvaliacaoIdOrderByDataHoraEnvioDescIdDesc(AVALIACAO_ID))
                .thenReturn(Optional.of(terceiro));
            when(feedbackRepository.listarDoEstudante(ESTUDANTE_ID, null, null))
                .thenReturn(List.of(primeiro, segundo, terceiro));

            FeedbackResponseDto detalhePrimeiro = feedbackService.consultarDoEstudantePorId(ESTUDANTE_ID, 10L);
            FeedbackResponseDto detalheTerceiro = feedbackService.consultarDoEstudantePorId(ESTUDANTE_ID, 12L);
            List<FeedbackResponseDto> historico = feedbackService.consultarDoEstudante(ESTUDANTE_ID, null, null);

            assertThat(detalhePrimeiro.maisRecente()).isFalse();
            assertThat(detalheTerceiro.maisRecente()).isTrue();
            assertThat(historico).extracting(FeedbackResponseDto::id, FeedbackResponseDto::maisRecente)
                .containsExactly(
                    org.assertj.core.groups.Tuple.tuple(10L, false),
                    org.assertj.core.groups.Tuple.tuple(11L, false),
                    org.assertj.core.groups.Tuple.tuple(12L, true)
                );
        }
    }

    @Nested
    @DisplayName("consultarDoProfessor")
    class ConsultarDoProfessor {

        @BeforeEach
        void setUp() {
            when(professorRepository.findById(PROFESSOR_ID))
                .thenReturn(Optional.of(comId(new ProfessorModel("Prof."), PROFESSOR_ID)));
        }

        @Test
        @DisplayName("consulta apenas as turmas do professor")
        void consultaTurmasDoProfessor() {
            when(turmaRepository.findByProfessorResponsavelId(PROFESSOR_ID)).thenReturn(List.of(turma));
            when(feedbackRepository.listarDasTurmas(List.of(TURMA_ID), null, null))
                .thenReturn(List.of(comId(feedbackEm(avaliacao, "Ok", 1), 1L)));

            List<FeedbackResponseDto> resposta = feedbackService.consultarDoProfessor(
                PROFESSOR_ID, null, null
            );

            assertThat(resposta).hasSize(1);
            assertThat(resposta.get(0).estudanteId()).isEqualTo(ESTUDANTE_ID);
        }

        @Test
        @DisplayName("professor responsável por mais de uma turma vê os feedbacks de todas elas")
        void duasTurmasVejaOsFeedbacksDasDuas() {
            ProfessorModel professor = comId(new ProfessorModel("Prof."), PROFESSOR_ID);
            TurmaModel segundaTurma =
                comId(new TurmaModel("Turma 2", "T2", "2026.2", professor), OUTRA_TURMA_ID);
            SubmissaoModel outraSubmissao =
                submissaoDe(carlos, StatusSubmissao.CONCLUIDA, OUTRA_SUBMISSAO_ID, OUTRA_ATIVIDADE_ID);
            AvaliacaoModel outraAvaliacao = comId(new AvaliacaoModel(
                outraSubmissao,
                new NotaFinal(new BigDecimal("7.0"), "Evidências", "Justificativa")
            ), OUTRA_AVALIACAO_ID);

            FeedbackModel daPrimeira = comId(feedbackEm(avaliacao, "Turma 1", 1), 1L);
            FeedbackModel daSegunda = comId(feedbackEm(outraAvaliacao, "Turma 2", 2), 2L);

            when(turmaRepository.findByProfessorResponsavelId(PROFESSOR_ID))
                .thenReturn(List.of(turma, segundaTurma));
            when(feedbackRepository.listarDasTurmas(List.of(TURMA_ID, OUTRA_TURMA_ID), null, null))
                .thenReturn(List.of(daPrimeira, daSegunda));

            List<FeedbackResponseDto> resposta = feedbackService.consultarDoProfessor(
                PROFESSOR_ID, null, null
            );

            assertThat(resposta).extracting(FeedbackResponseDto::comentario)
                .containsExactly("Turma 1", "Turma 2");
        }

        @Test
        @DisplayName("retorna lista vazia quando o professor não possui turmas, sem consultar feedbacks")
        void semTurmas() {
            when(turmaRepository.findByProfessorResponsavelId(PROFESSOR_ID)).thenReturn(List.of());

            assertThat(feedbackService.consultarDoProfessor(PROFESSOR_ID, null, null)).isEmpty();
            verify(feedbackRepository, never()).listarDasTurmas(any(), any(), any());
        }

        @Test
        @DisplayName("aceita filtro por atividade quando a turma da atividade é do professor")
        void aceitaFiltroPorAtividadeDaPropriaTurma() {
            when(turmaRepository.findByProfessorResponsavelId(PROFESSOR_ID)).thenReturn(List.of(turma));
            when(atividadeRepository.findById(ATIVIDADE_ID)).thenReturn(Optional.of(atividade));
            when(feedbackRepository.listarDasTurmas(List.of(TURMA_ID), ATIVIDADE_ID, null))
                .thenReturn(List.of(comId(feedbackEm(avaliacao, "Da atividade", 1), 1L)));

            assertThat(feedbackService.consultarDoProfessor(PROFESSOR_ID, ATIVIDADE_ID, null))
                .singleElement()
                .satisfies(feedback -> assertThat(feedback.comentario()).isEqualTo("Da atividade"));
        }

        @Test
        @DisplayName("rejeita filtro por atividade de turma de outro professor")
        void rejeitaAtividadeDeOutraTurma() {
            ProfessorModel outro = comId(new ProfessorModel("Outro"), OUTRO_PROFESSOR_ID);
            TurmaModel turmaAlheia = comId(
                new TurmaModel("Alheia", "T2", "2026.2", outro), OUTRA_TURMA_ID
            );
            AtividadeModel atividadeAlheia = new AtividadeModel(
                "Alheia", "Descrição", LocalDateTime.now().plusDays(1)
            );
            atividadeAlheia.setTurma(turmaAlheia);

            when(turmaRepository.findByProfessorResponsavelId(PROFESSOR_ID)).thenReturn(List.of(turma));
            when(atividadeRepository.findById(ATIVIDADE_ID)).thenReturn(Optional.of(atividadeAlheia));

            AcessoNegadoException erro = assertThrows(AcessoNegadoException.class, () -> feedbackService
                .consultarDoProfessor(PROFESSOR_ID, ATIVIDADE_ID, null));

            assertThat(erro.getMessage()).isEqualTo(
                "O professor " + PROFESSOR_ID + " não é responsável pela turma da atividade " + ATIVIDADE_ID + "."
            );
            verify(feedbackRepository, never()).listarDasTurmas(any(), any(), any());
        }

        @Test
        @DisplayName("retorna 404 para atividade inexistente no filtro")
        void atividadeInexistente() {
            when(turmaRepository.findByProfessorResponsavelId(PROFESSOR_ID)).thenReturn(List.of(turma));
            when(atividadeRepository.findById(ATIVIDADE_ID)).thenReturn(Optional.empty());

            assertThrows(ResourceNotFoundException.class, () ->
                feedbackService.consultarDoProfessor(PROFESSOR_ID, ATIVIDADE_ID, null));
        }

        @Test
        @DisplayName("aceita filtro por submissão da própria turma")
        void aceitaFiltroPorSubmissaoDaPropriaTurma() {
            when(turmaRepository.findByProfessorResponsavelId(PROFESSOR_ID)).thenReturn(List.of(turma));
            when(submissaoRepository.findById(SUBMISSAO_ID)).thenReturn(Optional.of(submissao));
            when(atividadeRepository.findById(ATIVIDADE_ID)).thenReturn(Optional.of(atividade));
            when(feedbackRepository.listarDasTurmas(List.of(TURMA_ID), null, SUBMISSAO_ID))
                .thenReturn(List.of());

            assertThat(feedbackService.consultarDoProfessor(PROFESSOR_ID, null, SUBMISSAO_ID)).isEmpty();
        }

        @Test
        @DisplayName("rejeita filtro por submissão de turma de outro professor")
        void rejeitaSubmissaoDeOutraTurma() {
            ProfessorModel outro = comId(new ProfessorModel("Outro"), OUTRO_PROFESSOR_ID);
            TurmaModel turmaAlheia =
                comId(new TurmaModel("Alheia", "T2", "2026.2", outro), OUTRA_TURMA_ID);
            AtividadeModel atividadeAlheia = comId(new AtividadeModel(
                "Alheia", "Descrição", LocalDateTime.now().plusDays(1)
            ), ATIVIDADE_ID);
            atividadeAlheia.setTurma(turmaAlheia);

            when(turmaRepository.findByProfessorResponsavelId(PROFESSOR_ID)).thenReturn(List.of(turma));
            when(submissaoRepository.findById(SUBMISSAO_ID)).thenReturn(Optional.of(submissao));
            when(atividadeRepository.findById(ATIVIDADE_ID)).thenReturn(Optional.of(atividadeAlheia));

            AcessoNegadoException erro = assertThrows(AcessoNegadoException.class, () -> feedbackService
                .consultarDoProfessor(PROFESSOR_ID, null, SUBMISSAO_ID));

            assertThat(erro.getMessage()).isEqualTo(
                "O professor " + PROFESSOR_ID + " não é responsável pela turma da atividade " + ATIVIDADE_ID + "."
            );
        }

        @Test
        @DisplayName("retorna 404 quando a submissão filtrada não existe")
        void submissaoInexistente() {
            when(turmaRepository.findByProfessorResponsavelId(PROFESSOR_ID)).thenReturn(List.of(turma));
            when(submissaoRepository.findById(SUBMISSAO_ID)).thenReturn(Optional.empty());

            assertThrows(ResourceNotFoundException.class, () ->
                feedbackService.consultarDoProfessor(PROFESSOR_ID, null, SUBMISSAO_ID));
        }

        @Test
        @DisplayName("retorna 404 quando a atividade da submissão filtrada não existe")
        void atividadeDaSubmissaoInexistente() {
            when(turmaRepository.findByProfessorResponsavelId(PROFESSOR_ID)).thenReturn(List.of(turma));
            when(submissaoRepository.findById(SUBMISSAO_ID)).thenReturn(Optional.of(submissao));
            when(atividadeRepository.findById(ATIVIDADE_ID)).thenReturn(Optional.empty());

            ResourceNotFoundException erro = assertThrows(ResourceNotFoundException.class, () ->
                feedbackService.consultarDoProfessor(PROFESSOR_ID, null, SUBMISSAO_ID));

            assertThat(erro.getMessage()).isEqualTo("Atividade não encontrado com id " + ATIVIDADE_ID);
            verify(feedbackRepository, never()).listarDasTurmas(any(), any(), any());
        }

        @Test
        @DisplayName("retorna 404 quando a submissão filtrada não pertence à atividade filtrada")
        void submissaoDeOutraAtividade() {
            when(turmaRepository.findByProfessorResponsavelId(PROFESSOR_ID)).thenReturn(List.of(turma));
            when(atividadeRepository.findById(OUTRA_ATIVIDADE_ID)).thenReturn(Optional.of(atividade));
            when(submissaoRepository.findById(SUBMISSAO_ID)).thenReturn(Optional.of(submissao));

            ResourceNotFoundException erro = assertThrows(ResourceNotFoundException.class, () ->
                feedbackService.consultarDoProfessor(PROFESSOR_ID, OUTRA_ATIVIDADE_ID, SUBMISSAO_ID));

            assertThat(erro.getMessage())
                .isEqualTo("Submissão não encontrada na atividade " + OUTRA_ATIVIDADE_ID + ": " + SUBMISSAO_ID);
            verify(feedbackRepository, never()).listarDasTurmas(any(), any(), any());
        }

        @Test
        @DisplayName("retorna 404 para professor inexistente")
        void professorInexistente() {
            when(professorRepository.findById(PROFESSOR_ID)).thenReturn(Optional.empty());

            assertThrows(ResourceNotFoundException.class, () -> feedbackService.consultarDoProfessor(
                PROFESSOR_ID, null, null
            ));

            verify(turmaRepository, never()).findByProfessorResponsavelId(anyLong());
        }
    }

    private FeedbackRequestDto request(PosicaoFeedback posicao, String comentario) {
        FeedbackRequestDto request = new FeedbackRequestDto();
        request.setPosicao(posicao);
        request.setComentario(comentario);

        return request;
    }

    private SubmissaoModel submissaoDe(
        EstudanteModel estudante,
        StatusSubmissao status,
        long id,
        long atividadeId
    ) {
        SubmissaoModel criada = new SubmissaoModel(estudante, atividadeId, "public class Solucao { }", 1);
        criada.encaminharParaFila();
        criada.iniciarProcessamento();

        switch (status) {
            case CONCLUIDA -> criada.concluir();
            case FALHA -> criada.falhar("Erro");
            default -> {
                // SUBMETIDA, EM_FILA e PROCESSANDO: estado intermediário alcançado acima
            }
        }

        return comId(criada, id);
    }

    private FeedbackModel feedbackEm(AvaliacaoModel avaliacao, String comentario, long minuto) {
        return feedbackDe(avaliacao, avaliacao.getSubmissao().getEstudante(), comentario, minuto);
    }

    private FeedbackModel feedbackDe(
        AvaliacaoModel avaliacao,
        EstudanteModel estudante,
        String comentario,
        long minuto
    ) {
        return new FeedbackModel(
            avaliacao,
            estudante,
            comentario,
            PosicaoFeedback.CONCORDO,
            LocalDateTime.of(2026, 12, 7, 10, (int) minuto)
        );
    }

    private <T> T comId(T entidade, Long id) {
        ReflectionTestUtils.setField(entidade, "id", id);

        return entidade;
    }
}
