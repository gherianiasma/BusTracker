package tn.fss.bustracker.client.carte;

import tn.fss.bustracker.common.config.TempsReel;
import tn.fss.bustracker.common.model.Arret;
import tn.fss.bustracker.common.model.Ligne;
import tn.fss.bustracker.common.model.Position;
import tn.fss.bustracker.common.model.Reseau;

import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Dessin de la carte en direct : les lignes, les arrêts et les bus.
 *
 * <ul>
 *   <li>La carte du réseau (800 x 600 unités) est mise à l'échelle de la fenêtre.</li>
 *   <li>Les positions n'arrivent que toutes les 2 s : entre deux positions, le bus glisse
 *       le long de sa ligne (interpolation sur l'abscisse curviligne) pour une animation fluide.</li>
 *   <li>Couleur du bus = affluence : vert (&lt; 50 %), orange (&lt; 80 %), rouge (plein).</li>
 *   <li>Un bus sans nouvelles depuis 10 s est grisé, puis retiré après 30 s.</li>
 * </ul>
 *
 * <p>Toutes les méthodes doivent être appelées dans le thread Swing (EDT).</p>
 */
public class CartePanel extends JPanel {

    private static final double LARGEUR_CARTE = 800;
    private static final double HAUTEUR_CARTE = 600;
    private static final int RAYON_BUS = 9;
    private static final Color FOND = new Color(0xF4F1EA);
    private static final Color VERT = new Color(0x2E7D32);
    private static final Color ORANGE = new Color(0xEF6C00);
    private static final Color ROUGE = new Color(0xC62828);
    private static final Color GRIS = new Color(0x9E9E9E);

    /** Bus affiché, avec ce qu'il faut pour l'interpoler. */
    private static final class BusAffiche {
        Position position;
        Ligne ligne;
        double sDepart;
        double sArrivee;
        long debutAnimation;
        long derniereReception;

        /** Abscisse affichée à l'instant donné. */
        double abscisse(long maintenant) {
            double t = (maintenant - debutAnimation) / (double) TempsReel.INTERVALLE_POSITION_MS;
            t = Math.max(0, Math.min(1, t));
            return sDepart + t * (sArrivee - sDepart);
        }
    }

    private final Map<String, BusAffiche> bus = new LinkedHashMap<>();
    private final Set<String> lignesVisibles = new HashSet<>();

    // transformation carte -> écran, recalculée à chaque dessin
    private double echelle = 1;
    private double decalageX;
    private double decalageY;

    public CartePanel() {
        setBackground(FOND);
        setPreferredSize(new Dimension(820, 620));
        setToolTipText(""); // active les info-bulles (voir getToolTipText)
        for (Ligne l : Reseau.getLignes()) {
            lignesVisibles.add(l.getCode());
        }
        // ~25 images/s pour l'animation, et nettoyage des bus disparus
        new Timer(40, e -> {
            retirerBusPerimes();
            repaint();
        }).start();
    }

    /** Nouvelle position reçue (EDT). */
    public void majPosition(Position p) {
        Ligne l = Reseau.getLigne(p.getLigne());
        if (l == null || !lignesVisibles.contains(l.getCode())) {
            return;
        }
        long maintenant = System.currentTimeMillis();
        double sRecu = l.abscisse(p.getX(), p.getY());
        BusAffiche b = bus.get(p.getIdBus());
        if (b == null || b.ligne != l) {
            b = new BusAffiche();
            b.ligne = l;
            b.sDepart = sRecu;
            bus.put(p.getIdBus(), b);
        } else {
            double sAffiche = b.abscisse(maintenant);
            // le bus repart du premier arrêt (ou retard important) : pas d'animation à rebours
            b.sDepart = sRecu < sAffiche ? sRecu : sAffiche;
        }
        b.sArrivee = sRecu;
        b.position = p;
        b.debutAnimation = maintenant;
        b.derniereReception = maintenant;
    }

    /** Lignes affichées (correspond aux abonnements JMS). */
    public void setLignesVisibles(Set<String> lignes) {
        lignesVisibles.clear();
        lignesVisibles.addAll(lignes);
        bus.values().removeIf(b -> !lignesVisibles.contains(b.ligne.getCode()));
        repaint();
    }

    public int getNombreBus() {
        return bus.size();
    }

    private void retirerBusPerimes() {
        long maintenant = System.currentTimeMillis();
        for (Iterator<BusAffiche> it = bus.values().iterator(); it.hasNext(); ) {
            if (maintenant - it.next().derniereReception > TempsReel.DELAI_HORS_LIGNE_MS) {
                it.remove();
            }
        }
    }

    // ------------------------------------------------------------------ dessin

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        echelle = Math.min(getWidth() / LARGEUR_CARTE, getHeight() / HAUTEUR_CARTE);
        decalageX = (getWidth() - LARGEUR_CARTE * echelle) / 2;
        decalageY = (getHeight() - HAUTEUR_CARTE * echelle) / 2;

        for (Ligne l : Reseau.getLignes()) {
            dessinerLigne(g, l, lignesVisibles.contains(l.getCode()));
        }
        dessinerArrets(g);
        long maintenant = System.currentTimeMillis();
        for (Map.Entry<String, BusAffiche> e : bus.entrySet()) {
            dessinerBus(g, e.getKey(), e.getValue(), maintenant);
        }
        dessinerLegende(g);
        g.dispose();
    }

    private void dessinerLigne(Graphics2D g, Ligne l, boolean visible) {
        List<Arret> arrets = l.getArrets();
        Path2D trace = new Path2D.Double();
        for (int i = 0; i < arrets.size(); i++) {
            Point2D p = ecran(arrets.get(i).getX(), arrets.get(i).getY());
            if (i == 0) {
                trace.moveTo(p.getX(), p.getY());
            } else {
                trace.lineTo(p.getX(), p.getY());
            }
        }
        Color c = Color.decode(l.getCouleur());
        g.setColor(visible ? c : new Color(c.getRed(), c.getGreen(), c.getBlue(), 50));
        g.setStroke(new BasicStroke((float) Math.max(3, 6 * echelle), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(trace);
    }

    private void dessinerArrets(Graphics2D g) {
        // un arrêt partagé par plusieurs lignes n'est dessiné qu'une fois
        Map<String, Arret> arrets = new LinkedHashMap<>();
        Map<String, Integer> nbLignes = new HashMap<>();
        for (Ligne l : Reseau.getLignes()) {
            for (Arret a : l.getArrets()) {
                arrets.putIfAbsent(a.getNom(), a);
                nbLignes.merge(a.getNom(), 1, Integer::sum);
            }
        }
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, (int) Math.max(10, 12 * echelle)));
        for (Arret a : arrets.values()) {
            Point2D p = ecran(a.getX(), a.getY());
            boolean correspondance = nbLignes.get(a.getNom()) > 1;
            double r = (correspondance ? 7 : 5) * Math.max(0.8, echelle);
            Ellipse2D cercle = new Ellipse2D.Double(p.getX() - r, p.getY() - r, 2 * r, 2 * r);
            g.setColor(Color.WHITE);
            g.fill(cercle);
            g.setColor(Color.DARK_GRAY);
            g.setStroke(new BasicStroke(correspondance ? 2.5f : 1.5f));
            g.draw(cercle);
            g.drawString(a.getNom(), (float) (p.getX() + r + 3), (float) (p.getY() - r));
        }
    }

    private void dessinerBus(Graphics2D g, String id, BusAffiche b, long maintenant) {
        double[] xy = b.ligne.point(b.abscisse(maintenant));
        Point2D p = ecran(xy[0], xy[1]);
        boolean perime = maintenant - b.derniereReception > TempsReel.TTL_POSITION_MS;
        Color remplissage = perime ? GRIS : couleurAffluence(b.position.getPassagers());

        double r = RAYON_BUS * Math.max(0.8, echelle);
        Ellipse2D cercle = new Ellipse2D.Double(p.getX() - r, p.getY() - r, 2 * r, 2 * r);
        g.setColor(remplissage);
        g.fill(cercle);
        g.setColor(Color.decode(b.ligne.getCouleur()));
        g.setStroke(new BasicStroke(3f));
        g.draw(cercle);

        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, (int) Math.max(10, 11 * echelle)));
        g.setColor(Color.BLACK);
        g.drawString(id, (float) (p.getX() - r), (float) (p.getY() + r + 13));
    }

    private void dessinerLegende(Graphics2D g) {
        int x = 12;
        int y = getHeight() - 70;
        g.setColor(new Color(255, 255, 255, 220));
        g.fillRoundRect(x - 6, y - 16, 170, 74, 10, 10);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        Object[][] items = {
                {VERT, "Affluence faible (< 50 %)"},
                {ORANGE, "Affluence moyenne"},
                {ROUGE, "Bus presque plein (≥ 80 %)"},
                {GRIS, "Pas de nouvelles (> 10 s)"}};
        for (Object[] it : items) {
            g.setColor((Color) it[0]);
            g.fillOval(x, y - 10, 11, 11);
            g.setColor(Color.DARK_GRAY);
            g.drawString((String) it[1], x + 18, y);
            y += 16;
        }
    }

    static Color couleurAffluence(int passagers) {
        int taux = Reseau.tauxOccupation(passagers);
        if (taux >= 80) {
            return ROUGE;
        }
        return taux >= 50 ? ORANGE : VERT;
    }

    private Point2D ecran(double x, double y) {
        return new Point2D.Double(decalageX + x * echelle, decalageY + y * echelle);
    }

    /** Info-bulle sur un bus : ligne, vitesse, passagers, prochain arrêt. */
    @Override
    public String getToolTipText(MouseEvent ev) {
        long maintenant = System.currentTimeMillis();
        for (Map.Entry<String, BusAffiche> e : bus.entrySet()) {
            BusAffiche b = e.getValue();
            double s = b.abscisse(maintenant);
            double[] xy = b.ligne.point(s);
            Point2D p = ecran(xy[0], xy[1]);
            if (p.distance(ev.getPoint()) <= RAYON_BUS * Math.max(0.8, echelle) + 3) {
                Position pos = b.position;
                return "<html><b>" + e.getKey() + "</b> — ligne " + b.ligne.getCode()
                        + "<br>Vitesse : " + Math.round(pos.getVitesse()) + " km/h"
                        + "<br>Passagers : " + pos.getPassagers() + " (" + Reseau.tauxOccupation(pos.getPassagers()) + " %)"
                        + "<br>Prochain arrêt : " + prochainArret(b.ligne, s)
                        + "<br>Dernière position il y a " + (maintenant - b.derniereReception) / 1000 + " s</html>";
            }
        }
        return null;
    }

    static String prochainArret(Ligne l, double s) {
        List<Arret> arrets = l.getArrets();
        for (int i = 0; i < arrets.size(); i++) {
            if (l.abscisseArret(i) > s + 1) {
                return arrets.get(i).getNom();
            }
        }
        return arrets.get(arrets.size() - 1).getNom() + " (terminus)";
    }
}
