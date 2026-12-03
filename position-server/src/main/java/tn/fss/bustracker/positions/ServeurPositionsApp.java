package tn.fss.bustracker.positions;

import tn.fss.bustracker.common.config.Ports;

import javax.swing.SwingUtilities;
import java.net.SocketException;

/**
 * Serveur de positions : reçoit les positions des bus en UDP et les publie sur les
 * topics JMS (topic.bus.L1, L2, L3).
 *
 * <pre>
 *   java -jar position-server.jar [--embedded-broker] [--console]
 * </pre>
 * Le broker est cherché à l'adresse de Ports.brokerUrl() (modifiable avec -Djms.url=...).
 */
public final class ServeurPositionsApp {

    private ServeurPositionsApp() {
    }

    public static void main(String[] args) {
        boolean console = false;
        boolean brokerEmbarque = false;
        for (String a : args) {
            if ("--console".equals(a)) {
                console = true;
            } else if ("--embedded-broker".equals(a)) {
                brokerEmbarque = true;
            }
        }

        if (brokerEmbarque) {
            try {
                BrokerEmbarque.demarrer();
            } catch (Exception e) {
                Journal.erreur("démarrage du broker embarqué", e);
            }
        }

        PublicateurJms publicateur = new PublicateurJms();
        publicateur.connecter(); // en cas d'échec, une reconnexion sera retentée plus tard

        RegistrePositions registre = new RegistrePositions();
        ReceptionUdp reception = new ReceptionUdp(Ports.UDP_POSITIONS, registre);
        reception.ajouterSuite(publicateur::publierPosition);
        try {
            reception.ouvrir();
        } catch (SocketException e) {
            System.err.println("Port UDP " + Ports.UDP_POSITIONS + " indisponible : " + e.getMessage());
            System.exit(1);
            return;
        }
        reception.start();

        ReponseDecouverte decouverte = new ReponseDecouverte();
        try {
            decouverte.ouvrir();
            decouverte.start();
        } catch (SocketException e) {
            // pas bloquant : les bus peuvent toujours recevoir l'adresse en argument
            Journal.erreur("port de découverte indisponible", e);
        }

        SurveillanceBus surveillance = new SurveillanceBus(registre, publicateur::publierPerturbation);
        surveillance.demarrer();

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            surveillance.close();
            decouverte.arreter();
            reception.arreter();
            publicateur.close();
            BrokerEmbarque.arreter();
        }, "arret-serveur"));

        if (!console) {
            SwingUtilities.invokeLater(() -> new ServeurFrame(registre,
                    () -> reception.getRecus() + " datagrammes reçus   |   "
                            + publicateur.getPubliees() + " messages JMS publiés"
                            + (publicateur.estConnecte() ? "" : "   |   BROKER INJOIGNABLE")).setVisible(true));
        }
    }
}
