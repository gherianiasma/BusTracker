package tn.fss.bustracker.positions;

import org.apache.activemq.broker.BrokerService;
import tn.fss.bustracker.common.config.Ports;

import java.io.IOException;
import java.net.ServerSocket;

/**
 * Broker ActiveMQ embarqué dans la JVM du serveur de positions (option --embedded-broker).
 * Pratique pour une démonstration sans installer ActiveMQ ; les messages persistants
 * (queue.incidents...) sont stockés dans activemq-data/ grâce à KahaDB.
 */
public final class BrokerEmbarque {

    private static BrokerService broker;

    private BrokerEmbarque() {
    }

    /** Démarre le broker, sauf si un broker écoute déjà sur le port 61616. */
    public static synchronized void demarrer() throws Exception {
        if (broker != null) {
            return;
        }
        if (portOccupe(Ports.ACTIVEMQ)) {
            Journal.info("Un broker écoute déjà sur le port " + Ports.ACTIVEMQ + " : broker embarqué non démarré");
            return;
        }
        BrokerService b = new BrokerService();
        b.setBrokerName("bustracker");
        b.setPersistent(true);
        b.setDataDirectory("activemq-data");
        b.setUseJmx(false);
        b.addConnector("tcp://0.0.0.0:" + Ports.ACTIVEMQ);
        b.start();
        b.waitUntilStarted();
        broker = b;
        Journal.info("Broker ActiveMQ embarqué démarré sur tcp://0.0.0.0:" + Ports.ACTIVEMQ);
    }

    public static synchronized void arreter() {
        if (broker != null) {
            try {
                broker.stop();
            } catch (Exception e) {
                Journal.erreur("arrêt du broker", e);
            }
            broker = null;
        }
    }

    private static boolean portOccupe(int port) {
        try (ServerSocket s = new ServerSocket(port)) {
            return false;
        } catch (IOException e) {
            return true;
        }
    }
}
