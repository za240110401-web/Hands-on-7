package sma;

import common.DataParser;
import data.DataSets;
import jade.core.AID;
import jade.core.Agent;
import jade.core.behaviours.Behaviour;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;
import jade.wrapper.AgentContainer;

import java.util.Map;

/**
 * Agente 1: Interfaz / Decisor.
 *
 * Toma los conjuntos de datos escritos en el código (clase DataSets), infiere SIN
 * calcular qué especialista debe atender cada uno, le envía un REQUEST directo
 * (sin Directory Facilitator) y muestra el INFORM/FAILURE que recibe.
 *
 * Regla de inferencia:
 *   - Vectores X (o X1, X2, ...) e Y   -> Agente Predictivo
 *   - Ensayos N sin serie Y             -> Agente Estocástico
 */
public final class DecisorAgent extends Agent {
    static final String PREDICTIVE = "Predictivo";
    static final String STOCHASTIC = "Estocastico";

    /** Datos de entrada (hardcode), definidos en su propia clase: data.DataSets. */
    private final String[] datasets = DataSets.all();

    @Override
    protected void setup() {
        System.out.println("[" + getLocalName() + "] Agente listo. Conjuntos de datos a procesar: " + datasets.length);
        addBehaviour(new DecisionBehaviour());
    }

    @Override
    protected void takeDown() {
        System.out.println("[" + getLocalName() + "] Finalizando la plataforma JADE.");
        AgentContainer container = getContainerController();
        // Se cierra desde otro hilo para no bloquear el hilo de este agente.
        new Thread(() -> {
            try {
                container.getPlatformController().kill();
            } catch (Exception e) {
                System.err.println("No se pudo cerrar la plataforma: " + e.getMessage());
            }
        }).start();
    }

    /**
     * Recorre los datos uno por uno: inferir -> REQUEST -> esperar respuesta -> mostrar.
     * Se usa un Behaviour con dos estados para no bloquear el hilo del agente mientras
     * llega la respuesta (se usa block(), no blockingReceive()).
     */
    private final class DecisionBehaviour extends Behaviour {
        private int current;              // índice del conjunto de datos actual
        private boolean waiting;          // true mientras espera la respuesta del especialista
        private MessageTemplate replyTemplate;
        private String target;

        @Override
        public void action() {
            if (waiting) {
                awaitReply();
            } else {
                routeNext();
            }
        }

        /** Estado 1: toma el siguiente conjunto de datos y lo envía al especialista inferido. */
        private void routeNext() {
            int number = current + 1;
            String text = datasets[current++];
            Map<String, String> data;
            try {
                data = DataParser.parse(text);
            } catch (IllegalArgumentException e) {
                showResult("Caso " + number + ": error en los datos", e.getMessage());
                return;
            }

            target = infer(data);
            if (target == null) {
                showResult("Caso " + number + ": no se pudo inferir el enfoque",
                        "Los datos no siguen la regla de inferencia:\n"
                        + "  - X (o X1, X2, ...) e Y  -> Agente Predictivo\n"
                        + "  - N sin Y                -> Agente Estocástico\n"
                        + "Claves recibidas: " + data.keySet());
                return;
            }

            String conversationId = "caso-" + number;
            ACLMessage request = new ACLMessage(ACLMessage.REQUEST);
            request.addReceiver(new AID(target, AID.ISLOCALNAME));   // punto a punto, sin DF
            request.setConversationId(conversationId);
            request.setReplyWith(conversationId + "-" + System.currentTimeMillis());
            request.setContent(DataParser.serialize(data));
            System.out.println("\n[" + getLocalName() + "] Caso " + number + ": datos " + data.keySet()
                    + " -> enfoque inferido: Agente " + target + ". Enviando REQUEST...");
            myAgent.send(request);

            // Sólo se aceptará la respuesta que pertenezca a esta conversación.
            replyTemplate = MessageTemplate.and(
                    MessageTemplate.MatchConversationId(conversationId),
                    MessageTemplate.MatchInReplyTo(request.getReplyWith()));
            waiting = true;
        }

        /** Estado 2: espera el INFORM o FAILURE del especialista y lo muestra. */
        private void awaitReply() {
            ACLMessage reply = myAgent.receive(replyTemplate);
            if (reply == null) {
                block();   // se reactiva cuando llegue un mensaje nuevo
                return;
            }
            waiting = false;
            String performative = ACLMessage.getPerformative(reply.getPerformative());
            System.out.println("[" + getLocalName() + "] " + performative + " recibido de "
                    + reply.getSender().getLocalName() + ".");
            String title = "Caso " + current + ": "
                    + (reply.getPerformative() == ACLMessage.INFORM
                        ? "resultado del Agente " + target
                        : "el Agente " + target + " no pudo resolver la solicitud");
            showResult(title, reply.getContent());
        }

        @Override
        public boolean done() {
            return !waiting && current >= datasets.length;
        }

        @Override
        public int onEnd() {
            myAgent.doDelete();
            return 0;
        }
    }

    /** Regla de inferencia: sólo revisa qué claves existen; no calcula nada. */
    static String infer(Map<String, String> data) {
        boolean hasY = DataParser.has(data, "Y");
        boolean hasX = data.keySet().stream().anyMatch(key -> key.matches("(?i)x\\d*"));
        if (hasX && hasY) return PREDICTIVE;
        if (DataParser.has(data, "N") && !hasY) return STOCHASTIC;
        return null;
    }

    private static void showResult(String title, String body) {
        String separator = "=".repeat(70);
        System.out.println(separator + "\n" + title + "\n" + separator + "\n" + body
                + (body.endsWith("\n") ? "" : "\n") + separator);
    }
}
