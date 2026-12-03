package tn.fss.bustracker.admin;

import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Petit diagramme en barres horizontales dessiné en Java2D (pas de bibliothèque externe).
 */
public class BarChartPanel extends JPanel {

    private final String titre;
    private final Color couleur;
    private Map<String, Integer> valeurs = new LinkedHashMap<>();

    public BarChartPanel(String titre, Color couleur) {
        this.titre = titre;
        this.couleur = couleur;
        setBackground(Color.WHITE);
        setPreferredSize(new Dimension(380, 220));
    }

    public void setValeurs(Map<String, Integer> valeurs) {
        this.valeurs = new LinkedHashMap<>(valeurs);
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0;
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setFont(getFont().deriveFont(Font.BOLD, 14f));
        g.setColor(Color.DARK_GRAY);
        g.drawString(titre, 12, 22);

        if (valeurs.isEmpty()) {
            g.setFont(getFont().deriveFont(Font.ITALIC, 12f));
            g.setColor(Color.GRAY);
            g.drawString("Aucune donnée pour l'instant", 12, 48);
            return;
        }
        g.setFont(getFont().deriveFont(Font.PLAIN, 12f));
        FontMetrics fm = g.getFontMetrics();
        int largeurLibelle = 0;
        for (String k : valeurs.keySet()) {
            largeurLibelle = Math.max(largeurLibelle, fm.stringWidth(k));
        }
        int max = Math.max(1, valeurs.values().stream().mapToInt(Integer::intValue).max().orElse(1));
        int x0 = 16 + largeurLibelle;
        int largeurMax = getWidth() - x0 - 50;
        int hauteurBarre = Math.min(26, (getHeight() - 45) / valeurs.size() - 6);
        int y = 38;
        for (Map.Entry<String, Integer> e : valeurs.entrySet()) {
            g.setColor(Color.DARK_GRAY);
            g.drawString(e.getKey(), 10, y + hauteurBarre / 2 + fm.getAscent() / 2 - 1);
            int w = (int) Math.round((double) e.getValue() / max * largeurMax);
            g.setColor(couleur);
            g.fillRoundRect(x0, y, Math.max(2, w), hauteurBarre, 6, 6);
            g.setColor(Color.DARK_GRAY);
            g.drawString(String.valueOf(e.getValue()), x0 + w + 6, y + hauteurBarre / 2 + fm.getAscent() / 2 - 1);
            y += hauteurBarre + 6;
        }
    }
}
