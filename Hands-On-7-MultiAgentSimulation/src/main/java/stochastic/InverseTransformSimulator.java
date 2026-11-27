package stochastic;

import common.DataParser;

import java.util.Locale;
import java.util.Map;
import java.util.Random;

/**
 * Lógica del Agente Estocástico: Montecarlo por Transformada Inversa
 * (escenario visto en clase: riesgo de SLA de un microservicio web).
 *
 *   Paso 1: U ~ U[0, 1)
 *   Paso 2: X = a + (b - a) * U          (tiempo de atención simulado, en s)
 *   Paso 3: P_falla = (#{X > T_max} / N) * 100 %
 *
 * Además valida con χ² (k = 4 tramos, α = 0.05) que los tiempos simulados
 * siguen la uniforme U(a, b), igual que en la presentación.
 */
public final class InverseTransformSimulator {
    private static final int BINS = 4;
    /** Valor crítico χ² para ν = k - 1 = 3 y α = 0.05 (tabla vista en clase). */
    private static final double CHI_SQUARE_CRITICAL = 7.815;
    private static final int SHOWN_SAMPLES = 5;

    private InverseTransformSimulator() { }

    public static String simulate(Map<String, String> data) {
        double nValue = DataParser.scalar(data, "N");
        double a = DataParser.scalar(data, "a");
        double b = DataParser.scalar(data, "b");
        double tMax = DataParser.scalar(data, "T_max");
        if (nValue < 1 || nValue != Math.rint(nValue)) throw new IllegalArgumentException("N debe ser un entero positivo.");
        if (b <= a) throw new IllegalArgumentException("Se requiere b > a (cota máxima mayor que la mínima).");
        int n = (int) nValue;

        Random random = DataParser.has(data, "semilla")
                ? new Random((long) DataParser.scalar(data, "semilla"))
                : new Random();

        double range = b - a;
        int failures = 0;
        double sum = 0.0;
        int[] observed = new int[BINS];
        StringBuilder samples = new StringBuilder();

        for (int i = 1; i <= n; i++) {
            double u = random.nextDouble();          // Paso 1: selector U en [0, 1)
            double x = a + range * u;                // Paso 2: transformada inversa
            boolean violates = x > tMax;             // Paso 3: ¿viola el SLA?
            if (violates) failures++;
            sum += x;
            observed[Math.min(BINS - 1, (int) ((x - a) / range * BINS))]++;
            if (i <= SHOWN_SAMPLES) {
                samples.append(String.format(Locale.US,
                        "  Petición %d: U = %.4f  ->  X = %.2f + %.2f(%.4f) = %.4f s  %s%n",
                        i, u, a, range, u, x, violates ? "(Viola SLA)" : "(Cumple)"));
            }
        }

        double pFalla = 100.0 * failures / n;
        double theoretical = 100.0 * Math.max(0.0, Math.min(1.0, (b - tMax) / range));

        double expected = (double) n / BINS;
        double chiSquare = 0.0;
        for (int count : observed) chiSquare += (count - expected) * (count - expected) / expected;

        StringBuilder report = new StringBuilder();
        report.append("Método: Montecarlo - Transformada Inversa (riesgo SLA)\n");
        report.append(String.format(Locale.US, "Parámetros: N = %d | a = %.2f s | b = %.2f s | T_max = %.2f s%n",
                n, a, b, tMax));
        report.append(String.format(Locale.US, "Regla de mapeo: X = %.2f + %.2f · U%n", a, range));
        report.append("Primeras peticiones simuladas:\n").append(samples);
        report.append(String.format(Locale.US, "Tiempo promedio simulado: %.4f s%n", sum / n));
        report.append(String.format(Locale.US,
                "Validación χ² (k = %d, ν = %d, α = 0.05): χ²calc = %.4f %s %.3f -> %s%n",
                BINS, BINS - 1, chiSquare, chiSquare <= CHI_SQUARE_CRITICAL ? "≤" : ">", CHI_SQUARE_CRITICAL,
                chiSquare <= CHI_SQUARE_CRITICAL ? "se acepta H0 (uniforme)" : "se rechaza H0"));
        if (expected < 5) report.append("  Aviso: E_i = N/k < 5; la prueba χ² no es confiable con tan pocas muestras.\n");
        report.append(String.format(Locale.US, "Peticiones con X > %.2f s: %d de %d%n", tMax, failures, n));
        report.append(String.format(Locale.US, "Probabilidad teórica: (b - T_max)/(b - a) = %.2f %%%n", theoretical));
        report.append(String.format(Locale.US, "RESULTADO FINAL -> P_falla = %.2f %%%n", pFalla));
        return report.toString();
    }
}
