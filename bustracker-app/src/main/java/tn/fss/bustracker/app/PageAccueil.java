package tn.fss.bustracker.app;

import tn.fss.bustracker.simulator.Simulateur;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Page d'accueil : état de chaque serveur (voyant), démarrage/arrêt individuel
 * et rappel de l'architecture (quelle technologie fait quoi).
 */
public class PageAccueil extends JPanel {

    static final Color VERT = new Color(0x2E7D32);
    static final Color ORANGE = new Color(0xEF6C00);
    static final Color ROUGE = new Color(0xC62828);
    static final Color GRIS = new Color(0x9E9E9E);

    private final Systeme systeme;
    private final List<Runnable> rafraichissements = new ArrayList<>();

    public PageAccueil(Systeme systeme, Consumer<ServiceProcessus> voirJournal) {
        super(new BorderLayout());
        this.systeme = systeme;
        setBorder(BorderFactory.createEmptyBorder(22, 26, 22, 26));

        JLabel titre = new JLabel("Tableau de bord du système");
        titre.setFont(titre.getFont().deriveFont(Font.BOLD, 24f));
        JLabel sousTitre = new JLabel("Tous les composants de BusTracker FSS, pilotés depuis une seule application.");
        sousTitre.setForeground(new Color(0x5F6B7A));
        JPanel entete = new JPanel(new GridLayout(0, 1, 0, 4));
        entete.setOpaque(false);
        entete.add(titre);
        entete.add(sousTitre);
        int jdk = Runtime.version().feature();
        if (jdk >= 22) {
            String remplacement = ServiceProcessus.javaDeRemplacement();
            JLabel alerte = new JLabel(remplacement != null
                    ? "ℹ Application sur JDK " + jdk + " : les serveurs sont lancés avec " + remplacement + " (CORBA exige un JDK 17)."
                    : "⚠ JDK " + jdk + " détecté et aucun JDK 17 trouvé : le serveur CORBA plante à partir du JDK 22. "
                    + "Installez un JDK 17 ou définissez JAVA17_HOME.");
            alerte.setForeground(remplacement != null ? new Color(0x5F6B7A) : ROUGE);
            entete.add(alerte);
        }
        entete.setBorder(BorderFactory.createEmptyBorder(0, 0, 18, 0));

        JPanel cartes = new JPanel(new GridLayout(0, 2, 14, 14));
        cartes.setOpaque(false);
        for (ServiceProcessus s : systeme.getServices()) {
            cartes.add(carteService(s, voirJournal));
        }
        cartes.add(carteSimulateur());

        JPanel centre = new JPanel(new BorderLayout(0, 18));
        centre.setOpaque(false);
        centre.add(cartes, BorderLayout.NORTH);
        centre.add(architecture(), BorderLayout.CENTER);

        JScrollPane scroll = new JScrollPane(centre);
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        add(entete, BorderLayout.NORTH);
        add(scroll, BorderLayout.CENTER);

        new Timer(1000, e -> rafraichissements.forEach(Runnable::run)).start();
    }

    private JPanel carte() {
        JPanel p = new JPanel(new BorderLayout(10, 6));
        p.setBackground(Color.WHITE);
        p.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0xE3E8EF), 1, true),
                BorderFactory.createEmptyBorder(12, 14, 12, 14)));
        return p;
    }

    private JPanel carteService(ServiceProcessus s, Consumer<ServiceProcessus> voirJournal) {
        JPanel p = carte();
        Voyant voyant = new Voyant();
        JLabel nom = new JLabel(s.getNom());
        nom.setFont(nom.getFont().deriveFont(Font.BOLD, 14f));
        JLabel desc = new JLabel(s.getDescription());
        desc.setForeground(new Color(0x5F6B7A));
        JLabel etat = new JLabel();

        JButton bouton = new JButton();
        JButton journal = new JButton("Journal");
        journal.addActionListener(e -> voirJournal.accept(s));
        bouton.addActionListener(e -> new Thread(() -> {
            try {
                if (s.estVivant()) {
                    s.arreter();
                } else {
                    s.demarrer();
                }
            } catch (Exception ex) {
                System.err.println(ex.getMessage());
            }
        }, "action-" + s.getNom()).start());

        JPanel textes = new JPanel(new GridLayout(0, 1));
        textes.setOpaque(false);
        textes.add(nom);
        textes.add(desc);
        textes.add(etat);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        actions.setOpaque(false);
        actions.add(journal);
        actions.add(bouton);

        p.add(voyant, BorderLayout.WEST);
        p.add(textes, BorderLayout.CENTER);
        p.add(actions, BorderLayout.SOUTH);

        rafraichissements.add(() -> {
            ServiceProcessus.Etat e = s.getEtat();
            switch (e) {
                case ACTIF:
                    voyant.setCouleur(VERT);
                    etat.setText("En marche");
                    break;
                case DEMARRAGE:
                    voyant.setCouleur(ORANGE);
                    etat.setText("Démarrage...");
                    break;
                case ERREUR:
                    voyant.setCouleur(ROUGE);
                    etat.setText("Arrêté sur erreur (voir le journal)");
                    break;
                default:
                    voyant.setCouleur(GRIS);
                    etat.setText("Arrêté");
            }
            etat.setForeground(voyant.couleur);
            bouton.setText(s.estVivant() ? "Arrêter" : "Démarrer");
        });
        return p;
    }

    private JPanel carteSimulateur() {
        JPanel p = carte();
        Voyant voyant = new Voyant();
        JLabel nom = new JLabel("Bus simulés");
        nom.setFont(nom.getFont().deriveFont(Font.BOLD, 14f));
        JLabel desc = new JLabel("Un thread par bus · position envoyée en UDP toutes les 2 s");
        desc.setForeground(new Color(0x5F6B7A));
        JLabel etat = new JLabel();
        JPanel textes = new JPanel(new GridLayout(0, 1));
        textes.setOpaque(false);
        textes.add(nom);
        textes.add(desc);
        textes.add(etat);
        p.add(voyant, BorderLayout.WEST);
        p.add(textes, BorderLayout.CENTER);
        rafraichissements.add(() -> {
            Simulateur s = systeme.getSimulateur();
            voyant.setCouleur(s == null ? GRIS : VERT);
            etat.setText(s == null ? "Arrêtés" : s.getBus().size() + " bus en circulation");
            etat.setForeground(voyant.couleur);
        });
        return p;
    }

    private JPanel architecture() {
        JPanel p = carte();
        JLabel t = new JLabel("Architecture : qui fait quoi");
        t.setFont(t.getFont().deriveFont(Font.BOLD, 15f));
        JLabel texte = new JLabel("<html><table cellpadding='3'>"
                + "<tr><td><b>Sockets UDP</b></td><td>les bus envoient leur position (datagramme) ; découverte du serveur par broadcast</td></tr>"
                + "<tr><td><b>Sockets TCP</b></td><td>chat multi-thread entre étudiants et support, salons par ligne</td></tr>"
                + "<tr><td><b>JMS Topics</b></td><td>diffusion des positions (topic.bus.Lx), perturbations, supervision (topic.admin)</td></tr>"
                + "<tr><td><b>JMS Queues</b></td><td>incidents des chauffeurs et signalements des étudiants (persistants, prioritaires)</td></tr>"
                + "<tr><td><b>RMI + JNDI</b></td><td>serveur central : prochains passages, alertes par callback, itinéraire, statistiques</td></tr>"
                + "<tr><td><b>CORBA</b></td><td>service des horaires (Planning.idl, ORB, POA, Naming) interrogé par le serveur central</td></tr>"
                + "</table></html>");
        p.add(t, BorderLayout.NORTH);
        p.add(texte, BorderLayout.CENTER);
        return p;
    }

    /** Pastille colorée indiquant l'état d'un composant. */
    static final class Voyant extends JPanel {
        private Color couleur = GRIS;

        Voyant() {
            setOpaque(false);
            setPreferredSize(new Dimension(18, 18));
        }

        void setCouleur(Color c) {
            if (!c.equals(couleur)) {
                couleur = c;
                repaint();
            }
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0;
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(couleur);
            g.fillOval(2, 4, 14, 14);
        }
    }
}
