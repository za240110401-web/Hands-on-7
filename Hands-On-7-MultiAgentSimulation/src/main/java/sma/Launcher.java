package sma;

import jade.core.Profile;
import jade.core.ProfileImpl;
import jade.core.Runtime;
import jade.wrapper.AgentController;
import jade.wrapper.ContainerController;

/**
 * Inicia el contenedor principal de JADE y los 3 agentes del SMA.
 *
 * Los datos de entrada están escritos en el código (DecisorAgent.DATASETS).
 * Uso: java ... sma.Launcher
 */
public final class Launcher {
    private Launcher() { }

    public static void main(String[] args) throws Exception {
        Runtime runtime = Runtime.instance();
        // Al cerrar la plataforma (cuando termina el Decisor) también termina la JVM.
        runtime.setCloseVM(true);

        Profile profile = new ProfileImpl();
        profile.setParameter(Profile.GUI, "false");
        profile.setParameter(Profile.FILE_DIR, "out/");
        ContainerController container = runtime.createMainContainer(profile);
        if (container == null) {
            System.err.println("No se pudo iniciar JADE: el puerto 1099 está ocupado. "
                    + "Detén la otra plataforma JADE y vuelve a ejecutar.");
            System.exit(1);
        }

        // Primero los especialistas, para que ya estén escuchando cuando el Decisor envíe su REQUEST.
        start(container, DecisorAgent.PREDICTIVE, PredictiveAgent.class, new Object[0]);
        start(container, DecisorAgent.STOCHASTIC, StochasticAgent.class, new Object[0]);
        start(container, "Decisor", DecisorAgent.class, new Object[0]);
    }

    private static void start(ContainerController container, String name,
                              Class<? extends jade.core.Agent> agentClass, Object[] args) throws Exception {
        AgentController agent = container.createNewAgent(name, agentClass.getName(), args);
        agent.start();
    }
}
