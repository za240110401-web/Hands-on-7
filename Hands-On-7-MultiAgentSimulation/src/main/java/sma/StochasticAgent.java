package sma;

import common.DataParser;
import stochastic.InverseTransformSimulator;

import java.util.Map;

/** Agente 3: especialista en incertidumbre (Montecarlo por Transformada Inversa). */
public final class StochasticAgent extends SpecialistAgent {
    @Override
    protected String process(Map<String, String> data) {
        if (DataParser.has(data, "P_max")) {
            throw new IllegalArgumentException("Los datos corresponden a Hit-or-Miss, pero este agente "
                    + "sólo implementa la Transformada Inversa (N, a, b, T_max).");
        }
        return InverseTransformSimulator.simulate(data);
    }
}
