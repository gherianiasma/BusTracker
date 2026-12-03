package tn.fss.bustracker.admin;

import tn.fss.bustracker.common.config.Ports;
import tn.fss.bustracker.common.model.Incident;
import tn.fss.bustracker.common.model.Ligne;
import tn.fss.bustracker.common.model.Position;
import tn.fss.bustracker.common.model.Reseau;
import tn.fss.bustracker.common.model.Signalement;
import tn.fss.bustracker.common.model.Statistiques;
import tn.fss.bustracker.common.model.TypeIncident;
import tn.fss.bustracker.common.rmi.BusService;

import javax.naming.Context;
import javax.naming.InitialContext;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.time.format.DateTimeFormatter;
import java.util.Hashtable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Tableau de bord de supervision :
 * - indicateurs et statistiques reçus en temps réel sur topic.admin (JMS) ;
 * - état de la flotte obtenu par RMI (getPositions) toutes les 3 secondes ;
 * - journal des incidents et des signalements ;
 * - diffusion d'annonces sur topic.perturbations.
 */
public class AdminDashboard extends JFrame implements AdminJmsClient.Ecouteur {

    private static final DateTimeFormatter HMS = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final JLabel kpiBus = tuileValeur();
    private final JLabel kpiHorsLigne = tuileValeur();
    private final JLabel kpiPassagers = tuileValeur();
    private final JLabel kpiIncidents = tuileValeur();
    private final JLabel kpiSignalements = tuileValeur();
    private final JLabel kpiAlertes = tuileValeur();

    private final DefaultTableModel modeleFlotte = modele("Bus", "Ligne", "Position", "Vitesse", "Passagers",
            "Occupation", "État");
    private final DefaultTableModel modeleIncidents = modele("Heure", "Priorité", "Type", "Bus", "Ligne", "Détail");
    private final DefaultTableModel modeleSignalements = modele("Heure", "Type", "Ligne", "Arrêt", "Auteur", "Message");

    private final BarChartPanel chartIncidents = new BarChartPanel("Incidents par type", new Color(0xE53935));
    private final BarChartPanel chartLignes = new BarChartPanel("Bus en service par ligne", new Color(0x1E88E5));

    private final JLabel statutRmi = new JLabel("RMI : ...");
    private final JLabel statutJms = new JLabel("JMS : ...");

    private BusService busService;
    private AdminJmsClient jms;

    public AdminDashboard() {
        super("BusTracker FSS - Supervision");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        JPanel kpis = new JPanel(new GridLayout(1, 6, 10, 0));
        kpis.setBorder(BorderFactory.createEmptyBorder(10, 10, 6, 10));
        kpis.add(tuile("Bus actifs", kpiBus, new Color(0x2E7D32)));
        kpis.add(tuile("Hors ligne", kpiHorsLigne, new Color(0x757575)));
        kpis.add(tuile("Passagers à bord", kpiPassagers, new Color(0x1565C0)));
        kpis.add(tuile("Incidents", kpiIncidents, new Color(0xC62828)));
        kpis.add(tuile("Signalements", kpiSignalements, new Color(0xEF6C00)));
        kpis.add(tuile("Alertes étudiants", kpiAlertes, new Color(0x6A1B9A)));

        JTable tableIncidents = new JTable(modeleIncidents);
        tableIncidents.setDefaultRenderer(Object.class, new PrioriteRenderer());
        JTable tableFlotte = new JTable(modeleFlotte);
        tableFlotte.setDefaultRenderer(Object.class, new EtatRenderer());

        JPanel stats = new JPanel(new GridLayout(1, 2, 10, 0));
        stats.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        stats.add(chartIncidents);
        stats.add(chartLignes);

        JTabbedPane onglets = new JTabbedPane();
        onglets.addTab("Flotte", new JScrollPane(tableFlotte));
        onglets.addTab("Incidents", new JScrollPane(tableIncidents));
        onglets.addTab("Signalements", new JScrollPane(new JTable(modeleSignalements)));
        onglets.addTab("Statistiques", stats);

        getContentPane().add(kpis, BorderLayout.NORTH);
        getContentPane().add(onglets, BorderLayout.CENTER);
        getContentPane().add(barreAnnonce(), BorderLayout.SOUTH);
        setSize(1000, 620);
        setLocationRelativeTo(null);
    }

    // ------------------------------------------------------------------ construction UI

    private JPanel barreAnnonce() {
        JComboBox<String> cible = new JComboBox<>();
        cible.addItem("Toutes les lignes");
        for (Ligne l : Reseau.getLignes()) {
            cible.addItem(l.getCode());
        }
        JTextField texte = new JTextField(40);
        JButton diffuser = new JButton("Diffuser l'annonce");
        diffuser.addActionListener(e -> {
            String msg = texte.getText().trim();
            if (msg.isEmpty() || jms == null) {
                return;
            }
            String ligne = cible.getSelectedIndex() == 0 ? null : (String) cible.getSelectedItem();
            try {
                jms.annoncer(ligne, msg);
                texte.setText("");
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Diffusion impossible : " + ex.getMessage());
            }
        });
        JPanel annonce = new JPanel(new FlowLayout(FlowLayout.LEFT));
        annonce.add(new JLabel("Annonce :"));
        annonce.add(cible);
        annonce.add(texte);
        annonce.add(diffuser);

        JPanel statuts = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        statuts.add(statutRmi);
        statuts.add(statutJms);

        JPanel sud = new JPanel(new BorderLayout());
        sud.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Color.LIGHT_GRAY));
        sud.add(annonce, BorderLayout.CENTER);
        sud.add(statuts, BorderLayout.EAST);
        return sud;
    }

    private static JLabel tuileValeur() {
        JLabel l = new JLabel("–", SwingConstants.CENTER);
        l.setFont(l.getFont().deriveFont(Font.BOLD, 28f));
        return l;
    }

    private static JPanel tuile(String titre, JLabel valeur, Color couleur) {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(Color.WHITE);
        p.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 4, 0, couleur),
                BorderFactory.createEmptyBorder(6, 6, 6, 6)));
        JLabel t = new JLabel(titre, SwingConstants.CENTER);
        t.setForeground(Color.GRAY);
        valeur.setForeground(couleur);
        p.add(t, BorderLayout.NORTH);
        p.add(valeur, BorderLayout.CENTER);
        return p;
    }

    private static DefaultTableModel modele(String... colonnes) {
        return new DefaultTableModel(colonnes, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
    }

    // ------------------------------------------------------------------ connexions

    private void connecter() {
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() {
                try {
                    Hashtable<String, String> env = new Hashtable<>();
                    env.put(Context.INITIAL_CONTEXT_FACTORY, "com.sun.jndi.rmi.registry.RegistryContextFactory");
                    env.put(Context.PROVIDER_URL, "rmi://" + Ports.rmiHost() + ":" + Ports.RMI_REGISTRY);
                    busService = (BusService) new InitialContext(env).lookup(Ports.RMI_SERVICE_NAME);
                    statut(statutRmi, "RMI : connecté", true);
                } catch (Exception e) {
                    statut(statutRmi, "RMI : serveur central injoignable", false);
                }
                try {
                    jms = new AdminJmsClient(AdminDashboard.this);
                    statut(statutJms, "JMS : connecté", true);
                } catch (Exception e) {
                    statut(statutJms, "JMS : broker injoignable", false);
                }
                return null;
            }

            @Override
            protected void done() {
                rafraichirFlotte();
                new Timer(3000, e -> rafraichirFlotte()).start();
            }
        }.execute();
    }

    private static void statut(JLabel label, String texte, boolean ok) {
        SwingUtilities.invokeLater(() -> {
            label.setText(texte);
            label.setForeground(ok ? new Color(0x2E7D32) : Color.RED);
        });
    }

    /** Appel RMI getPositions("*") hors du thread Swing. */
    private void rafraichirFlotte() {
        if (busService == null) {
            return;
        }
        new SwingWorker<List<Position>, Void>() {
            @Override
            protected List<Position> doInBackground() throws Exception {
                return busService.getPositions("*");
            }

            @Override
            protected void done() {
                try {
                    List<Position> positions = get();
                    long maintenant = System.currentTimeMillis() / 1000;
                    modeleFlotte.setRowCount(0);
                    for (Position p : positions) {
                        String etat;
                        if (maintenant - p.getTimestamp() > 30) {
                            etat = "HORS LIGNE";
                        } else if (p.getVitesse() < 2) {
                            etat = "IMMOBILE";
                        } else {
                            etat = "En service";
                        }
                        modeleFlotte.addRow(new Object[]{p.getIdBus(), p.getLigne(),
                                "(" + (int) p.getX() + ", " + (int) p.getY() + ")", (int) p.getVitesse() + " km/h",
                                p.getPassagers(), Math.min(100, p.getPassagers() * 100 / 60) + " %", etat});
                    }
                    statut(statutRmi, "RMI : connecté", true);
                } catch (Exception e) {
                    statut(statutRmi, "RMI : erreur de communication", false);
                }
            }
        }.execute();
    }

    // ------------------------------------------------------------------ événements topic.admin

    @Override
    public void incident(Incident i) {
        SwingUtilities.invokeLater(() -> modeleIncidents.insertRow(0, new Object[]{i.getDate().format(HMS),
                i.getPriorite(), i.getType(), i.getIdBus(), i.getLigne(),
                i.getType() == TypeIncident.RETARD ? i.getRetardMinutes() + " min de retard" : i.getDescription()}));
    }

    @Override
    public void signalement(Signalement s) {
        SwingUtilities.invokeLater(() -> modeleSignalements.insertRow(0, new Object[]{s.getDate().format(HMS),
                s.getType(), s.getLigne(), s.getArret(), s.getAuteur(), s.getMessage()}));
    }

    @Override
    public void statistiques(Statistiques s) {
        SwingUtilities.invokeLater(() -> {
            kpiBus.setText(String.valueOf(s.getBusActifs()));
            kpiHorsLigne.setText(String.valueOf(s.getBusHorsLigne()));
            kpiPassagers.setText(String.valueOf(s.getPassagersTotal()));
            kpiIncidents.setText(String.valueOf(s.getTotalIncidents()));
            kpiSignalements.setText(String.valueOf(s.getSignalements()));
            kpiAlertes.setText(String.valueOf(s.getAlertesActives()));

            Map<String, Integer> parType = new LinkedHashMap<>();
            for (TypeIncident t : TypeIncident.values()) {
                parType.put(t.getLibelle(), s.getIncidentsParType().getOrDefault(t, 0));
            }
            chartIncidents.setValeurs(parType);
            Map<String, Integer> parLigne = new LinkedHashMap<>();
            for (Ligne l : Reseau.getLignes()) {
                parLigne.put(l.getCode(), s.getBusParLigne().getOrDefault(l.getCode(), 0));
            }
            chartLignes.setValeurs(parLigne);
        });
    }

    // ------------------------------------------------------------------ rendu des tableaux

    /** Colore les incidents selon leur priorité JMS. */
    private static final class PrioriteRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean focus, int r, int c) {
            JComponent comp = (JComponent) super.getTableCellRendererComponent(t, v, sel, focus, r, c);
            if (!sel) {
                int prio = (Integer) t.getModel().getValueAt(r, 1);
                comp.setBackground(prio >= 8 ? new Color(0xFFCDD2) : prio >= 5 ? new Color(0xFFE0B2) : Color.WHITE);
            }
            return comp;
        }
    }

    /** Met en évidence les bus hors ligne ou immobiles. */
    private static final class EtatRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean focus, int r, int c) {
            JComponent comp = (JComponent) super.getTableCellRendererComponent(t, v, sel, focus, r, c);
            if (!sel) {
                String etat = String.valueOf(t.getModel().getValueAt(r, 6));
                comp.setBackground("HORS LIGNE".equals(etat) ? new Color(0xE0E0E0)
                        : "IMMOBILE".equals(etat) ? new Color(0xFFF9C4) : Color.WHITE);
            }
            return comp;
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
                // look & feel par défaut
            }
            AdminDashboard d = new AdminDashboard();
            d.setVisible(true);
            d.connecter();
        });
    }
}
