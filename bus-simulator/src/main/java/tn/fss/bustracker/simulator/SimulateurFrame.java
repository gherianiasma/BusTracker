package tn.fss.bustracker.simulator;

import tn.fss.bustracker.common.model.Ligne;
import tn.fss.bustracker.common.model.Position;
import tn.fss.bustracker.common.model.Reseau;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.Timer;
import javax.swing.table.AbstractTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.net.InetSocketAddress;
import java.util.List;

/**
 * Panneau de contrôle du simulateur : liste des bus et boutons pour simuler des pannes
 * (bus immobilisé, bus qui n'émet plus).
 */
public class SimulateurFrame extends JFrame {

    private final Simulateur simulateur;
    private final ModeleBus modele = new ModeleBus();
    private final JTable table = new JTable(modele);
    private final JLabel lblServeur = new JLabel();

    public SimulateurFrame(Simulateur simulateur) {
        super("BusTracker FSS - Simulateur de bus (UDP)");
        this.simulateur = simulateur;

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setRowHeight(24);

        JButton btnImmobiliser = new JButton("Immobiliser / Repartir");
        btnImmobiliser.addActionListener(e -> basculer(Bus.Etat.IMMOBILISE));
        JButton btnCouper = new JButton("Couper l'émission / Rétablir");
        btnCouper.addActionListener(e -> basculer(Bus.Etat.COUPE));

        JComboBox<Ligne> cbLigne = new JComboBox<>(Reseau.getLignes().toArray(new Ligne[0]));
        JButton btnAjouter = new JButton("Ajouter un bus");
        btnAjouter.addActionListener(e -> {
            Ligne l = (Ligne) cbLigne.getSelectedItem();
            if (l != null) {
                simulateur.ajouterBus(l, 0);
            }
        });

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        actions.add(btnImmobiliser);
        actions.add(btnCouper);
        actions.add(new JLabel("   Ligne :"));
        actions.add(cbLigne);
        actions.add(btnAjouter);

        lblServeur.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        lblServeur.setFont(lblServeur.getFont().deriveFont(Font.BOLD));

        add(lblServeur, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(actions, BorderLayout.SOUTH);

        // rafraîchissement de l'affichage chaque seconde (dans le thread Swing)
        new Timer(1000, e -> rafraichir()).start();
        rafraichir();

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(900, 380);
        setLocationByPlatform(true);
    }

    private void basculer(Bus.Etat etatCible) {
        int ligne = table.getSelectedRow();
        if (ligne < 0) {
            JOptionPane.showMessageDialog(this, "Sélectionnez d'abord un bus.");
            return;
        }
        Bus b = modele.bus.get(ligne);
        b.setEtat(b.getEtat() == etatCible ? Bus.Etat.EN_SERVICE : etatCible);
        rafraichir();
    }

    private void rafraichir() {
        InetSocketAddress srv = simulateur.getServeur();
        lblServeur.setText(srv == null
                ? "Serveur de positions : recherche en cours..."
                : "Serveur de positions : " + srv.getHostString() + ":" + srv.getPort() + " (UDP)");
        int selection = table.getSelectedRow();
        modele.bus = simulateur.getBus();
        modele.fireTableDataChanged();
        if (selection >= 0 && selection < modele.getRowCount()) {
            table.setRowSelectionInterval(selection, selection);
        }
    }

    /** Modèle de la table des bus. */
    private static class ModeleBus extends AbstractTableModel {
        private static final String[] COLONNES = {"Bus", "Ligne", "État", "Position", "Vitesse",
                "Passagers", "Prochain arrêt", "Datagrammes"};
        private List<Bus> bus = java.util.Collections.emptyList();

        @Override
        public int getRowCount() { return bus.size(); }

        @Override
        public int getColumnCount() { return COLONNES.length; }

        @Override
        public String getColumnName(int c) { return COLONNES[c]; }

        @Override
        public Object getValueAt(int r, int c) {
            Bus b = bus.get(r);
            Position p = b.position();
            switch (c) {
                case 0: return b.getId();
                case 1: return b.getLigne().getCode();
                case 2: return b.getEtat();
                case 3: return "(" + (int) p.getX() + ", " + (int) p.getY() + ")";
                case 4: return (int) p.getVitesse() + " km/h";
                case 5: return p.getPassagers() + " / " + Reseau.CAPACITE_BUS;
                case 6: return b.getProchainArret();
                case 7: return b.getDatagrammesEnvoyes();
                default: return "";
            }
        }
    }
}
