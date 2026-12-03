package tn.fss.bustracker.simulator;

import tn.fss.bustracker.common.config.Ports;

import javax.swing.SwingUtilities;
import java.net.InetSocketAddress;

/**
 * Point d'entrée du simulateur.
 *
 * <pre>
 *   java -jar bus-simulator.jar [hôte-serveur] [--bus N] [--console]
 * </pre>
 * Par défaut : serveur sur localhost, 2 bus par ligne, interface graphique.
 */
public final class SimulateurApp {

    private SimulateurApp() {
    }

    public static void main(String[] args) {
        String hote = "localhost";
        int busParLigne = 2;
        boolean console = false;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--bus":
                    busParLigne = Integer.parseInt(args[++i]);
                    break;
                case "--console":
                    console = true;
                    break;
                default:
                    hote = args[i];
            }
        }

        Simulateur simulateur = new Simulateur(new InetSocketAddress(hote, Ports.UDP_POSITIONS));
        simulateur.demarrerFlotte(busParLigne);
        Runtime.getRuntime().addShutdownHook(new Thread(simulateur::arreter, "arret-simulateur"));
        System.out.println(simulateur.getBus().size() + " bus démarrés, envoi des positions vers "
                + hote + ":" + Ports.UDP_POSITIONS);

        if (!console) {
            SwingUtilities.invokeLater(() -> new SimulateurFrame(simulateur).setVisible(true));
        }
    }
}
