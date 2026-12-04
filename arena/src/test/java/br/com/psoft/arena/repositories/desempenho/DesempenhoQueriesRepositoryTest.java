package br.com.psoft.arena.repositories.desempenho;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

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
import br.com.psoft.arena.repositories.avaliacao.AvaliacaoRepository;
import br.com.psoft.arena.repositories.submissao.SubmissaoRepository;
import br.com.psoft.arena.repositories.turma.TurmaRepository;

/**
 * Testes de integração (com banco em memória) das consultas criadas para a US15:
 * {@code SubmissaoRepository#findUltimasVersoesPorAtividade},
 * {@code AvaliacaoRepository#findBySubmissaoIdIn} e
 * {@code TurmaRepository#buscarComEstudantes}.
 *
 * <p>As entidades são montadas por reflexão (ver {@link #persistir}) para que o
 * teste não dependa de construtores e setters. Cada teste roda em uma transação
 * que é desfeita ao final.
 */
@DataJpaTest
@DisplayName("Queries da US15")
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
        T entidade = BeanUtils.instantiateClass(tipo);
        for (int i = 0; i < camposEValores.length; i += 2) {
            ReflectionTestUtils.setField(entidade, (String) camposEValores[i], camposEValores[i + 1]);
        }
        completar(entidade);
        return em.persistAndFlush(entidade);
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
