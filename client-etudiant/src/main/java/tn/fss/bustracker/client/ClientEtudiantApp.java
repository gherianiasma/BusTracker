package tn.fss.bustracker.client;

import tn.fss.bustracker.client.alertes.AlertePanel;
import tn.fss.bustracker.client.carte.CarteEnDirectPanel;
import tn.fss.bustracker.client.planning.PlanningPanel;
import tn.fss.bustracker.client.planning.TrajetPanel;
import tn.fss.bustracker.client.signalement.SignalementPanel;

import javax.swing.JFrame;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

/**
 * Client étudiant complet : carte en direct (JMS), alertes « Préviens-moi » (RMI),
 * horaires du cours (RMI → CORBA), itinéraire et signalements (JMS).
 *
 * <p>Prérequis : broker ActiveMQ (serveur de positions ou serveur central) pour la carte,
 * serveur central (RMI) pour les alertes. Hôtes configurables avec -Djms.url=... et -Drmi.host=...</p>
 */
public final class ClientEtudiantApp {

    private ClientEtudiantApp() {
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
                // look & feel par défaut
            }
            CarteEnDirectPanel carte = new CarteEnDirectPanel();
            JTabbedPane onglets = new JTabbedPane();
            onglets.addTab("Carte en direct", carte);
            onglets.addTab("Préviens-moi", new AlertePanel());
            onglets.addTab("Mon cours", new PlanningPanel());
            onglets.addTab("Itinéraire", new TrajetPanel());
            onglets.addTab("Signaler un problème", new SignalementPanel());

            JFrame f = new JFrame("BusTracker FSS - Client étudiant");
            f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            f.addWindowListener(new WindowAdapter() {
                @Override
                public void windowClosing(WindowEvent e) {
                    carte.close();
                }
            });
            f.setContentPane(onglets);
            f.setSize(1180, 760);
            f.setLocationRelativeTo(null);
            f.setVisible(true);
            carte.connecter();
        });
    }
}
