package tn.fss.bustracker.client.alertes;

import tn.fss.bustracker.client.ServiceLocator;
import tn.fss.bustracker.common.model.Arret;
import tn.fss.bustracker.common.model.Ligne;
import tn.fss.bustracker.common.model.Passage;
import tn.fss.bustracker.common.model.Reseau;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingWorker;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Toolkit;
import java.rmi.RemoteException;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

/**
 * Panneau « Préviens-moi » : l'étudiant choisit une ligne, un arrêt et un délai,
 * puis le serveur le rappelle (callback RMI) quand le bus approche.
 * Peut être intégré tel quel comme onglet dans le client étudiant.
 */
public class AlertePanel extends JPanel implements AlerteCallbackImpl.Ecouteur {

    private static final DateTimeFormatter HMS = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final JComboBox<Ligne> comboLigne = new JComboBox<>();
    private final JComboBox<String> comboArret = new JComboBox<>();
    private final JSpinner spinnerMinutes = new JSpinner(new SpinnerNumberModel(5, 1, 60, 1));
    private final DefaultListModel<String> modeleAlertes = new DefaultListModel<>();
    private final JList<String> listeAlertes = new JList<>(modeleAlertes);
    private final Map<String, Long> idsAlertes = new HashMap<>();
    private final JTextArea journal = new JTextArea();
    private AlerteCallbackImpl callback;

    public AlertePanel() {
        super(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        for (Ligne l : Reseau.getLignes()) {
            comboLigne.addItem(l);
        }
        comboLigne.addActionListener(e -> remplirArrets());
        remplirArrets();

        JButton boutonAlerte = new JButton("🔔 Préviens-moi");
        boutonAlerte.addActionListener(e -> creerAlerte());
        JButton boutonAnnuler = new JButton("Annuler l'alerte");
        boutonAnnuler.addActionListener(e -> annulerAlerte());

        JPanel formulaire = new JPanel(new FlowLayout(FlowLayout.LEFT));
        formulaire.add(new JLabel("Ligne :"));
        formulaire.add(comboLigne);
        formulaire.add(new JLabel("Arrêt :"));
        formulaire.add(comboArret);
        formulaire.add(new JLabel("Prévenir"));
        formulaire.add(spinnerMinutes);
        formulaire.add(new JLabel("min avant"));
        formulaire.add(boutonAlerte);

        JPanel panneauAlertes = new JPanel(new BorderLayout());
        panneauAlertes.setBorder(BorderFactory.createTitledBorder("Mes alertes actives"));
        panneauAlertes.add(new JScrollPane(listeAlertes), BorderLayout.CENTER);
        panneauAlertes.add(boutonAnnuler, BorderLayout.SOUTH);

        journal.setEditable(false);
        journal.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        JScrollPane scrollJournal = new JScrollPane(journal);
        scrollJournal.setBorder(BorderFactory.createTitledBorder("Notifications"));

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, panneauAlertes, scrollJournal);
        split.setResizeWeight(0.4);

        add(formulaire, BorderLayout.NORTH);
        add(split, BorderLayout.CENTER);
    }

    private void remplirArrets() {
        comboArret.removeAllItems();
        Ligne l = (Ligne) comboLigne.getSelectedItem();
        if (l != null) {
            for (Arret a : l.getArrets()) {
                comboArret.addItem(a.getNom());
            }
        }
    }

    /** Export paresseux de l'objet callback (une seule instance par client). */
    private AlerteCallbackImpl callback() throws RemoteException {
        if (callback == null) {
            callback = new AlerteCallbackImpl(this);
        }
        return callback;
    }

    private void creerAlerte() {
        Ligne ligne = (Ligne) comboLigne.getSelectedItem();
        String arret = (String) comboArret.getSelectedItem();
        int minutes = (Integer) spinnerMinutes.getValue();
        if (ligne == null || arret == null) {
            return;
        }
        // appel réseau hors du thread Swing
        new SwingWorker<Long, Void>() {
            @Override
            protected Long doInBackground() throws Exception {
                return ServiceLocator.busService().enregistrerAlerte(ligne.getCode(), arret, minutes, callback());
            }

            @Override
            protected void done() {
                try {
                    long id = get();
                    String libelle = "#" + id + "  " + ligne.getCode() + " → " + arret + " (" + minutes + " min avant)";
                    idsAlertes.put(libelle, id);
                    modeleAlertes.addElement(libelle);
                    log("Alerte enregistrée : " + libelle);
                } catch (Exception ex) {
                    ServiceLocator.reinitialiser();
                    erreur("Impossible d'enregistrer l'alerte", ex);
                }
            }
        }.execute();
    }

    private void annulerAlerte() {
        String libelle = listeAlertes.getSelectedValue();
        if (libelle == null) {
            return;
        }
        long id = idsAlertes.remove(libelle);
        modeleAlertes.removeElement(libelle);
        new SwingWorker<Boolean, Void>() {
            @Override
            protected Boolean doInBackground() throws Exception {
                return ServiceLocator.busService().annulerAlerte(id);
            }

            @Override
            protected void done() {
                try {
                    log(get() ? "Alerte #" + id + " annulée" : "Alerte #" + id + " déjà terminée");
                } catch (Exception ex) {
                    erreur("Annulation impossible", ex);
                }
            }
        }.execute();
    }

    // ------------------------------------------------------------ callbacks (déjà dans l'EDT)

    @Override
    public void busBientotLa(Passage p) {
        // le serveur supprime l'alerte déclenchée : on la retire aussi de la liste
        String cle = "  " + p.getLigne() + " → " + p.getArret() + " (";
        idsAlertes.keySet().removeIf(libelle -> {
            boolean declenchee = libelle.contains(cle);
            if (declenchee) {
                modeleAlertes.removeElement(libelle);
            }
            return declenchee;
        });
        String texte = "Le bus " + p.getIdBus() + " de la ligne " + p.getLigne() + " arrive à « " + p.getArret()
                + " » " + (p.getMinutes() <= 0 ? "maintenant" : "dans " + p.getMinutes() + " min")
                + " (occupation " + p.getOccupation() + " %)";
        log("🚌 " + texte);
        Toolkit.getDefaultToolkit().beep();
        JOptionPane.showMessageDialog(this, texte, "Votre bus arrive !", JOptionPane.INFORMATION_MESSAGE);
    }

    @Override
    public void perturbation(String ligne, String message) {
        log("⚠ Perturbation " + ligne + " : " + message);
    }

    private void log(String msg) {
        journal.append("[" + LocalTime.now().format(HMS) + "] " + msg + "\n");
        journal.setCaretPosition(journal.getDocument().getLength());
    }

    private void erreur(String titre, Exception ex) {
        Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
        log("Erreur : " + cause.getMessage());
        JOptionPane.showMessageDialog(this, titre + "\n" + cause.getMessage(), "Erreur", JOptionPane.ERROR_MESSAGE);
    }
}
