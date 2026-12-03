package tn.fss.bustracker.client.alertes;

import tn.fss.bustracker.client.planning.PlanningPanel;
import tn.fss.bustracker.client.planning.TrajetPanel;
import tn.fss.bustracker.client.signalement.SignalementPanel;

import javax.swing.JFrame;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * Lance les panneaux « services » du client étudiant (alertes, planning)
 * en attendant leur intégration dans le client complet avec la carte.
 * Prérequis : serveur central lancé (et serveur planning CORBA pour l'onglet Mon cours).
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
            JTabbedPane onglets = new JTabbedPane();
            onglets.addTab("Préviens-moi", new AlertePanel());
            onglets.addTab("Mon cours", new PlanningPanel());
            onglets.addTab("Itinéraire", new TrajetPanel());
            onglets.addTab("Signaler un problème", new SignalementPanel());

            JFrame f = new JFrame("BusTracker FSS - Espace étudiant");
            f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            f.setContentPane(onglets);
            f.setSize(860, 560);
            f.setLocationRelativeTo(null);
            f.setVisible(true);
        });
    }
}
