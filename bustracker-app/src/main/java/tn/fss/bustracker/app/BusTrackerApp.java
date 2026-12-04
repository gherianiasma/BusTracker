package tn.fss.bustracker.app;

import com.formdev.flatlaf.FlatLightLaf;
import tn.fss.bustracker.admin.AdminDashboard;
import tn.fss.bustracker.chat.ChatFrame;
import tn.fss.bustracker.chauffeur.ChauffeurApp;
import tn.fss.bustracker.client.alertes.AlertePanel;
import tn.fss.bustracker.client.carte.CarteEnDirectPanel;
import tn.fss.bustracker.client.planning.PlanningPanel;
import tn.fss.bustracker.client.planning.TrajetPanel;
import tn.fss.bustracker.client.signalement.SignalementPanel;
import tn.fss.bustracker.common.config.Ports;
import tn.fss.bustracker.common.model.Reseau;
import tn.fss.bustracker.ecran.EcranArretFrame;
import tn.fss.bustracker.simulator.Simulateur;
import tn.fss.bustracker.simulator.SimulateurFrame;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Application unique de BusTracker FSS : un clic démarre tous les serveurs,
 * et toutes les interfaces (étudiant, écran d'arrêt, chauffeur, supervision, chat, simulateur)
 * sont réunies dans une seule fenêtre, avec une navigation latérale comme sur un site web.
 */
public class BusTrackerApp extends JFrame {

    private static final Color FOND_MENU = new Color(0x1B2638);
    private static final Color MENU_ACTIF = new Color(0x2F6FED);
    private static final Color MENU_SURVOL = new Color(0x263449);
    private static final Color TEXTE_MENU = new Color(0xC9D3E0);
    private static final String ATTENTE = "Cette interface se connecte aux serveurs. "
            + "Démarre le système (un seul clic) pour l'utiliser.";

    private final Systeme systeme = new Systeme();
    private final CardLayout cartes = new CardLayout();
    private final JPanel contenu = new JPanel(cartes);
    private final Map<String, JLabel> entreesMenu = new LinkedHashMap<>();
    private final Map<String, PageIntegree> pagesIntegrees = new LinkedHashMap<>();
    private final List<Runnable> nettoyages = new ArrayList<>();
    private final JLabel statut = new JLabel("Système arrêté");
    private final JButton boutonDemarrer = new JButton("▶  Tout démarrer");
    private final JButton boutonArreter = new JButton("■  Tout arrêter");
    private PageJournaux journaux;
    private String pageCourante;

    public BusTrackerApp() {
        super("BusTracker FSS — application unique");
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                quitter();
            }
        });

        journaux = new PageJournaux(systeme);
        ajouterPage("accueil", "🏠  Tableau de bord", new PageAccueil(systeme, s -> {
            journaux.montrer(s);
            naviguer("journaux");
        }));
        ajouterPageIntegree("etudiant", "🎓  Espace étudiant",
                "Carte des bus en direct, alerte « Préviens-moi », conseil pour arriver à l'heure, itinéraire et signalements.",
                this::espaceEtudiant);
        ajouterPageIntegree("ecran", "🚏  Écran d'arrêt",
                "Panneau d'affichage de l'arrêt « " + Reseau.FSS + " » : prochains passages et perturbations.",
                () -> {
                    EcranArretFrame f = new EcranArretFrame(Reseau.FSS);
                    f.demarrer();
                    return PageIntegree.contenuDe(f);
                });
        ajouterPageIntegree("chauffeur", "🚌  Chauffeur",
                "Le chauffeur déclare un incident (panne, retard, accident) : il part dans la queue JMS des incidents.",
                () -> {
                    ChauffeurApp f = new ChauffeurApp();
                    f.connecter();
                    return PageIntegree.contenuDe(f);
                });
        ajouterPageIntegree("admin", "📊  Supervision",
                "Tableau de bord de l'administrateur : flotte, incidents, signalements, statistiques et messages diffusés.",
                () -> {
                    AdminDashboard f = new AdminDashboard();
                    f.connecter();
                    return PageIntegree.contenuDe(f);
                });
        ajouterPageIntegree("chat", "💬  Chat",
                "Messagerie instantanée en TCP : un salon par ligne, les perturbations y sont annoncées automatiquement.",
                () -> {
                    ChatFrame f = new ChatFrame("localhost", Ports.TCP_CHAT);
                    JComponent c = PageIntegree.contenuDe(f);
                    SwingUtilities.invokeLater(f::connecter);
                    return c;
                });
        ajouterPageIntegree("simulateur", "🛰  Bus simulés",
                "Panneau de contrôle des bus simulés : ajouter un bus, mettre en panne, ralentir...",
                () -> {
                    Simulateur s = systeme.getSimulateur();
                    if (s == null) {
                        throw new IllegalStateException("les bus simulés ne sont pas démarrés");
                    }
                    return PageIntegree.contenuDe(new SimulateurFrame(s));
                });
        ajouterPage("journaux", "📜  Journaux", journaux);

        JPanel racine = new JPanel(new BorderLayout());
        racine.add(entete(), BorderLayout.NORTH);
        racine.add(menu(), BorderLayout.WEST);
        racine.add(contenu, BorderLayout.CENTER);
        setContentPane(racine);

        boutonDemarrer.addActionListener(e -> demarrerSysteme());
        boutonArreter.addActionListener(e -> arreterSysteme());
        new Timer(1000, e -> majBoutons()).start();
        majBoutons();

        setSize(1360, 860);
        setMinimumSize(new Dimension(1100, 700));
        setLocationRelativeTo(null);
        naviguer("accueil");
    }

    // ------------------------------------------------------------------ construction

    private JComponent espaceEtudiant() {
        JTabbedPane onglets = new JTabbedPane();
        CarteEnDirectPanel carte = new CarteEnDirectPanel();
        carte.connecter();
        nettoyages.add(carte::close);
        onglets.addTab("Carte en direct", carte);
        onglets.addTab("Préviens-moi", new AlertePanel());
        onglets.addTab("Mon cours", new PlanningPanel());
        onglets.addTab("Itinéraire", new TrajetPanel());
        onglets.addTab("Signaler un problème", new SignalementPanel());
        return onglets;
    }

    private JPanel entete() {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(Color.WHITE);
        p.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(0xE3E8EF)),
                BorderFactory.createEmptyBorder(10, 18, 10, 18)));

        JLabel logo = new JLabel("🚍  BusTracker FSS");
        logo.setFont(logo.getFont().deriveFont(Font.BOLD, 20f));
        logo.setForeground(new Color(0x1B2638));
        JLabel slogan = new JLabel("   Suivi des bus de la Faculté des Sciences de Sfax en temps réel");
        slogan.setForeground(new Color(0x5F6B7A));
        JPanel gauche = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        gauche.setOpaque(false);
        gauche.add(logo);
        gauche.add(slogan);

        boutonDemarrer.setBackground(new Color(0x2E7D32));
        boutonDemarrer.setForeground(Color.WHITE);
        boutonDemarrer.setFont(boutonDemarrer.getFont().deriveFont(Font.BOLD));
        boutonArreter.setBackground(new Color(0xC62828));
        boutonArreter.setForeground(Color.WHITE);
        boutonArreter.setFont(boutonArreter.getFont().deriveFont(Font.BOLD));
        statut.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 10));
        JPanel droite = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        droite.setOpaque(false);
        droite.add(statut);
        droite.add(boutonDemarrer);
        droite.add(boutonArreter);

        p.add(gauche, BorderLayout.WEST);
        p.add(droite, BorderLayout.EAST);
        return p;
    }

    private JPanel menu() {
        JPanel m = new JPanel();
        m.setLayout(new BoxLayout(m, BoxLayout.Y_AXIS));
        m.setBackground(FOND_MENU);
        m.setPreferredSize(new Dimension(220, 0));
        m.setBorder(BorderFactory.createEmptyBorder(14, 0, 14, 0));
        JLabel section = new JLabel("  NAVIGATION");
        section.setForeground(new Color(0x7D8AA0));
        section.setFont(section.getFont().deriveFont(Font.BOLD, 11f));
        section.setBorder(BorderFactory.createEmptyBorder(0, 12, 10, 0));
        m.add(section);
        for (Map.Entry<String, JLabel> e : entreesMenu.entrySet()) {
            m.add(e.getValue());
        }
        m.add(Box.createVerticalGlue());
        JLabel pied = new JLabel("<html><center>Mini-projet DAR<br>FSS 2025-2026</center></html>", SwingConstants.CENTER);
        pied.setForeground(new Color(0x7D8AA0));
        pied.setAlignmentX(0f);
        pied.setMaximumSize(new Dimension(Integer.MAX_VALUE, 50));
        m.add(pied);
        return m;
    }

    private void ajouterPage(String id, String libelle, JComponent page) {
        contenu.add(page, id);
        JLabel entree = new JLabel(libelle);
        entree.setOpaque(true);
        entree.setBackground(FOND_MENU);
        entree.setForeground(TEXTE_MENU);
        entree.setFont(entree.getFont().deriveFont(14f));
        entree.setBorder(BorderFactory.createEmptyBorder(11, 22, 11, 10));
        entree.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        entree.setAlignmentX(0f);
        entree.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        entree.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                naviguer(id);
            }

            @Override
            public void mouseEntered(MouseEvent e) {
                if (!id.equals(pageCourante)) {
                    entree.setBackground(MENU_SURVOL);
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                if (!id.equals(pageCourante)) {
                    entree.setBackground(FOND_MENU);
                }
            }
        });
        entreesMenu.put(id, entree);
    }

    private void ajouterPageIntegree(String id, String libelle, String explication, Supplier<JComponent> fabrique) {
        String titre = libelle.substring(libelle.indexOf(' ')).trim();
        PageIntegree page = new PageIntegree(titre, explication + "<br><br>" + ATTENTE,
                fabrique, systeme::estDemarre, this::demarrerSysteme);
        pagesIntegrees.put(id, page);
        ajouterPage(id, libelle, page);
    }

    // ------------------------------------------------------------------ navigation et actions

    private void naviguer(String id) {
        pageCourante = id;
        entreesMenu.forEach((cle, l) -> {
            boolean actif = cle.equals(id);
            l.setBackground(actif ? MENU_ACTIF : FOND_MENU);
            l.setForeground(actif ? Color.WHITE : TEXTE_MENU);
        });
        PageIntegree p = pagesIntegrees.get(id);
        if (p != null) {
            p.afficher();
        }
        cartes.show(contenu, id);
    }

    private void demarrerSysteme() {
        if (systeme.estEnCours()) {
            return;
        }
        boutonDemarrer.setEnabled(false);
        new SwingWorker<Void, String>() {
            @Override
            protected Void doInBackground() throws Exception {
                systeme.demarrerTout(this::publish);
                return null;
            }

            @Override
            protected void process(List<String> etapes) {
                statut.setText(etapes.get(etapes.size() - 1));
            }

            @Override
            protected void done() {
                try {
                    get();
                    statut.setText("✔ Système démarré");
                    naviguer(pageCourante); // la page ouverte se connecte tout de suite
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    statut.setText("Échec du démarrage");
                    JOptionPane.showMessageDialog(BusTrackerApp.this,
                            "Le démarrage a échoué : " + cause.getMessage(),
                            "BusTracker FSS", JOptionPane.ERROR_MESSAGE);
                }
                majBoutons();
            }
        }.execute();
    }

    private void arreterSysteme() {
        boutonArreter.setEnabled(false);
        statut.setText("Arrêt en cours...");
        nettoyer();
        pagesIntegrees.values().forEach(p -> p.reinitialiser(ATTENTE));
        new Thread(() -> {
            systeme.arreterTout();
            SwingUtilities.invokeLater(() -> {
                statut.setText("Système arrêté");
                majBoutons();
            });
        }, "arret-systeme").start();
    }

    private void nettoyer() {
        for (Runnable r : nettoyages) {
            try {
                r.run();
            } catch (RuntimeException ignored) {
                // l'interface était peut-être déjà déconnectée
            }
        }
        nettoyages.clear();
    }

    private void majBoutons() {
        boolean enCours = systeme.estEnCours();
        boolean unActif = systeme.getSimulateur() != null
                || systeme.getServices().stream().anyMatch(ServiceProcessus::estVivant);
        boutonDemarrer.setEnabled(!enCours && !systeme.estDemarre());
        boutonArreter.setEnabled(!enCours && unActif);
        if (!enCours && systeme.estDemarre()) {
            statut.setText("✔ Système démarré");
            statut.setForeground(new Color(0x2E7D32));
        } else {
            statut.setForeground(new Color(0x1B2638));
        }
    }

    private void quitter() {
        statut.setText("Fermeture : arrêt des serveurs...");
        nettoyer();
        new Thread(() -> {
            systeme.arreterTout();
            System.exit(0);
        }, "fermeture").start();
    }

    // ------------------------------------------------------------------ lancement

    public static void main(String[] args) {
        // l'interface ne doit jamais rester bloquée si un serveur RMI ne répond pas
        System.setProperty("sun.rmi.transport.connectionTimeout", "2000");
        System.setProperty("sun.rmi.transport.tcp.responseTimeout", "4000");
        SwingUtilities.invokeLater(() -> {
            FlatLightLaf.setup();
            BusTrackerApp app = new BusTrackerApp();
            Runtime.getRuntime().addShutdownHook(new Thread(app.systeme::arreterTout, "arret-serveurs"));
            app.setVisible(true);
            if (args.length > 0 && "--demarrer".equals(args[0])) {
                app.demarrerSysteme();
            }
        });
    }
}
