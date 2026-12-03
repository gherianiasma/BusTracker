package tn.fss.bustracker.client.planning;

import tn.fss.bustracker.client.ServiceLocator;
import tn.fss.bustracker.common.model.Arret;
import tn.fss.bustracker.common.model.Ligne;
import tn.fss.bustracker.common.model.Reseau;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.util.List;

/**
 * Lien avec l'emploi du temps : l'étudiant indique l'heure de son cours et
 * le serveur central (RMI) interroge le service planning (CORBA) pour lui dire
 * quel bus prendre. Affiche aussi les horaires théoriques de l'arrêt.
 */
public class PlanningPanel extends JPanel {

    private final JComboBox<Ligne> comboLigne = new JComboBox<>();
    private final JComboBox<String> comboArret = new JComboBox<>();
    private final JTextField champHeure = new JTextField("08:30", 5);
    private final JTextArea conseil = new JTextArea(4, 50);
    private final DefaultListModel<String> modeleHoraires = new DefaultListModel<>();

    public PlanningPanel() {
        super(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        for (Ligne l : Reseau.getLignes()) {
            if (l.dessert(Reseau.FSS)) {
                comboLigne.addItem(l);
            }
        }
        comboLigne.addActionListener(e -> remplirArrets());
        remplirArrets();

        JButton boutonConseil = new JButton("Quel bus prendre ?");
        boutonConseil.addActionListener(e -> demanderConseil());
        JButton boutonHoraires = new JButton("Horaires de l'arrêt");
        boutonHoraires.addActionListener(e -> chargerHoraires());

        JPanel formulaire = new JPanel(new FlowLayout(FlowLayout.LEFT));
        formulaire.add(new JLabel("Ligne :"));
        formulaire.add(comboLigne);
        formulaire.add(new JLabel("Mon arrêt :"));
        formulaire.add(comboArret);
        formulaire.add(new JLabel("Début du cours :"));
        formulaire.add(champHeure);
        formulaire.add(boutonConseil);
        formulaire.add(boutonHoraires);

        conseil.setEditable(false);
        conseil.setLineWrap(true);
        conseil.setWrapStyleWord(true);
        conseil.setFont(conseil.getFont().deriveFont(Font.BOLD, 15f));
        conseil.setForeground(new Color(0x1B5E20));
        JScrollPane scrollConseil = new JScrollPane(conseil);
        scrollConseil.setBorder(BorderFactory.createTitledBorder("Conseil (planning CORBA)"));

        JList<String> listeHoraires = new JList<>(modeleHoraires);
        listeHoraires.setLayoutOrientation(JList.HORIZONTAL_WRAP);
        listeHoraires.setVisibleRowCount(-1);
        JScrollPane scrollHoraires = new JScrollPane(listeHoraires);
        scrollHoraires.setBorder(BorderFactory.createTitledBorder("Horaires théoriques"));

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, scrollConseil, scrollHoraires);
        split.setResizeWeight(0.35);

        add(formulaire, BorderLayout.NORTH);
        add(split, BorderLayout.CENTER);
    }

    private void remplirArrets() {
        comboArret.removeAllItems();
        Ligne l = (Ligne) comboLigne.getSelectedItem();
        if (l != null) {
            for (Arret a : l.getArrets()) {
                if (!a.getNom().equals(Reseau.FSS)) {
                    comboArret.addItem(a.getNom());
                }
            }
        }
    }

    private void demanderConseil() {
        Ligne l = (Ligne) comboLigne.getSelectedItem();
        String arret = (String) comboArret.getSelectedItem();
        String heure = champHeure.getText().trim();
        conseil.setText("Recherche...");
        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() throws Exception {
                return ServiceLocator.busService().conseilDepart(l.getCode(), arret, heure);
            }

            @Override
            protected void done() {
                try {
                    conseil.setText(get());
                } catch (Exception ex) {
                    conseil.setText("Impossible : " + message(ex));
                }
            }
        }.execute();
    }

    private void chargerHoraires() {
        Ligne l = (Ligne) comboLigne.getSelectedItem();
        String arret = (String) comboArret.getSelectedItem();
        modeleHoraires.clear();
        new SwingWorker<List<String>, Void>() {
            @Override
            protected List<String> doInBackground() throws Exception {
                return ServiceLocator.busService().horairesPrevus(l.getCode(), arret);
            }

            @Override
            protected void done() {
                try {
                    for (String h : get()) {
                        modeleHoraires.addElement(h);
                    }
                } catch (Exception ex) {
                    conseil.setText("Horaires indisponibles : " + message(ex));
                }
            }
        }.execute();
    }

    /** Message lisible : on remonte jusqu'à la cause d'origine de la RemoteException. */
    static String message(Throwable ex) {
        Throwable t = ex;
        while (t.getCause() != null) {
            t = t.getCause();
        }
        return t.getMessage();
    }
}
