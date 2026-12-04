package tn.fss.bustracker.app;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;

/**
 * Journaux (sorties console) de chaque serveur, mis à jour en direct.
 */
public class PageJournaux extends JPanel {

    private final JComboBox<ServiceProcessus> choix = new JComboBox<>();
    private final JTextArea zone = new JTextArea();

    public PageJournaux(Systeme systeme) {
        super(new BorderLayout(0, 10));
        setBorder(BorderFactory.createEmptyBorder(18, 22, 18, 22));
        for (ServiceProcessus s : systeme.getServices()) {
            choix.addItem(s);
            s.setEcouteurJournal(ligne -> SwingUtilities.invokeLater(() -> {
                if (choix.getSelectedItem() == s) {
                    zone.append(ligne + "\n");
                    zone.setCaretPosition(zone.getDocument().getLength());
                }
            }));
        }
        choix.setRenderer((list, value, index, sel, focus) -> {
            JLabel l = new JLabel(value == null ? "" : value.getNom());
            l.setBorder(BorderFactory.createEmptyBorder(3, 6, 3, 6));
            if (sel) {
                l.setOpaque(true);
                l.setBackground(list.getSelectionBackground());
                l.setForeground(list.getSelectionForeground());
            }
            return l;
        });
        choix.addActionListener(e -> recharger());

        JButton vider = new JButton("Effacer l'affichage");
        vider.addActionListener(e -> zone.setText(""));

        JLabel titre = new JLabel("Journaux des serveurs");
        titre.setFont(titre.getFont().deriveFont(Font.BOLD, 22f));
        JPanel barre = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        barre.setOpaque(false);
        barre.add(titre);
        barre.add(choix);
        barre.add(vider);

        zone.setEditable(false);
        zone.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        zone.setBackground(new Color(0x1E2430));
        zone.setForeground(new Color(0xD7DEE8));
        zone.setCaretColor(Color.WHITE);
        zone.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));

        add(barre, BorderLayout.NORTH);
        add(new JScrollPane(zone), BorderLayout.CENTER);
    }

    public void montrer(ServiceProcessus s) {
        choix.setSelectedItem(s);
        recharger();
    }

    private void recharger() {
        ServiceProcessus s = (ServiceProcessus) choix.getSelectedItem();
        zone.setText(s == null ? "" : s.getJournal());
        zone.setCaretPosition(zone.getDocument().getLength());
    }
}
