package tn.fss.bustracker.client.planning;

import tn.fss.bustracker.client.ServiceLocator;
import tn.fss.bustracker.common.model.Reseau;
import tn.fss.bustracker.common.model.Trajet;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingWorker;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;

/**
 * Planificateur de trajet : appel RMI chercherTrajet(depart, arrivee).
 */
public class TrajetPanel extends JPanel {

    private final JComboBox<String> comboDepart = new JComboBox<>();
    private final JComboBox<String> comboArrivee = new JComboBox<>();
    private final JTextArea resultat = new JTextArea();

    public TrajetPanel() {
        super(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        for (String a : Reseau.getNomsArrets()) {
            comboDepart.addItem(a);
            comboArrivee.addItem(a);
        }
        comboArrivee.setSelectedItem(Reseau.FSS);

        JButton inverser = new JButton("⇄");
        inverser.setToolTipText("Inverser départ et arrivée");
        inverser.addActionListener(e -> {
            Object d = comboDepart.getSelectedItem();
            comboDepart.setSelectedItem(comboArrivee.getSelectedItem());
            comboArrivee.setSelectedItem(d);
        });
        JButton chercher = new JButton("Chercher un trajet");
        chercher.addActionListener(e -> chercher());

        JPanel formulaire = new JPanel(new FlowLayout(FlowLayout.LEFT));
        formulaire.add(new JLabel("De :"));
        formulaire.add(comboDepart);
        formulaire.add(inverser);
        formulaire.add(new JLabel("À :"));
        formulaire.add(comboArrivee);
        formulaire.add(chercher);

        resultat.setEditable(false);
        resultat.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 15));
        JScrollPane scroll = new JScrollPane(resultat);
        scroll.setBorder(BorderFactory.createTitledBorder("Itinéraire"));

        add(formulaire, BorderLayout.NORTH);
        add(scroll, BorderLayout.CENTER);
    }

    private void chercher() {
        String depart = (String) comboDepart.getSelectedItem();
        String arrivee = (String) comboArrivee.getSelectedItem();
        resultat.setText("Recherche...");
        new SwingWorker<Trajet, Void>() {
            @Override
            protected Trajet doInBackground() throws Exception {
                return ServiceLocator.busService().chercherTrajet(depart, arrivee);
            }

            @Override
            protected void done() {
                try {
                    Trajet t = get();
                    StringBuilder sb = new StringBuilder();
                    sb.append(t.getDepart()).append("  →  ").append(t.getArrivee()).append('\n')
                            .append("Durée estimée : ").append(t.getDureeMinutes()).append(" min · ")
                            .append(t.getCorrespondances() == 0 ? "direct" : t.getCorrespondances() + " correspondance")
                            .append(" · lignes ").append(String.join(" + ", t.getLignes())).append("\n\n");
                    int n = 1;
                    for (String etape : t.getEtapes()) {
                        sb.append(n++).append(". ").append(etape).append('\n');
                    }
                    resultat.setText(sb.toString());
                } catch (Exception ex) {
                    resultat.setText("Aucun trajet : " + PlanningPanel.message(ex));
                }
            }
        }.execute();
    }
}
