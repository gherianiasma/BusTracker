package tn.fss.bustracker.ecran;

import tn.fss.bustracker.common.jms.AbonnementTopicsBus;
import tn.fss.bustracker.common.model.Ligne;
import tn.fss.bustracker.common.model.Passage;
import tn.fss.bustracker.common.model.Perturbation;
import tn.fss.bustracker.common.model.Position;
import tn.fss.bustracker.common.model.Reseau;

import javax.jms.JMSException;
import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Écran d'affichage installé à un arrêt : prochains passages et perturbations.
 *
 * <ul>
 *   <li>Passages : demandés au serveur central par RMI toutes les 5 s ; s'il ne répond
 *       pas, l'écran les estime lui-même à partir des positions JMS (mode dégradé).</li>
 *   <li>Positions : abonnement aux seuls topics des lignes qui desservent l'arrêt.</li>
 *   <li>Perturbations : bandeau défilant en bas de l'écran (10 dernières minutes).</li>
 * </ul>
 */
public class EcranArretFrame extends JFrame implements AbonnementTopicsBus.Ecouteur {

    private static final int NB_LIGNES_AFFICHEES = 6;
    private static final long PERIODE_RAFRAICHISSEMENT_MS = 5000;
    private static final long DUREE_PERTURBATION_MS = 10 * 60 * 1000L;
    private static final DateTimeFormatter HORLOGE = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final Color FOND = new Color(0x101820);
    private static final Color AMBRE = new Color(0xFFB300);
    private static final Font POLICE = new Font(Font.SANS_SERIF, Font.BOLD, 30);

    private final String arret;
    private final Set<String> lignesDesservies = new LinkedHashSet<>();
    private final AbonnementTopicsBus abonnement = new AbonnementTopicsBus(this);
    private final EstimateurLocal estimateur = new EstimateurLocal();
    private final SourceRmi rmi = new SourceRmi();

    private final JLabel horloge = new JLabel();
    private final JLabel source = new JLabel();
    private final LignePassage[] lignes = new LignePassage[NB_LIGNES_AFFICHEES];
    private final Bandeau bandeau = new Bandeau();
    /** perturbations récentes (EDT uniquement) */
    private final List<Perturbation> perturbations = new ArrayList<>();
    private boolean rafraichissementEnCours;

    public EcranArretFrame(String arret) {
        super("BusTracker FSS - Arrêt " + arret);
        this.arret = arret;
        for (Ligne l : Reseau.lignesDesservant(arret)) {
            lignesDesservies.add(l.getCode());
        }

        JPanel racine = new JPanel(new BorderLayout());
        racine.setBackground(FOND);

        JPanel entete = new JPanel(new BorderLayout());
        entete.setOpaque(false);
        entete.setBorder(BorderFactory.createEmptyBorder(16, 24, 8, 24));
        JLabel titre = texte("Arrêt " + arret, 40, Color.WHITE);
        entete.add(titre, BorderLayout.WEST);
        horloge.setFont(new Font(Font.MONOSPACED, Font.BOLD, 40));
        horloge.setForeground(AMBRE);
        entete.add(horloge, BorderLayout.EAST);
        JLabel sousTitre = texte("Lignes " + String.join(", ", lignesDesservies) + "  —  prochains passages", 18,
                new Color(0xB0BEC5));
        entete.add(sousTitre, BorderLayout.SOUTH);

        JPanel tableau = new JPanel(new GridLayout(NB_LIGNES_AFFICHEES + 1, 1, 0, 6));
        tableau.setOpaque(false);
        tableau.setBorder(BorderFactory.createEmptyBorder(8, 24, 8, 24));
        tableau.add(enTeteColonnes());
        for (int i = 0; i < lignes.length; i++) {
            lignes[i] = new LignePassage();
            tableau.add(lignes[i]);
        }

        JPanel pied = new JPanel(new BorderLayout());
        pied.setOpaque(false);
        source.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 14));
        source.setForeground(new Color(0x78909C));
        source.setBorder(BorderFactory.createEmptyBorder(0, 24, 4, 24));
        pied.add(source, BorderLayout.NORTH);
        pied.add(bandeau, BorderLayout.SOUTH);

        racine.add(entete, BorderLayout.NORTH);
        racine.add(tableau, BorderLayout.CENTER);
        racine.add(pied, BorderLayout.SOUTH);
        setContentPane(racine);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1100, 720);
        setLocationRelativeTo(null);

        new Timer(1000, e -> horloge.setText(LocalTime.now().format(HORLOGE))).start();
        new Timer((int) PERIODE_RAFRAICHISSEMENT_MS, e -> {
            majBandeau(); // retire les perturbations trop anciennes
            rafraichir();
        }).start();
        horloge.setText(LocalTime.now().format(HORLOGE));
        afficher(new ArrayList<>(), "Démarrage...");
        majBandeau();
    }

    /** Connexion JMS en arrière-plan, puis premier rafraîchissement. */
    public void demarrer() {
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws JMSException {
                abonnement.connecter();
                abonnement.abonnerSeulement(lignesDesservies);
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                } catch (Exception e) {
                    abonnement.close();
                    ajouterPerturbation(new Perturbation(Perturbation.Type.INFO, null, null,
                            "Informations en temps réel indisponibles (broker JMS injoignable)."));
                }
                rafraichir();
            }
        }.execute();
    }

    /** Demande les passages au serveur central ; à défaut, estimation locale. */
    private void rafraichir() {
        if (rafraichissementEnCours) {
            return;
        }
        rafraichissementEnCours = true;
        new SwingWorker<List<Passage>, Void>() {
            private String origine;

            @Override
            protected List<Passage> doInBackground() {
                try {
                    List<Passage> p = rmi.prochainsPassages(arret);
                    origine = "Source : serveur central (RMI)";
                    return p;
                } catch (Exception e) {
                    origine = "Source : estimation locale à partir des positions JMS (serveur central injoignable)";
                    return estimateur.prochainsPassages(arret, System.currentTimeMillis());
                }
            }

            @Override
            protected void done() {
                rafraichissementEnCours = false;
                try {
                    afficher(get(), origine);
                } catch (Exception e) {
                    afficher(new ArrayList<>(), "Erreur : " + e.getMessage());
                }
            }
        }.execute();
    }

    private void afficher(List<Passage> passages, String origine) {
        for (int i = 0; i < lignes.length; i++) {
            lignes[i].setPassage(i < passages.size() ? passages.get(i) : null);
        }
        if (passages.isEmpty()) {
            lignes[0].setMessage("Aucun bus annoncé pour le moment");
        }
        source.setText(origine + "  —  mise à jour " + LocalTime.now().format(HORLOGE));
    }

    // ------------------------------------------------------- messages JMS (threads JMS)

    @Override
    public void positionRecue(Position position) {
        estimateur.majPosition(position);
    }

    @Override
    public void perturbationRecue(Perturbation p) {
        if (p.getLigne() == null || lignesDesservies.contains(p.getLigne())) {
            SwingUtilities.invokeLater(() -> ajouterPerturbation(p));
        }
    }

    private void ajouterPerturbation(Perturbation p) {
        // un « service rétabli » remplace les alertes précédentes du même bus
        if (p.getIdBus() != null) {
            perturbations.removeIf(x -> p.getIdBus().equals(x.getIdBus()));
        }
        if (p.getType() != Perturbation.Type.RETABLI) {
            perturbations.add(p);
        }
        majBandeau();
    }

    private void majBandeau() {
        long limite = System.currentTimeMillis() - DUREE_PERTURBATION_MS;
        perturbations.removeIf(p -> p.getTimestamp() < limite);
        StringBuilder sb = new StringBuilder();
        for (Iterator<Perturbation> it = perturbations.iterator(); it.hasNext(); ) {
            sb.append("⚠ ").append(it.next().getMessage());
            if (it.hasNext()) {
                sb.append("     •     ");
            }
        }
        bandeau.setTexte(sb.length() == 0 ? "Trafic normal sur les lignes " + String.join(", ", lignesDesservies)
                : sb.toString(), sb.length() > 0);
    }

    // ------------------------------------------------------------------ composants

    private static JLabel texte(String s, int taille, Color c) {
        JLabel l = new JLabel(s);
        l.setFont(new Font(Font.SANS_SERIF, Font.BOLD, taille));
        l.setForeground(c);
        return l;
    }

    /** largeur relative des colonnes : ligne, direction, attente, affluence */
    private static final double[] POIDS_COLONNES = {0.12, 0.48, 0.18, 0.22};

    /** Ajoute les composants en colonnes, avec les mêmes largeurs pour l'en-tête et les lignes. */
    private static void colonnes(JPanel p, java.awt.Component... composants) {
        p.setLayout(new java.awt.GridBagLayout());
        for (int i = 0; i < composants.length; i++) {
            java.awt.GridBagConstraints c = new java.awt.GridBagConstraints();
            c.gridx = i;
            c.weightx = POIDS_COLONNES[i];
            c.weighty = 1;
            c.fill = java.awt.GridBagConstraints.BOTH;
            c.insets = new java.awt.Insets(0, 0, 0, 12);
            composants[i].setPreferredSize(new Dimension((int) (POIDS_COLONNES[i] * 700), 40));
            p.add(composants[i], c);
        }
    }

    private static JPanel enTeteColonnes() {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
        colonnes(p, texte("Ligne", 18, new Color(0x78909C)), texte("Direction", 18, new Color(0x78909C)),
                texte("Attente", 18, new Color(0x78909C)), texte("Affluence", 18, new Color(0x78909C)));
        return p;
    }

    /** Une ligne du tableau d'affichage. */
    private static final class LignePassage extends JPanel {
        private final JLabel ligne = new JLabel("", SwingConstants.CENTER);
        private final JLabel direction = texte("", 26, Color.WHITE);
        private final JLabel attente = texte("", 30, AMBRE);
        private final JLabel affluence = texte("", 22, Color.WHITE);

        LignePassage() {
            setBackground(new Color(0x1C2833));
            setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
            JPanel badge = new JPanel(new BorderLayout());
            badge.setOpaque(false);
            ligne.setFont(POLICE);
            ligne.setOpaque(true);
            ligne.setForeground(Color.WHITE);
            ligne.setPreferredSize(new Dimension(90, 50));
            badge.add(ligne, BorderLayout.WEST);
            colonnes(this, badge, direction, attente, affluence);
        }

        void setPassage(Passage p) {
            if (p == null) {
                ligne.setVisible(false);
                direction.setText("");
                attente.setText("");
                affluence.setText("");
                return;
            }
            Ligne l = Reseau.getLigne(p.getLigne());
            ligne.setVisible(true);
            ligne.setText(p.getLigne());
            ligne.setBackground(l != null ? Color.decode(l.getCouleur()) : Color.GRAY);
            String terminus = l != null ? l.getArrets().get(l.getArrets().size() - 1).getNom() : "?";
            String dir = terminus.equalsIgnoreCase(p.getArret()) ? "Terminus" : "→ " + terminus;
            direction.setText("<html>" + dir + " <font size=-1 color=#90A4AE>" + p.getIdBus() + "</font></html>");
            attente.setText(p.getMinutes() <= 0 ? "À l'approche" : p.getMinutes() + " min");
            int taux = p.getOccupation();
            affluence.setText(taux >= 80 ? "● Plein" : taux >= 50 ? "● Chargé" : "● Places libres");
            affluence.setForeground(taux >= 80 ? new Color(0xEF5350) : taux >= 50 ? new Color(0xFFA726)
                    : new Color(0x66BB6A));
        }

        void setMessage(String s) {
            ligne.setVisible(false);
            direction.setText(s);
        }
    }

    /** Bandeau défilant des perturbations. */
    private static final class Bandeau extends JPanel {
        private String texte = "";
        private boolean alerte;
        private int decalage;

        Bandeau() {
            setPreferredSize(new Dimension(100, 48));
            new Timer(30, e -> {
                decalage += 2;
                repaint();
            }).start();
        }

        void setTexte(String t, boolean alerte) {
            if (!t.equals(texte)) {
                texte = t;
                decalage = 0;
            }
            this.alerte = alerte;
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0;
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setColor(alerte ? new Color(0xB71C1C) : new Color(0x1B5E20));
            g.fillRect(0, 0, getWidth(), getHeight());
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 22));
            g.setColor(Color.WHITE);
            FontMetrics fm = g.getFontMetrics();
            int y = (getHeight() + fm.getAscent() - fm.getDescent()) / 2;
            int largeur = fm.stringWidth(texte);
            if (largeur <= getWidth() - 40) {
                g.drawString(texte, 20, y); // tient dans l'écran : pas de défilement
                return;
            }
            int cycle = largeur + getWidth();
            g.drawString(texte, getWidth() - decalage % cycle, y);
        }
    }
}
