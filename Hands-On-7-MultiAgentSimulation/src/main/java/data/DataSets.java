package data;

/**
 * Conjuntos de datos de entrada del SMA (hardcode).
 */
public final class DataSets {
    private static final String[] DATASETS = {
        // X e Y -> Predictivo (SLR)
        "X=1,2,3,4,5; Y=2.1,3.9,6.2,8.0,10.1",
        // X1, X2 e Y -> Predictivo (MLR)
        "X1=1,2,3,4,5,6; X2=3,1,4,1,5,9; Y=8,9,14,13,19,28",
        // X, Y y grado -> Predictivo (PR)
        "X=1,2,3,4,5,6; Y=2.2,5.1,10.3,17.2,26.1,37.0; grado=2",
        // N sin Y -> Estocástico (Transformada Inversa, riesgo SLA)
        "N=200; a=2.0; b=8.0; T_max=6.0",
    };

    private DataSets() { }

    /** Devuelve una copia de los conjuntos de datos, en el orden en que se procesarán. */
    public static String[] all() {
        return DATASETS.clone();
    }
}
