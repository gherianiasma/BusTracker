package tn.fss.bustracker.client.alertes;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * Lance le panneau d'alertes seul (en attendant son intégration dans le client complet).
 * Prérequis : serveur central lancé.
 */
public final class AlertesApp {

    private AlertesApp() {
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
                // look & feel par défaut
            }
            JFrame f = new JFrame("BusTracker FSS - Mes alertes");
            f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            f.setContentPane(new AlertePanel());
            f.setSize(780, 520);
            f.setLocationRelativeTo(null);
            f.setVisible(true);
        });
    }
}
