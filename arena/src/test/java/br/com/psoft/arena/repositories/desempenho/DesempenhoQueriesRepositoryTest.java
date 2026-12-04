package br.com.psoft.arena.repositories.desempenho;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.hibernate.Hibernate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.util.ReflectionUtils;

import br.com.psoft.arena.models.atividade.AtividadeModel;
import br.com.psoft.arena.models.avaliacao.AvaliacaoModel;
import br.com.psoft.arena.models.avaliacao.NotaFinal;
import br.com.psoft.arena.models.estrategia.EstrategiaAvaliacaoModel;
import br.com.psoft.arena.models.estudante.EstudanteModel;
import br.com.psoft.arena.models.problema.ProblemaModel;
import br.com.psoft.arena.models.professor.ProfessorModel;
import br.com.psoft.arena.models.submissao.SubmissaoModel;
import br.com.psoft.arena.models.turma.TurmaModel;
import br.com.psoft.arena.repositories.avaliacao.AvaliacaoNotaProjection;
import br.com.psoft.arena.repositories.avaliacao.AvaliacaoRepository;
import br.com.psoft.arena.repositories.submissao.SubmissaoRepository;
import br.com.psoft.arena.repositories.submissao.SubmissaoResumoProjection;
import br.com.psoft.arena.repositories.turma.TurmaRepository;

/**
 * Testes de integração (com banco em memória) das consultas das US15 e US16.
 *
 * <p>Da US15: {@code SubmissaoRepository#findUltimasVersoesPorAtividade},
 * {@code AvaliacaoRepository#findBySubmissaoIdIn} e
 * {@code TurmaRepository#buscarComEstudantes}. Da US16, as versões em projeção
 * usadas pelo desempenho do estudante e a unicidade de versão por estudante e
 * atividade.
 *
 * <p>As entidades são montadas por reflexão (ver {@link #persistir}) para que o
 * teste não dependa de construtores e setters. Cada teste roda em uma transação
 * que é desfeita ao final.
 */
@DataJpaTest
@DisplayName("Queries de desempenho das US15 e US16")
class DesempenhoQueriesRepositoryTest {

    private static int sequencia = 0;

    @Autowired private TestEntityManager em;
    @Autowired private SubmissaoRepository submissaoRepository;
    @Autowired private AvaliacaoRepository avaliacaoRepository;
    @Autowired private TurmaRepository turmaRepository;

    // ------------------------------------------------------------------
    // SubmissaoRepository#findUltimasVersoesPorAtividade
    // ------------------------------------------------------------------

    @Nested
    @DisplayName("SubmissaoRepository.findUltimasVersoesPorAtividade")
    class UltimasVersoes {

        @Test
        @DisplayName("retorna só a maior versão de cada estudante")
        void apenasAMaiorVersao() {
            AtividadeModel atividade = novaAtividade();
            EstudanteModel ana = novoEstudante("Ana", "111");
            EstudanteModel bruno = novoEstudante("Bruno", "222");
            novaSubmissao(ana, atividade, 1);
            novaSubmissao(ana, atividade, 2);
            novaSubmissao(ana, atividade, 3);
            novaSubmissao(bruno, atividade, 1);

            List<SubmissaoModel> resultado =
                    submissaoRepository.findUltimasVersoesPorAtividade(atividade.getId());

            assertThat(resultado)
                    .extracting(s -> s.getEstudante().getId(), SubmissaoModel::getVersao)
                    .containsExactlyInAnyOrder(tuple(ana.getId(), 3), tuple(bruno.getId(), 1));
        }

        @Test
        @DisplayName("não traz submissões de outras atividades")
        void ignoraOutrasAtividades() {
            AtividadeModel atividadeA = novaAtividade();
            AtividadeModel atividadeB = novaAtividade();
            EstudanteModel ana = novoEstudante("Ana", "111");
            novaSubmissao(ana, atividadeA, 1);
            novaSubmissao(ana, atividadeB, 2);

            List<SubmissaoModel> resultado =
                    submissaoRepository.findUltimasVersoesPorAtividade(atividadeA.getId());

            assertThat(resultado)
                    .extracting(SubmissaoModel::getVersao)
                    .containsExactly(1);
        }

        @Test
        @DisplayName("atividade sem submissões retorna lista vazia")
        void semSubmissoes() {
            AtividadeModel atividade = novaAtividade();

            assertThat(submissaoRepository.findUltimasVersoesPorAtividade(atividade.getId())).isEmpty();
        }
    }

    // ------------------------------------------------------------------
    // AvaliacaoRepository#findBySubmissaoIdIn
    // ------------------------------------------------------------------

    @Nested
    @DisplayName("AvaliacaoRepository.findBySubmissaoIdIn")
    class AvaliacoesEmLote {

        @Test
        @DisplayName("retorna só as avaliações das submissões informadas")
        void apenasAsInformadas() {
            AtividadeModel atividade = novaAtividade();
            SubmissaoModel s1 = novaSubmissao(novoEstudante("Ana", "111"), atividade, 1);
            SubmissaoModel s2 = novaSubmissao(novoEstudante("Bruno", "222"), atividade, 1);
            novaAvaliacao(s1, "8.00");
            novaAvaliacao(s2, "6.00");

            List<AvaliacaoModel> resultado = avaliacaoRepository.findBySubmissaoIdIn(List.of(s1.getId()));

            assertThat(resultado)
                    .extracting(a -> a.getSubmissao().getId())
                    .containsExactly(s1.getId());
        }

        @Test
        @DisplayName("projeção retorna apenas submissão e nota das avaliações informadas")
        void projecaoApenasSubmissaoENota() {
            AtividadeModel atividade = novaAtividade();
            SubmissaoModel s1 = novaSubmissao(novoEstudante("Ana", "111"), atividade, 1);
            SubmissaoModel s2 = novaSubmissao(novoEstudante("Bruno", "222"), atividade, 1);
            novaAvaliacao(s1, "8.00");
            novaAvaliacao(s2, "6.00");

            List<AvaliacaoNotaProjection> resultado =
                    avaliacaoRepository.findNotasBySubmissaoIdIn(List.of(s1.getId()));

            assertThat(resultado).hasSize(1);
            assertThat(resultado.get(0).getSubmissaoId()).isEqualTo(s1.getId());
            assertThat(resultado.get(0).getNota()).isEqualByComparingTo("8.0");
        }
    }

    // ------------------------------------------------------------------
    // TurmaRepository#buscarComEstudantes
    // ------------------------------------------------------------------

    @Nested
    @DisplayName("TurmaRepository.buscarComEstudantes")
    class TurmaComEstudantes {

        @Test
        @DisplayName("carrega os estudantes junto com a turma (fetch join)")
        void carregaEstudantes() {
            TurmaModel turma = novaTurmaComEstudantes(
                    novoEstudante("Ana", "111"), novoEstudante("Bruno", "222"));
            em.clear(); // força a leitura do banco, sem usar o cache da sessão

            TurmaModel resultado = turmaRepository.buscarComEstudantes(turma.getId()).orElseThrow();

            assertThat(Hibernate.isInitialized(resultado.getEstudantes())).isTrue();
            assertThat(resultado.getEstudantes()).hasSize(2);
        }

        @Test
        @DisplayName("turma sem estudantes ainda é retornada, com a coleção vazia")
        void turmaSemEstudantes() {
            TurmaModel turma = novaTurmaComEstudantes();
            em.clear();

            Optional<TurmaModel> resultado = turmaRepository.buscarComEstudantes(turma.getId());

            assertThat(resultado).isPresent();
            assertThat(resultado.get().getEstudantes()).isEmpty();
        }

        @Test
        @DisplayName("turma inexistente retorna Optional vazio")
        void turmaInexistente() {
            assertThat(turmaRepository.buscarComEstudantes(-1L)).isEmpty();
        }
    }

    // ------------------------------------------------------------------
    // SubmissaoRepository#findByEstudanteIdAndAtividadeIdIn...
    // ------------------------------------------------------------------

    @Nested
    @DisplayName("SubmissaoRepository.findByEstudanteIdAndAtividadeIdIn...")
    class SubmissoesDoEstudanteEmLote {

        @Test
        @DisplayName("traz só as submissões do estudante nas atividades informadas, da maior versão para a menor")
        void apenasEstudanteEAtividadesInformados() {
            AtividadeModel atividadeA = novaAtividade();
            AtividadeModel atividadeB = novaAtividade();
            AtividadeModel outraAtividade = novaAtividade();
            EstudanteModel ana = novoEstudante("Ana", "111");
            EstudanteModel bruno = novoEstudante("Bruno", "222");

            novaSubmissao(ana, atividadeA, 1);
            novaSubmissao(ana, atividadeA, 3);
            novaSubmissao(ana, atividadeA, 2);
            novaSubmissao(ana, atividadeB, 1);
            novaSubmissao(ana, outraAtividade, 1);
            novaSubmissao(bruno, atividadeA, 1);

            List<SubmissaoResumoProjection> resultado = submissaoRepository
                    .findByEstudanteIdAndAtividadeIdInOrderByAtividadeIdAscVersaoDesc(
                            ana.getId(), List.of(atividadeA.getId(), atividadeB.getId()));

            assertThat(resultado)
                    .extracting(SubmissaoResumoProjection::getAtividadeId, SubmissaoResumoProjection::getVersao)
                    .containsExactly(
                            tuple(atividadeA.getId(), 3),
                            tuple(atividadeA.getId(), 2),
                            tuple(atividadeA.getId(), 1),
                            tuple(atividadeB.getId(), 1));
        }

        @Test
        @DisplayName("estudante sem submissões nas atividades retorna lista vazia")
        void semSubmissoes() {
            AtividadeModel atividade = novaAtividade();
            EstudanteModel ana = novoEstudante("Ana", "111");

            assertThat(submissaoRepository
                    .findByEstudanteIdAndAtividadeIdInOrderByAtividadeIdAscVersaoDesc(
                            ana.getId(), List.of(atividade.getId())))
                    .isEmpty();
        }
    }

    // ------------------------------------------------------------------
    // TurmaRepository#existeEstudanteNaTurma
    // ------------------------------------------------------------------

    @Nested
    @DisplayName("TurmaRepository.existeEstudanteNaTurma")
    class EstudanteNaTurma {

        @Test
        @DisplayName("identifica corretamente quem está e quem não está na turma")
        void verificaVinculo() {
            EstudanteModel ana = novoEstudante("Ana", "111");
            EstudanteModel fora = novoEstudante("Fora", "222");
            TurmaModel turma = novaTurmaComEstudantes(ana);

            assertThat(turmaRepository.existeEstudanteNaTurma(turma.getId(), ana.getId())).isTrue();
            assertThat(turmaRepository.existeEstudanteNaTurma(turma.getId(), fora.getId())).isFalse();
            assertThat(turmaRepository.existeEstudanteNaTurma(-1L, ana.getId())).isFalse();
        }
    }

    // ------------------------------------------------------------------
    // Constraint de versão
    // ------------------------------------------------------------------

    @Nested
    @DisplayName("Constraint uk_submissao_estudante_atividade_versao")
    class UnicidadeDeVersao {

        @Test
        @DisplayName("impede duas submissões com a mesma versão para o mesmo estudante e atividade")
        void impedeVersaoDuplicada() {
            AtividadeModel atividade = novaAtividade();
            EstudanteModel ana = novoEstudante("Ana", "111");
            novaSubmissao(ana, atividade, 1);

            SubmissaoModel duplicada = montar(SubmissaoModel.class,
                    "estudante", ana, "atividadeId", atividade.getId(), "versao", 1);

            assertThrows(DataIntegrityViolationException.class,
                    () -> submissaoRepository.saveAndFlush(duplicada));
        }

        @Test
        @DisplayName("permite a mesma versão em atividades diferentes")
        void permiteMesmaVersaoEmAtividadesDiferentes() {
            AtividadeModel atividadeA = novaAtividade();
            AtividadeModel atividadeB = novaAtividade();
            EstudanteModel ana = novoEstudante("Ana", "111");

            novaSubmissao(ana, atividadeA, 1);
            novaSubmissao(ana, atividadeB, 1);

            assertThat(submissaoRepository
                    .findByEstudanteIdAndAtividadeIdInOrderByAtividadeIdAscVersaoDesc(
                            ana.getId(), List.of(atividadeA.getId(), atividadeB.getId())))
                    .hasSize(2);
        }
    }

    // ------------------------------------------------------------------
    // Fixtures (se os testes falharem na montagem dos dados, ajuste aqui)
    // ------------------------------------------------------------------

    private EstudanteModel novoEstudante(String nome, String matricula) {
        return persistir(EstudanteModel.class,
                "nome", nome, "matricula", matricula, "email", matricula + "@teste.com");
    }

    private AtividadeModel novaAtividade() {
        TurmaModel turma = novaTurma();
        ProblemaModel problema = persistir(ProblemaModel.class);
        EstrategiaAvaliacaoModel estrategia = persistir(EstrategiaAvaliacaoModel.class);
        return persistir(AtividadeModel.class,
                "turma", turma, "problema", problema, "estrategia", estrategia);
    }

    private SubmissaoModel novaSubmissao(EstudanteModel estudante, AtividadeModel atividade, int versao) {
        return persistir(SubmissaoModel.class,
                "estudante", estudante, "atividadeId", atividade.getId(), "versao", versao);
    }

    private AvaliacaoModel novaAvaliacao(SubmissaoModel submissao, String nota) {
        NotaFinal notaFinal = BeanUtils.instantiateClass(NotaFinal.class);
        ReflectionTestUtils.setField(notaFinal, "nota", new BigDecimal(nota));
        completar(notaFinal);
        return persistir(AvaliacaoModel.class, "submissao", submissao, "notaFinal", notaFinal);
    }

    @SuppressWarnings("unchecked")
    private TurmaModel novaTurmaComEstudantes(EstudanteModel... estudantes) {
        TurmaModel turma = novaTurma();
        Collection<EstudanteModel> colecao =
                (Collection<EstudanteModel>) ReflectionTestUtils.getField(turma, "estudantes");
        colecao.addAll(List.of(estudantes));
        em.flush();
        return turma;
    }

    /**
     * Cria a entidade sem usar construtores, define os campos informados
     * (pares nome/valor), completa os demais campos obrigatórios e persiste.
     */
    private <T> T persistir(Class<T> tipo, Object... camposEValores) {
        return em.persistAndFlush(montar(tipo, camposEValores));
    }

    private <T> T montar(Class<T> tipo, Object... camposEValores) {
        T entidade = BeanUtils.instantiateClass(tipo);
        for (int i = 0; i < camposEValores.length; i += 2) {
            ReflectionTestUtils.setField(entidade, (String) camposEValores[i], camposEValores[i + 1]);
        }
        completar(entidade);
        return entidade;
    }

    /** Preenche com valores válidos os campos nulos de texto, enum e data. */
    private static void completar(Object entidade) {
        ReflectionUtils.doWithFields(entidade.getClass(), campo -> {
            ReflectionUtils.makeAccessible(campo);
            if (campo.get(entidade) != null) {
                return;
            }
            Class<?> tipo = campo.getType();
            if (tipo == String.class) {
                campo.set(entidade, "valor-" + (++sequencia));
            } else if (tipo.isEnum()) {
                campo.set(entidade, tipo.getEnumConstants()[0]);
            } else if (tipo == LocalDateTime.class) {
                campo.set(entidade, LocalDateTime.now());
            } else if (tipo == LocalDate.class) {
                campo.set(entidade, LocalDate.now());
            }
        }, campo -> !Modifier.isStatic(campo.getModifiers()) && !Modifier.isFinal(campo.getModifiers()));
    }

    private ProfessorModel novoProfessor() {
        return persistir(ProfessorModel.class);
    }

    private TurmaModel novaTurma() {
        return persistir(TurmaModel.class, "professorResponsavel", novoProfessor());
    }
}
