package br.com.psoft.arena.services.desempenho;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import br.com.psoft.arena.services.desempenho.CalculadoraEstatisticasDesempenho.EstatisticasNotas;

/**
 * Testes unitários da {@link CalculadoraEstatisticasDesempenho} (US15).
 *
 * <p>A calculadora não tem dependências, então o teste instancia a classe
 * diretamente, sem contexto do Spring.
 */
@DisplayName("CalculadoraEstatisticasDesempenho")
class CalculadoraEstatisticasDesempenhoTest {

    private CalculadoraEstatisticasDesempenho calculadora;

    @BeforeEach
    void setUp() {
        calculadora = new CalculadoraEstatisticasDesempenho();
    }

    /** Converte texto em {@link BigDecimal}, para deixar os testes mais legíveis. */
    private static BigDecimal nota(String valor) {
        return new BigDecimal(valor);
    }

    @Nested
    @DisplayName("Quando não há notas para calcular")
    class SemNotas {

        @Test
        @DisplayName("coleção nula retorna estatísticas vazias")
        void colecaoNula() {
            EstatisticasNotas resultado = calculadora.calcular(null);

            assertThat(resultado).isEqualTo(EstatisticasNotas.vazia());
        }

        @Test
        @DisplayName("coleção vazia retorna média, maior e menor nulas (e não zero)")
        void colecaoVazia() {
            EstatisticasNotas resultado = calculadora.calcular(List.of());

            assertThat(resultado.media()).isNull();
            assertThat(resultado.maior()).isNull();
            assertThat(resultado.menor()).isNull();
        }

        @Test
        @DisplayName("coleção só com elementos nulos retorna estatísticas vazias")
        void apenasNulos() {
            EstatisticasNotas resultado = calculadora.calcular(Arrays.asList(null, null));

            assertThat(resultado).isEqualTo(EstatisticasNotas.vazia());
        }
    }

    @Nested
    @DisplayName("Quando há notas")
    class ComNotas {

        @Test
        @DisplayName("uma única nota é, ao mesmo tempo, média, maior e menor")
        void umaNota() {
            EstatisticasNotas resultado = calculadora.calcular(List.of(nota("8.50")));

            assertThat(resultado.media()).isEqualTo(nota("8.50"));
            assertThat(resultado.maior()).isEqualTo(nota("8.50"));
            assertThat(resultado.menor()).isEqualTo(nota("8.50"));
        }

        @Test
        @DisplayName("várias notas: calcula média, maior e menor corretamente")
        void variasNotas() {
            EstatisticasNotas resultado = calculadora.calcular(
                    List.of(nota("6.00"), nota("9.00"), nota("7.50")));

            assertThat(resultado.media()).isEqualTo(nota("7.50"));
            assertThat(resultado.maior()).isEqualTo(nota("9.00"));
            assertThat(resultado.menor()).isEqualTo(nota("6.00"));
        }

        @Test
        @DisplayName("notas iguais resultam em média, maior e menor iguais")
        void notasIguais() {
            EstatisticasNotas resultado = calculadora.calcular(
                    List.of(nota("7.00"), nota("7.00"), nota("7.00")));

            assertThat(resultado.media()).isEqualTo(nota("7.00"));
            assertThat(resultado.maior()).isEqualTo(nota("7.00"));
            assertThat(resultado.menor()).isEqualTo(nota("7.00"));
        }

        @Test
        @DisplayName("aceita os extremos da escala (0 e 10)")
        void extremos() {
            EstatisticasNotas resultado = calculadora.calcular(List.of(nota("0"), nota("10")));

            assertThat(resultado.media()).isEqualTo(nota("5.00"));
            assertThat(resultado.maior()).isEqualTo(nota("10.00"));
            assertThat(resultado.menor()).isEqualTo(nota("0.00"));
        }

        @Test
        @DisplayName("não depende da ordem em que as notas chegam")
        void ordemNaoImporta() {
            EstatisticasNotas crescente = calculadora.calcular(
                    List.of(nota("3.00"), nota("6.00"), nota("9.00")));
            EstatisticasNotas decrescente = calculadora.calcular(
                    List.of(nota("9.00"), nota("6.00"), nota("3.00")));

            assertThat(decrescente).isEqualTo(crescente);
        }
    }

    @Nested
    @DisplayName("Precisão e formato")
    class PrecisaoEFormato {

        @Test
        @DisplayName("média com dízima é arredondada para 2 casas (7, 7 e 8 -> 7.33)")
        void mediaComDizima() {
            EstatisticasNotas resultado = calculadora.calcular(
                    List.of(nota("7"), nota("7"), nota("8")));

            assertThat(resultado.media()).isEqualTo(nota("7.33"));
        }

        @Test
        @DisplayName("arredondamento HALF_UP: 0.015 vira 0.02")
        void arredondamentoParaCima() {
            EstatisticasNotas resultado = calculadora.calcular(
                    List.of(nota("0.01"), nota("0.02")));

            assertThat(resultado.media()).isEqualTo(nota("0.02"));
        }

        @Test
        @DisplayName("todas as notas retornadas têm escala 2 (8 vira 8.00)")
        void escalaFixa() {
            EstatisticasNotas resultado = calculadora.calcular(List.of(nota("8"), nota("8")));

            assertThat(resultado.media().scale()).isEqualTo(2);
            assertThat(resultado.maior().scale()).isEqualTo(2);
            assertThat(resultado.menor().scale()).isEqualTo(2);
            assertThat(resultado.media()).isEqualTo(nota("8.00"));
        }
    }

    @Nested
    @DisplayName("Notas nulas misturadas com notas válidas")
    class NulosMisturados {

        @Test
        @DisplayName("ignora os nulos e calcula só com as notas válidas")
        void ignoraNulos() {
            EstatisticasNotas resultado = calculadora.calcular(
                    Arrays.asList(nota("4.00"), null, nota("8.00"), null));

            assertThat(resultado.media()).isEqualTo(nota("6.00"));
            assertThat(resultado.maior()).isEqualTo(nota("8.00"));
            assertThat(resultado.menor()).isEqualTo(nota("4.00"));
        }
    }
}
