package br.com.psoft.arena.services.desempenho;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Component;

/**
 * Calcula as estatísticas de notas usadas no desempenho de uma atividade (US15):
 * média, maior nota e menor nota.
 *
 * <p>A classe é pura: não acessa banco de dados nem outros serviços, apenas
 * recebe as notas e devolve o resultado. Isso a torna simples de testar e de
 * reaproveitar.
 *
 * <p>Todas as notas retornadas usam {@link BigDecimal} com {@value #ESCALA} casas
 * decimais e arredondamento {@link RoundingMode#HALF_UP}, para que a média não
 * sofra erro de ponto flutuante e o JSON tenha sempre o mesmo formato
 * (por exemplo, {@code 8.00} em vez de {@code 8}).
 */
@Component
public class CalculadoraEstatisticasDesempenho {

    /** Número de casas decimais das notas retornadas. */
    private static final int ESCALA = 2;

    /** Regra de arredondamento aplicada à média e às demais notas. */
    private static final RoundingMode ARREDONDAMENTO = RoundingMode.HALF_UP;

    /**
     * Calcula a média, a maior e a menor nota de uma coleção de notas.
     *
     * <p>Valores {@code null} são ignorados, o que permite passar diretamente as
     * notas de estudantes que ainda não foram avaliados. Se a coleção for
     * {@code null}, estiver vazia ou contiver apenas {@code null}, o resultado
     * é {@link EstatisticasNotas#vazia()}, com todos os campos nulos. Isso evita
     * confundir "ninguém foi avaliado" com "a média é zero".
     *
     * @param notas notas a serem consideradas (pode ser {@code null} e pode
     *              conter elementos {@code null})
     * @return as estatísticas calculadas, ou {@link EstatisticasNotas#vazia()}
     *         quando não houver nenhuma nota válida
     */
    public EstatisticasNotas calcular(Collection<BigDecimal> notas) {
        if (notas == null) {
            return EstatisticasNotas.vazia();
        }

        List<BigDecimal> validas = notas.stream()
                .filter(Objects::nonNull)
                .toList();

        if (validas.isEmpty()) {
            return EstatisticasNotas.vazia();
        }

        BigDecimal soma = validas.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal media = soma.divide(BigDecimal.valueOf(validas.size()), ESCALA, ARREDONDAMENTO);
        BigDecimal maior = Collections.max(validas).setScale(ESCALA, ARREDONDAMENTO);
        BigDecimal menor = Collections.min(validas).setScale(ESCALA, ARREDONDAMENTO);

        return new EstatisticasNotas(media, maior, menor);
    }

    /**
     * Resultado do cálculo de estatísticas de notas.
     *
     * @param media média aritmética das notas, ou {@code null} se não houver notas
     * @param maior maior nota, ou {@code null} se não houver notas
     * @param menor menor nota, ou {@code null} se não houver notas
     */
    public record EstatisticasNotas(BigDecimal media, BigDecimal maior, BigDecimal menor) {

        /**
         * Cria um resultado sem nenhuma estatística, usado quando não há notas
         * para calcular.
         *
         * @return um resultado com média, maior e menor nota nulas
         */
        public static EstatisticasNotas vazia() {
            return new EstatisticasNotas(null, null, null);
        }
    }
}
