package sma;

import common.DataParser;
import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;

import java.util.Map;

/**
 * Comportamiento común de los agentes especialistas: esperan un REQUEST del
 * Decisor, procesan los datos y contestan con INFORM (resultado) o FAILURE (error).
 */
public abstract class SpecialistAgent extends Agent {
    private static final MessageTemplate REQUESTS = MessageTemplate.MatchPerformative(ACLMessage.REQUEST);

    /** Calcula el resultado a partir de los datos clave=valor recibidos. */
    protected abstract String process(Map<String, String> data);

    @Override
    protected void setup() {
        System.out.println("[" + getLocalName() + "] Agente listo, esperando solicitudes.");
        addBehaviour(new CyclicBehaviour(this) {
            @Override
            public void action() {
                ACLMessage request = myAgent.receive(REQUESTS);
                if (request == null) {
                    block();
                    return;
                }
                System.out.println("[" + getLocalName() + "] REQUEST recibido de "
                        + request.getSender().getLocalName() + ": " + request.getContent());
                ACLMessage reply = request.createReply();
                try {
                    reply.setContent(process(DataParser.parse(request.getContent())));
                    reply.setPerformative(ACLMessage.INFORM);
                } catch (RuntimeException e) {
                    reply.setContent(e.getMessage());
                    reply.setPerformative(ACLMessage.FAILURE);
                }
                myAgent.send(reply);
                System.out.println("[" + getLocalName() + "] Respuesta "
                        + ACLMessage.getPerformative(reply.getPerformative()) + " enviada.");
            }
        });
    }
}
