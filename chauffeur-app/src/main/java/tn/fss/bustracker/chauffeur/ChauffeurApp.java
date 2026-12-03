package tn.fss.bustracker.chauffeur;

import tn.fss.bustracker.common.model.Incident;
import tn.fss.bustracker.common.model.Ligne;
import tn.fss.bustracker.common.model.Reseau;
import tn.fss.bustracker.common.model.TypeIncident;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.UIManager;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * Tablette du chauffeur : gros boutons tactiles pour signaler un retard,
 * une panne, un bus plein... Chaque incident part dans queue.incidents.
 */
public class ChauffeurApp extends JFrame {

    private static final DateTimeFormatter HMS = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final JComboBox<String> comboBus = new JComboBox<>();
    private final JComboBox<Ligne> comboLigne = new JComboBox<>();
    private final JSpinner spinnerRetard = new JSpinner(new SpinnerNumberModel(10, 1, 120, 1));
    private final JTextField champDescription = new JTextField(30);
    private final JLabel statut = new JLabel("Non connecté");
    private final DefaultTableModel modeleHistorique =
            new DefaultTableModel(new Object[]{"Heure", "Type", "Priorité", "Détail", "État"}, 0) {
                @Override
                public boolean isCellEditable(int r, int c) {
                    return false;
                }
            };
    private final JTextArea messagesCentre = new JTextArea(4, 40);
    private IncidentSender sender;

    public ChauffeurApp() {
        super("BusTracker FSS - Tablette chauffeur");
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (sender != null) {
                    sender.close();
                }
                dispose();
                System.exit(0);
            }
        });

        for (int i = 1; i <= 6; i++) {
            comboBus.addItem(String.format("BUS%02d", i));
        }
        for (Ligne l : Reseau.getLignes()) {
            comboLigne.addItem(l);
        }
        comboBus.addActionListener(e -> comboLigne.setSelectedIndex((comboBus.getSelectedIndex()) / 2));

        JPanel entete = new JPanel(new FlowLayout(FlowLayout.LEFT));
        entete.add(new JLabel("Bus :"));
        entete.add(comboBus);
        entete.add(new JLabel("Ligne :"));
        entete.add(comboLigne);
        entete.add(new JLabel("   État :"));
        statut.setForeground(Color.GRAY);
        entete.add(statut);

        JPanel boutons = new JPanel(new GridLayout(2, 3, 12, 12));
        boutons.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        boutons.add(boutonIncident(TypeIncident.RETARD, new Color(0xFB8C00)));
        boutons.add(boutonIncident(TypeIncident.PANNE, new Color(0xE53935)));
        boutons.add(boutonIncident(TypeIncident.ACCIDENT, new Color(0xB71C1C)));
        boutons.add(boutonIncident(TypeIncident.BUS_PLEIN, new Color(0x8E24AA)));
        boutons.add(boutonIncident(TypeIncident.AUTRE, new Color(0x546E7A)));
        JPanel retard = new JPanel(new FlowLayout());
        retard.add(new JLabel("Retard (min) :"));
        retard.add(spinnerRetard);
        boutons.add(retard);

        JPanel description = new JPanel(new FlowLayout(FlowLayout.LEFT));
        description.add(new JLabel("Précision (facultatif) :"));
        description.add(champDescription);

        JPanel haut = new JPanel(new BorderLayout());
        haut.add(entete, BorderLayout.NORTH);
        haut.add(boutons, BorderLayout.CENTER);
        haut.add(description, BorderLayout.SOUTH);

        JTable table = new JTable(modeleHistorique);
        table.setRowHeight(24);
        JScrollPane scrollHistorique = new JScrollPane(table);
        scrollHistorique.setBorder(BorderFactory.createTitledBorder("Incidents envoyés"));

        messagesCentre.setEditable(false);
        messagesCentre.setForeground(new Color(0x0D47A1));
        JScrollPane scrollMessages = new JScrollPane(messagesCentre);
        scrollMessages.setBorder(BorderFactory.createTitledBorder("Messages du centre (topic.perturbations)"));

        JSplitPane bas = new JSplitPane(JSplitPane.VERTICAL_SPLIT, scrollHistorique, scrollMessages);
        bas.setResizeWeight(0.6);

        getContentPane().add(haut, BorderLayout.NORTH);
        getContentPane().add(bas, BorderLayout.CENTER);
        setSize(820, 640);
        setLocationRelativeTo(null);
    }

    private JButton boutonIncident(TypeIncident type, Color couleur) {
        JButton b = new JButton(type.getLibelle().toUpperCase());
        b.setFont(b.getFont().deriveFont(Font.BOLD, 20f));
        b.setBackground(couleur);
        b.setForeground(Color.WHITE);
        b.setOpaque(true);
        b.setFocusPainted(false);
        b.addActionListener(e -> envoyer(type));
        return b;
    }

    /** Connexion au broker en arrière-plan (ne bloque pas l'interface). */
    private void connecter() {
        statut.setText("Connexion au broker...");
        new SwingWorker<IncidentSender, Void>() {
            @Override
            protected IncidentSender doInBackground() throws Exception {
                IncidentSender s = new IncidentSender();
                s.ecouterPerturbations(msg -> SwingUtilities.invokeLater(() ->
                        messagesCentre.append("[" + LocalTime.now().format(HMS) + "] " + msg + "\n")));
                return s;
            }

            @Override
            protected void done() {
                try {
                    sender = get();
                    statut.setText("Connecté à ActiveMQ");
                    statut.setForeground(new Color(0x2E7D32));
                } catch (Exception ex) {
                    statut.setText("Broker injoignable");
                    statut.setForeground(Color.RED);
                }
            }
        }.execute();
    }

    private void envoyer(TypeIncident type) {
        if (sender == null) {
            JOptionPane.showMessageDialog(this, "Pas de connexion au broker ActiveMQ.", "Erreur",
                    JOptionPane.ERROR_MESSAGE);
            connecter();
            return;
        }
        String bus = (String) comboBus.getSelectedItem();
        Ligne ligne = (Ligne) comboLigne.getSelectedItem();
        int retard = type == TypeIncident.RETARD ? (Integer) spinnerRetard.getValue() : 0;
        Incident incident = new Incident(bus, ligne.getCode(), type, champDescription.getText().trim(), retard);
        int ligneTable = modeleHistorique.getRowCount();
        modeleHistorique.addRow(new Object[]{LocalTime.now().format(HMS), type, incident.getPriorite(),
                type == TypeIncident.RETARD ? retard + " min" : incident.getDescription(), "envoi..."});

        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                sender.envoyer(incident);
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                    modeleHistorique.setValueAt("✔ envoyé", ligneTable, 4);
                    champDescription.setText("");
                } catch (Exception ex) {
                    modeleHistorique.setValueAt("✘ échec", ligneTable, 4);
                    JOptionPane.showMessageDialog(ChauffeurApp.this, "Envoi impossible : " + ex.getMessage(),
                            "Erreur", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
            } catch (Exception ignored) {
                // look & feel par défaut
            }
            ChauffeurApp app = new ChauffeurApp();
            app.setVisible(true);
            app.connecter();
        });
    }
}
