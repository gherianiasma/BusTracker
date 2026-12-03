package tn.fss.bustracker.central.jms;

import org.apache.activemq.broker.BrokerService;
import org.apache.activemq.broker.region.policy.PolicyEntry;
import org.apache.activemq.broker.region.policy.PolicyMap;
import tn.fss.bustracker.common.config.Ports;

import java.util.Collections;

/**
 * Broker ActiveMQ embarqué : évite d'installer ActiveMQ pour la démo.
 * (Un ActiveMQ installé séparément sur le port 61616 fonctionne aussi.)
 *
 * - persistance KahaDB (dossier activemq-data) : les messages persistants
 *   de queue.incidents survivent à un redémarrage du broker ;
 * - priorités activées sur les queues : un ACCIDENT passe avant un BUS_PLEIN.
 */
public final class BrokerActiveMQ {

    private BrokerActiveMQ() {
    }

    public static BrokerService demarrer() throws Exception {
        BrokerService broker = new BrokerService();
        broker.setBrokerName("bustracker");
        broker.setPersistent(true);
        broker.setDataDirectory("activemq-data");
        broker.setUseJmx(false);

        PolicyEntry queues = new PolicyEntry();
        queues.setQueue(">");
        queues.setPrioritizedMessages(true);
        PolicyMap policies = new PolicyMap();
        policies.setPolicyEntries(Collections.singletonList(queues));
        broker.setDestinationPolicy(policies);

        broker.addConnector("tcp://0.0.0.0:" + Ports.ACTIVEMQ);
        broker.start();
        broker.waitUntilStarted();
        return broker;
    }

    public static void main(String[] args) throws Exception {
        BrokerService broker = demarrer();
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                broker.stop();
            } catch (Exception e) {
                System.err.println("Arrêt du broker : " + e.getMessage());
            }
        }));
        System.out.println("Broker ActiveMQ démarré sur tcp://localhost:" + Ports.ACTIVEMQ);
        broker.waitUntilStopped();
    }
}
