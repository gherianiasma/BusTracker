package tn.fss.bustracker.ecran;

import tn.fss.bustracker.common.model.Reseau;

import javax.swing.SwingUtilities;
import java.awt.Frame;

/**
 * Lance l'écran d'un arrêt.
 *
 * <pre>
 * java -jar ecran-arret.jar ["Nom de l'arrêt"] [--plein-ecran]
 * </pre>
 * Par défaut : l'arrêt « Faculté des Sciences ». Hôtes : -Djms.url=... et -Drmi.host=...
 */
public final class EcranArretApp {

    private EcranArretApp() {
    }

    public static void main(String[] args) {
        String arret = Reseau.FSS;
        boolean pleinEcran = false;
        for (String a : args) {
            if ("--plein-ecran".equals(a)) {
                pleinEcran = true;
            } else {
                arret = a;
            }
        }
        if (Reseau.lignesDesservant(arret).isEmpty()) {
            System.err.println("Arrêt inconnu : " + arret);
            System.err.println("Arrêts du réseau : " + String.join(", ", Reseau.getNomsArrets()));
            System.exit(1);
        }
        // un serveur central arrêté ne doit pas bloquer l'écran plusieurs minutes
        System.setProperty("sun.rmi.transport.connectionTimeout", "2000");
        System.setProperty("sun.rmi.transport.tcp.responseTimeout", "4000");

        final String nom = arret;
        final boolean plein = pleinEcran;
        SwingUtilities.invokeLater(() -> {
            EcranArretFrame f = new EcranArretFrame(nom);
            if (plein) {
                f.setExtendedState(Frame.MAXIMIZED_BOTH);
            }
            f.setVisible(true);
            f.demarrer();
        });
    }
}
