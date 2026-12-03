package tn.fss.bustracker.positions;

import tn.fss.bustracker.common.model.Position;
import tn.fss.bustracker.common.model.Reseau;

import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

/**
 * Fenêtre de supervision du serveur de positions : état de chaque bus et journal.
 */
public class ServeurFrame extends JFrame {

    private final RegistrePositions registre;
    private final Supplier<String> statistiques;
    private final ModeleSuivi modele = new ModeleSuivi();
    private final JLabel lblStats = new JLabel();
    private final JTextArea zoneJournal = new JTextArea();

    public ServeurFrame(RegistrePositions registre, Supplier<String> statistiques) {
        super("BusTracker FSS - Serveur de positions");
        this.registre = registre;
        this.statistiques = statistiques;

        JTable table = new JTable(modele);
        table.setRowHeight(24);
        table.getColumnModel().getColumn(6).setCellRenderer(new RenduStatut());

        zoneJournal.setEditable(false);
        zoneJournal.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        Journal.abonner(ligne -> SwingUtilities.invokeLater(() -> {
            zoneJournal.append(ligne + "\n");
            zoneJournal.setCaretPosition(zoneJournal.getDocument().getLength());
        }));

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT,
                new JScrollPane(table), new JScrollPane(zoneJournal));
        split.setResizeWeight(0.6);

        lblStats.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        lblStats.setFont(lblStats.getFont().deriveFont(Font.BOLD));
        add(lblStats, BorderLayout.NORTH);
        add(split, BorderLayout.CENTER);

        new Timer(1000, e -> rafraichir()).start();

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(950, 560);
        setLocationByPlatform(true);
    }

    private void rafraichir() {
        modele.lignes = registre.instantane();
        modele.fireTableDataChanged();
        lblStats.setText(registre.taille() + " bus suivis   |   " + statistiques.get());
    }

    private static class ModeleSuivi extends AbstractTableModel {
        private static final String[] COLONNES = {"Bus", "Ligne", "Position", "Vitesse",
                "Affluence", "Dernière réception", "Statut"};
        private List<SuiviBus> lignes = Collections.emptyList();

        @Override
        public int getRowCount() { return lignes.size(); }

        @Override
        public int getColumnCount() { return COLONNES.length; }

        @Override
        public String getColumnName(int c) { return COLONNES[c]; }

        @Override
        public Object getValueAt(int r, int c) {
            SuiviBus s = lignes.get(r);
            Position p = s.getPosition();
            switch (c) {
                case 0: return p.getIdBus();
                case 1: return p.getLigne();
                case 2: return "(" + (int) p.getX() + ", " + (int) p.getY() + ")";
                case 3: return (int) p.getVitesse() + " km/h";
                case 4: return Reseau.tauxOccupation(p.getPassagers()) + " %";
                case 5: return "il y a " + (System.currentTimeMillis() - s.getDerniereReception()) / 1000 + " s";
                case 6: return s.getStatut();
                default: return "";
            }
        }
    }

    /** Colore la cellule du statut. */
    private static class RenduStatut extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean focus, int r, int c) {
            Component comp = super.getTableCellRendererComponent(t, v, sel, focus, r, c);
            if (!sel) {
                if (v == SuiviBus.Statut.HORS_LIGNE) {
                    comp.setBackground(new Color(0xFFCDD2));
                } else if (v == SuiviBus.Statut.IMMOBILE) {
                    comp.setBackground(new Color(0xFFE0B2));
                } else {
                    comp.setBackground(new Color(0xC8E6C9));
                }
            }
            return comp;
        }
    }
}
