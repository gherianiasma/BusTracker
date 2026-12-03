package tn.fss.bustracker.positions;

import tn.fss.bustracker.common.config.Ports;

import javax.swing.SwingUtilities;
import java.net.SocketException;

/**
 * Serveur de positions : reçoit les positions des bus en UDP.
 *
 * <pre>
 *   java -jar position-server.jar [--console]
 * </pre>
 */
public final class ServeurPositionsApp {

    private ServeurPositionsApp() {
    }

    public static void main(String[] args) {
        boolean console = false;
        for (String a : args) {
            if ("--console".equals(a)) {
                console = true;
            }
        }

        RegistrePositions registre = new RegistrePositions();
        ReceptionUdp reception = new ReceptionUdp(Ports.UDP_POSITIONS, registre);
        try {
            reception.ouvrir();
        } catch (SocketException e) {
            System.err.println("Port UDP " + Ports.UDP_POSITIONS + " indisponible : " + e.getMessage());
            System.exit(1);
            return;
        }
        reception.start();
        Runtime.getRuntime().addShutdownHook(new Thread(reception::arreter, "arret-serveur"));

        if (!console) {
            SwingUtilities.invokeLater(() -> new ServeurFrame(registre,
                    () -> reception.getRecus() + " datagrammes reçus, "
                            + reception.getInvalides() + " invalides").setVisible(true));
        }
    }
}
