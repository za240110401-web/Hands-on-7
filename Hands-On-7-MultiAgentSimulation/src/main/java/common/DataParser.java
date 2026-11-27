package common;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Convierte los datos (pares clave=valor) en un mapa ordenado.
 *
 * Acepta como separadores '|', ';' y saltos de línea, por ejemplo
 * "X=1,2,3; Y=2,4,6". Las líneas que inician con '#' o '!' se consideran comentarios.
 * La usan el Decisor (para inferir el enfoque) y los especialistas (para leer el
 * contenido del mensaje ACL).
 */
public final class DataParser {
    private DataParser() { }

    public static Map<String, String> parse(String text) {
        Map<String, String> data = new LinkedHashMap<>();
        if (text == null) return data;
        for (String line : text.split("\\R")) {
            String trimmedLine = line.trim();
            if (trimmedLine.startsWith("#") || trimmedLine.startsWith("!")) continue;
            for (String pair : trimmedLine.split("[|;]")) {
                String token = pair.trim();
                if (token.isEmpty()) continue;
                int equals = token.indexOf('=');
                if (equals <= 0) {
                    throw new IllegalArgumentException("Par inválido (se esperaba clave=valor): \"" + token + "\"");
                }
                String key = token.substring(0, equals).trim();
                String value = token.substring(equals + 1).trim();
                if (value.isEmpty()) {
                    throw new IllegalArgumentException("La clave \"" + key + "\" no tiene valor.");
                }
                data.put(key, value);
            }
        }
        return data;
    }

    /** Serializa el mapa en una sola línea para enviarlo como contenido ACL. */
    public static String serialize(Map<String, String> data) {
        StringBuilder text = new StringBuilder();
        for (Map.Entry<String, String> entry : data.entrySet()) {
            if (text.length() > 0) text.append(';');
            text.append(entry.getKey()).append('=').append(entry.getValue());
        }
        return text.toString();
    }

    /** Busca una clave sin distinguir mayúsculas/minúsculas. */
    public static String get(Map<String, String> data, String key) {
        for (Map.Entry<String, String> entry : data.entrySet()) {
            if (entry.getKey().equalsIgnoreCase(key)) return entry.getValue();
        }
        return null;
    }

    public static boolean has(Map<String, String> data, String key) {
        return get(data, key) != null;
    }

    public static double[] vector(Map<String, String> data, String key) {
        String value = get(data, key);
        if (value == null) throw new IllegalArgumentException("Falta la clave " + key + ".");
        String[] parts = value.split(",");
        double[] numbers = new double[parts.length];
        for (int i = 0; i < parts.length; i++) {
            numbers[i] = number(key, parts[i]);
        }
        return numbers;
    }

    public static double scalar(Map<String, String> data, String key) {
        String value = get(data, key);
        if (value == null) throw new IllegalArgumentException("Falta la clave " + key + ".");
        return number(key, value);
    }

    private static double number(String key, String text) {
        try {
            return Double.parseDouble(text.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Valor no numérico en " + key + ": \"" + text.trim() + "\"");
        }
    }
}
