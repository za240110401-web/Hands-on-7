package sma;

import regression.RegressionAnalyzer;

import java.util.Map;

/** Agente 2: especialista en datos históricos (SLR, MLR o PR). */
public final class PredictiveAgent extends SpecialistAgent {
    @Override
    protected String process(Map<String, String> data) {
        return RegressionAnalyzer.analyze(data);
    }
}
