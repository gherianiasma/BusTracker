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
 * Sans hôte, le serveur de positions est cherché automatiquement par broadcast UDP.
 * Par défaut : 2 bus par ligne, avec interface graphique.
 */
public final class SimulateurApp {

    private static final long PAUSE_ENTRE_RECHERCHES_MS = 3000;

    private SimulateurApp() {
    }

    public static void main(String[] args) {
        String hote = null;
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

        InetSocketAddress adresse = hote == null ? null : new InetSocketAddress(hote, Ports.UDP_POSITIONS);
        Simulateur simulateur = new Simulateur(adresse);
        simulateur.demarrerFlotte(busParLigne);
        Runtime.getRuntime().addShutdownHook(new Thread(simulateur::arreter, "arret-simulateur"));
        System.out.println(simulateur.getBus().size() + " bus démarrés");

        if (adresse == null) {
            lancerDecouverte(simulateur);
        } else {
            System.out.println("Envoi des positions vers " + hote + ":" + Ports.UDP_POSITIONS);
        }

        if (!console) {
            SwingUtilities.invokeLater(() -> new SimulateurFrame(simulateur).setVisible(true));
        }
    }

    /** Cherche le serveur en tâche de fond jusqu'à ce qu'il réponde. */
    private static void lancerDecouverte(Simulateur simulateur) {
        Thread t = new Thread(() -> {
            System.out.println("Recherche du serveur de positions par broadcast UDP...");
            while (simulateur.getServeur() == null && !Thread.currentThread().isInterrupted()) {
                InetSocketAddress trouve = DecouverteServeur.chercher();
                if (trouve != null) {
                    simulateur.setServeur(trouve);
                    System.out.println("Serveur trouvé : " + trouve.getHostString() + ":" + trouve.getPort());
                    return;
                }
                try {
                    Thread.sleep(PAUSE_ENTRE_RECHERCHES_MS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }, "decouverte-serveur");
        t.setDaemon(true);
        t.start();
    }
}
