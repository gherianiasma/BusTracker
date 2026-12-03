package tn.fss.bustracker.client.carte;

import tn.fss.bustracker.common.jms.AbonnementTopicsBus;
import tn.fss.bustracker.common.model.Ligne;
import tn.fss.bustracker.common.model.Perturbation;
import tn.fss.bustracker.common.model.Position;
import tn.fss.bustracker.common.model.Reseau;

import javax.jms.JMSException;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Onglet « Carte en direct » du client étudiant.
 *
 * <p>Abonnement sélectif : chaque case cochée correspond à un abonnement au topic
 * topic.bus.Lx ; décocher une ligne ferme l'abonnement (le client ne reçoit plus
 * ses positions). Les perturbations (topic.perturbations) s'affichent à droite.</p>
 */
public class CarteEnDirectPanel extends JPanel implements AbonnementTopicsBus.Ecouteur, AutoCloseable {

    private static final int MAX_PERTURBATIONS = 100;
    private static final DateTimeFormatter HEURE = DateTimeFormatter.ofPattern("HH:mm:ss")
            .withZone(ZoneId.systemDefault());

    private final AbonnementTopicsBus abonnement = new AbonnementTopicsBus(this);
    private final CartePanel carte = new CartePanel();
    private final Map<String, JCheckBox> cases = new LinkedHashMap<>();
    private final DefaultListModel<Perturbation> perturbations = new DefaultListModel<>();
    private final JLabel statut = new JLabel();
    private final JButton boutonConnexion = new JButton("Se connecter");
    private long positionsRecues;

    public CarteEnDirectPanel() {
        super(new BorderLayout());

        JPanel barre = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        barre.add(new JLabel("Lignes suivies :"));
        for (Ligne l : Reseau.getLignes()) {
            JCheckBox c = new JCheckBox(l.getCode() + " " + l.getNom(), true);
            c.setForeground(Color.decode(l.getCouleur()).darker());
            c.addActionListener(e -> appliquerAbonnements());
            cases.put(l.getCode(), c);
            barre.add(c);
        }
        boutonConnexion.addActionListener(e -> connecter());
        barre.add(boutonConnexion);
        barre.add(statut);

        JList<Perturbation> liste = new JList<>(perturbations);
        liste.setCellRenderer(new RenduPerturbation());
        JScrollPane defilement = new JScrollPane(liste);
        defilement.setBorder(BorderFactory.createTitledBorder("Perturbations"));
        defilement.setPreferredSize(new Dimension(300, 200));

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, carte, defilement);
        split.setResizeWeight(0.75);

        add(barre, BorderLayout.NORTH);
        add(split, BorderLayout.CENTER);

        new Timer(1000, e -> majStatut()).start();
        majStatut();
    }

    /** Connexion au broker hors du thread Swing (elle peut prendre plusieurs secondes). */
    public void connecter() {
        boutonConnexion.setEnabled(false);
        statut.setText("Connexion au broker JMS...");
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws JMSException {
                abonnement.connecter();
                abonnement.abonnerSeulement(lignesCochees());
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                } catch (Exception e) {
                    abonnement.close();
                    Throwable cause = e.getCause() != null ? e.getCause() : e;
                    statut.setText("Broker injoignable : " + cause.getMessage());
                    statut.setForeground(Color.RED.darker());
                    boutonConnexion.setEnabled(true);
                    return;
                }
                majStatut();
            }
        }.execute();
    }

    private Set<String> lignesCochees() {
        Set<String> res = new LinkedHashSet<>();
        cases.forEach((code, c) -> {
            if (c.isSelected()) {
                res.add(code);
            }
        });
        return res;
    }

    private void appliquerAbonnements() {
        Set<String> lignes = lignesCochees();
        carte.setLignesVisibles(lignes);
        if (!abonnement.estConnecte()) {
            return;
        }
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws JMSException {
                abonnement.abonnerSeulement(lignes);
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                } catch (Exception e) {
                    statut.setText("Abonnement impossible : " + e.getMessage());
                }
            }
        }.execute();
    }

    private void majStatut() {
        if (!abonnement.estConnecte()) {
            if (boutonConnexion.isEnabled()) {
                statut.setText("Non connecté");
                statut.setForeground(Color.GRAY);
            }
            boutonConnexion.setVisible(true);
            return;
        }
        boutonConnexion.setVisible(false);
        statut.setForeground(new Color(0x2E7D32));
        statut.setText("Abonné à " + abonnement.lignesAbonnees().size() + " topic(s) — "
                + carte.getNombreBus() + " bus visibles — " + positionsRecues + " positions reçues");
    }

    // ------------------------------------------------------- messages JMS (threads JMS)

    @Override
    public void positionRecue(Position position) {
        SwingUtilities.invokeLater(() -> {
            positionsRecues++;
            carte.majPosition(position);
        });
    }

    @Override
    public void perturbationRecue(Perturbation perturbation) {
        SwingUtilities.invokeLater(() -> {
            perturbations.add(0, perturbation);
            if (perturbations.size() > MAX_PERTURBATIONS) {
                perturbations.remove(perturbations.size() - 1);
            }
        });
    }

    @Override
    public void erreur(Exception e) {
        SwingUtilities.invokeLater(() -> {
            statut.setText("Erreur JMS : " + e.getMessage());
            statut.setForeground(Color.RED.darker());
        });
    }

    @Override
    public void close() {
        abonnement.close();
    }

    /** Affichage d'une perturbation : heure, ligne, couleur selon le type. */
    private static final class RenduPerturbation extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                      boolean isSelected, boolean cellHasFocus) {
            Perturbation p = (Perturbation) value;
            String texte = "<html><small>" + HEURE.format(Instant.ofEpochMilli(p.getTimestamp()))
                    + (p.getLigne() != null ? " · " + p.getLigne() : "") + " · " + p.getType().getLibelle()
                    + "</small><br>" + echapper(p.getMessage()) + "</html>";
            super.getListCellRendererComponent(list, texte, index, isSelected, cellHasFocus);
            setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
            if (!isSelected) {
                switch (p.getType()) {
                    case HORS_LIGNE: setForeground(new Color(0xC62828)); break;
                    case IMMOBILE: setForeground(new Color(0xEF6C00)); break;
                    case RETABLI: setForeground(new Color(0x2E7D32)); break;
                    default: setForeground(Color.DARK_GRAY);
                }
            }
            return this;
        }

        private static String echapper(String s) {
            return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        }
    }
}
