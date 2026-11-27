package regression;

import common.DataParser;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lógica del Agente Predictivo: a partir de los datos recibidos elige el modelo
 * (SLR, PR o MLR), lo ajusta y arma el reporte con la ecuación, R² y 5 predicciones.
 *
 * Reglas de selección:
 *   X + Y            -> Regresión Lineal Simple (SLR)
 *   X + Y + grado    -> Regresión Polinomial (PR) del grado indicado
 *   X1..Xn + Y       -> Regresión Lineal Múltiple (MLR)
 */
public final class RegressionAnalyzer {
    public static final int PREDICTIONS = 5;
    private static final Pattern INDEXED_X = Pattern.compile("(?i)x(\\d+)");

    private RegressionAnalyzer() { }

    public static String analyze(Map<String, String> data) {
        double[] y = DataParser.vector(data, "Y");
        TreeMap<Integer, double[]> indexed = indexedPredictors(data);

        if (DataParser.has(data, "X") && !indexed.isEmpty()) {
            throw new IllegalArgumentException("Usa X (un predictor) o X1, X2, ... (varios), pero no ambos.");
        }
        if (DataParser.has(data, "X")) {
            double[] x = DataParser.vector(data, "X");
            checkLength("X", x, y);
            if (DataParser.has(data, "grado")) return polynomial(x, y, degree(data));
            return simple(x, y);
        }
        if (indexed.size() == 1 && DataParser.has(data, "grado")) {
            int index = indexed.firstKey();
            double[] x = indexed.get(index);
            checkLength("X" + index, x, y);
            return polynomial(x, y, degree(data));
        }
        if (!indexed.isEmpty()) return multiple(indexed, y, DataParser.has(data, "grado"));
        throw new IllegalArgumentException("No se encontró la serie X (o X1, X2, ...) para acompañar a Y.");
    }

    private static String simple(double[] x, double[] y) {
        SRL model = new SRL(x, y);
        model.fit();
        StringBuilder report = header("Regresión Lineal Simple (SLR)", y.length);
        report.append("Ecuación: ")
              .append(RegressionOutput.equation(new String[]{"x"}, model.coefficients())).append('\n');
        report.append("R² = ").append(RegressionOutput.number(model.rSquared())).append('\n');
        appendSinglePredictions(report, x, model);
        return report.toString();
    }

    private static String polynomial(double[] x, double[] y, int degree) {
        PolynomialRegression model = new PolynomialRegression(x, y, degree);
        model.fit();
        String[] terms = new String[degree];
        for (int power = 1; power <= degree; power++) terms[power - 1] = power == 1 ? "x" : "x^" + power;
        StringBuilder report = header("Regresión Polinomial (PR) de grado " + degree, y.length);
        report.append("Ecuación: ").append(RegressionOutput.equation(terms, model.coefficients())).append('\n');
        report.append("R² = ").append(RegressionOutput.number(model.rSquared())).append('\n');
        appendSinglePredictions(report, x, model);
        return report.toString();
    }

    private static String multiple(TreeMap<Integer, double[]> indexed, double[] y, boolean degreeIgnored) {
        int predictors = indexed.size();
        String[] names = new String[predictors];
        double[][] columns = new double[predictors][];
        int column = 0;
        for (Map.Entry<Integer, double[]> entry : indexed.entrySet()) {
            names[column] = "x" + entry.getKey();
            checkLength("X" + entry.getKey(), entry.getValue(), y);
            columns[column++] = entry.getValue();
        }
        // Predictores colineales (p. ej. X2 = 10·X1) vuelven singular a X'X: se descartan
        // los redundantes, como hacen las herramientas estadísticas (coeficiente "aliased").
        List<Integer> kept = new ArrayList<>();
        List<String> dropped = new ArrayList<>();
        for (int c = 0; c < predictors; c++) {
            List<Integer> candidate = new ArrayList<>(kept);
            candidate.add(c);
            if (isFullRank(columns, candidate, y.length)) kept.add(c);
            else dropped.add(names[c]);
        }
        if (kept.isEmpty()) throw new IllegalArgumentException("Los predictores son constantes; no se puede ajustar MLR.");

        String[] keptNames = new String[kept.size()];
        double[][] x = new double[y.length][kept.size()];
        for (int k = 0; k < kept.size(); k++) {
            keptNames[k] = names[kept.get(k)];
            for (int row = 0; row < y.length; row++) x[row][k] = columns[kept.get(k)][row];
        }

        MLR model = new MLR(x, y);
        model.fit();
        StringBuilder report = header("Regresión Lineal Múltiple (MLR) con " + predictors + " predictores", y.length);
        if (degreeIgnored) report.append("Nota: 'grado' se ignora porque hay varios predictores.\n");
        if (!dropped.isEmpty()) {
            report.append("Nota: ").append(String.join(", ", dropped))
                  .append(" es combinación lineal de los demás predictores (colinealidad perfecta);\n")
                  .append("      se excluye del ajuste porque X'X sería singular.\n");
        }
        report.append("Ecuación: ").append(RegressionOutput.equation(keptNames, model.coefficients())).append('\n');
        report.append("R² = ").append(RegressionOutput.number(model.rSquared())).append('\n');
        report.append("Predicciones (cada predictor continúa su serie con el mismo paso):\n");

        double[][] next = new double[predictors][];
        for (int c = 0; c < predictors; c++) next[c] = nextValues(columns[c]);
        for (int k = 0; k < PREDICTIONS; k++) {
            double[] point = new double[kept.size()];
            for (int j = 0; j < kept.size(); j++) point[j] = next[kept.get(j)][k];
            StringBuilder label = new StringBuilder();
            for (int c = 0; c < predictors; c++) {
                if (c > 0) label.append(", ");
                label.append(names[c]).append(" = ").append(RegressionOutput.number(next[c][k]));
            }
            report.append("  ").append(k + 1).append(") ").append(label)
                  .append("  ->  y = ").append(RegressionOutput.number(model.predict(point))).append('\n');
        }
        return report.toString();
    }

    private static void appendSinglePredictions(StringBuilder report, double[] x, LeastSquaresRegression model) {
        report.append("Predicciones (continuando la serie de x con el mismo paso):\n");
        double[] next = nextValues(x);
        for (int k = 0; k < PREDICTIONS; k++) {
            report.append("  ").append(k + 1).append(") x = ").append(RegressionOutput.number(next[k]))
                  .append("  ->  y = ").append(RegressionOutput.number(model.predict(next[k]))).append('\n');
        }
    }

    /** Siguientes 5 valores después del máximo observado, con paso = rango / (n - 1). */
    static double[] nextValues(double[] values) {
        double min = values[0];
        double max = values[0];
        for (double value : values) {
            min = Math.min(min, value);
            max = Math.max(max, value);
        }
        double step = values.length > 1 ? (max - min) / (values.length - 1) : 1.0;
        if (step == 0.0) step = 1.0;
        double[] next = new double[PREDICTIONS];
        for (int k = 0; k < PREDICTIONS; k++) next[k] = max + step * (k + 1);
        return next;
    }

    /** ¿La matriz [1, columnas elegidas] tiene rango completo? (eliminación gaussiana) */
    private static boolean isFullRank(double[][] columns, List<Integer> chosen, int rows) {
        int cols = chosen.size() + 1;
        if (rows < cols) return false;
        double[][] m = new double[rows][cols];
        for (int r = 0; r < rows; r++) {
            m[r][0] = 1.0;
            for (int c = 0; c < chosen.size(); c++) m[r][c + 1] = columns[chosen.get(c)][r];
        }
        // Escala cada columna para que la tolerancia sea relativa.
        for (int c = 0; c < cols; c++) {
            double norm = 0.0;
            for (int r = 0; r < rows; r++) norm = Math.max(norm, Math.abs(m[r][c]));
            if (norm == 0.0) return false;
            for (int r = 0; r < rows; r++) m[r][c] /= norm;
        }
        int rank = 0;
        for (int c = 0; c < cols && rank < rows; c++) {
            int best = rank;
            for (int r = rank + 1; r < rows; r++) if (Math.abs(m[r][c]) > Math.abs(m[best][c])) best = r;
            if (Math.abs(m[best][c]) < 1e-9) continue;
            double[] tmp = m[rank]; m[rank] = m[best]; m[best] = tmp;
            for (int r = rank + 1; r < rows; r++) {
                double factor = m[r][c] / m[rank][c];
                for (int k = c; k < cols; k++) m[r][k] -= factor * m[rank][k];
            }
            rank++;
        }
        return rank == cols;
    }

    private static TreeMap<Integer, double[]> indexedPredictors(Map<String, String> data) {
        TreeMap<Integer, double[]> indexed = new TreeMap<>();
        for (String key : data.keySet()) {
            Matcher matcher = INDEXED_X.matcher(key);
            if (matcher.matches()) indexed.put(Integer.parseInt(matcher.group(1)), DataParser.vector(data, key));
        }
        return indexed;
    }

    private static int degree(Map<String, String> data) {
        double value = DataParser.scalar(data, "grado");
        if (value < 1 || value != Math.rint(value)) {
            throw new IllegalArgumentException("'grado' debe ser un entero positivo.");
        }
        return (int) value;
    }

    private static void checkLength(String name, double[] x, double[] y) {
        if (x.length != y.length) {
            throw new IllegalArgumentException(name + " tiene " + x.length + " valores y Y tiene " + y.length + ".");
        }
    }

    private static StringBuilder header(String title, int observations) {
        return new StringBuilder("Modelo: ").append(title).append('\n')
                .append("Observaciones: ").append(observations).append('\n');
    }
}
