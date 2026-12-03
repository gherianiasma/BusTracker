package tn.fss.bustracker.client.signalement;

import tn.fss.bustracker.common.model.Arret;
import tn.fss.bustracker.common.model.Ligne;
import tn.fss.bustracker.common.model.Reseau;
import tn.fss.bustracker.common.model.Signalement;
import tn.fss.bustracker.common.model.TypeSignalement;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

/**
 * Formulaire de signalement : bus non passé, surcharge, propreté...
 * Le signalement part dans queue.signalements et apparaît sur le tableau de bord admin.
 */
public class SignalementPanel extends JPanel {

    private final JTextField champNom = new JTextField(20);
    private final JComboBox<Ligne> comboLigne = new JComboBox<>();
    private final JComboBox<String> comboArret = new JComboBox<>();
    private final JComboBox<TypeSignalement> comboType = new JComboBox<>(TypeSignalement.values());
    private final JTextArea champMessage = new JTextArea(5, 30);
    private final JLabel retour = new JLabel(" ");

    public SignalementPanel() {
        super(new BorderLayout());
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        for (Ligne l : Reseau.getLignes()) {
            comboLigne.addItem(l);
        }
        comboLigne.addActionListener(e -> remplirArrets());
        remplirArrets();
        champMessage.setLineWrap(true);
        champMessage.setWrapStyleWord(true);

        JButton envoyer = new JButton("Envoyer le signalement");
        envoyer.addActionListener(e -> envoyer());

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4, 4, 4, 4);
        g.anchor = GridBagConstraints.WEST;
        g.fill = GridBagConstraints.HORIZONTAL;
        ajouter(form, g, 0, "Nom (facultatif) :", champNom);
        ajouter(form, g, 1, "Ligne :", comboLigne);
        ajouter(form, g, 2, "Arrêt :", comboArret);
        ajouter(form, g, 3, "Type :", comboType);
        ajouter(form, g, 4, "Message :", new JScrollPane(champMessage));
        g.gridx = 1;
        g.gridy = 5;
        form.add(envoyer, g);
        g.gridy = 6;
        form.add(retour, g);

        add(form, BorderLayout.NORTH);
    }

    private static void ajouter(JPanel p, GridBagConstraints g, int ligne, String libelle, java.awt.Component c) {
        g.gridx = 0;
        g.gridy = ligne;
        g.weightx = 0;
        p.add(new JLabel(libelle), g);
        g.gridx = 1;
        g.weightx = 1;
        p.add(c, g);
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

    private void envoyer() {
        Ligne l = (Ligne) comboLigne.getSelectedItem();
        Signalement s = new Signalement(champNom.getText().trim(), l.getCode(), (String) comboArret.getSelectedItem(),
                (TypeSignalement) comboType.getSelectedItem(), champMessage.getText().trim());
        retour.setForeground(Color.GRAY);
        retour.setText("Envoi...");
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                SignalementSender.envoyer(s);
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                    retour.setForeground(new Color(0x2E7D32));
                    retour.setText("✔ Merci, votre signalement a été transmis (réf. " + s.getId() + ").");
                    champMessage.setText("");
                } catch (Exception ex) {
                    retour.setForeground(Color.RED);
                    retour.setText("✘ Envoi impossible : broker ActiveMQ injoignable.");
                }
            }
        }.execute();
    }
}
