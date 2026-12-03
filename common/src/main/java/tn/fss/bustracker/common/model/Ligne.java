package tn.fss.bustracker.common.model;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Ligne de bus : un code (L1), un nom, une couleur et une suite ordonnée d'arrêts.
 *
 * <p>Géométrie : le bus parcourt la polyligne des arrêts, du premier (terminus de départ)
 * au dernier. Sa position sur la ligne est repérée par son abscisse curviligne {@code s},
 * c'est-à-dire la distance parcourue depuis le premier arrêt (0 ≤ s ≤ longueur).</p>
 */
public class Ligne implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String code;
    private final String nom;
    /** couleur d'affichage au format #RRGGBB */
    private final String couleur;
    private final List<Arret> arrets;
    /** cumul[i] = distance du premier arrêt à l'arrêt i (en unités de carte) */
    private final double[] cumul;

    public Ligne(String code, String nom, String couleur, List<Arret> arrets) {
        this.code = code;
        this.nom = nom;
        this.couleur = couleur;
        this.arrets = new ArrayList<>(arrets);
        this.cumul = new double[arrets.size()];
        for (int i = 1; i < arrets.size(); i++) {
            Arret a = arrets.get(i - 1);
            Arret b = arrets.get(i);
            cumul[i] = cumul[i - 1] + distance(a.getX(), a.getY(), b.getX(), b.getY());
        }
    }

    public String getCode() { return code; }
    public String getNom() { return nom; }
    public String getCouleur() { return couleur; }

    public List<Arret> getArrets() {
        return Collections.unmodifiableList(arrets);
    }

    /** Index de l'arrêt dans la ligne, -1 s'il n'est pas desservi. */
    public int indexOf(String nomArret) {
        for (int i = 0; i < arrets.size(); i++) {
            if (arrets.get(i).getNom().equalsIgnoreCase(nomArret)) {
                return i;
            }
        }
        return -1;
    }

    public boolean dessert(String nomArret) {
        return indexOf(nomArret) >= 0;
    }

    // ------------------------------------------------------------------ géométrie

    /** Longueur totale de la ligne, du premier au dernier arrêt. */
    public double getLongueur() {
        return cumul.length == 0 ? 0 : cumul[cumul.length - 1];
    }

    /** Abscisse curviligne de l'arrêt d'indice i. */
    public double abscisseArret(int i) {
        return cumul[i];
    }

    /** Indice du segment [arrêt i, arrêt i+1] qui contient l'abscisse s. */
    public int segment(double s) {
        for (int i = 0; i < arrets.size() - 1; i++) {
            if (s < cumul[i + 1]) {
                return i;
            }
        }
        return Math.max(0, arrets.size() - 2);
    }

    /** Point (x, y) de la ligne situé à l'abscisse s (bornée à [0, longueur]). */
    public double[] point(double s) {
        if (arrets.size() == 1) {
            return new double[]{arrets.get(0).getX(), arrets.get(0).getY()};
        }
        s = Math.max(0, Math.min(getLongueur(), s));
        int i = segment(s);
        Arret a = arrets.get(i);
        Arret b = arrets.get(i + 1);
        double lg = cumul[i + 1] - cumul[i];
        double t = lg == 0 ? 0 : (s - cumul[i]) / lg;
        return new double[]{a.getX() + t * (b.getX() - a.getX()), a.getY() + t * (b.getY() - a.getY())};
    }

    /**
     * Projette le point (x, y) sur la ligne et renvoie l'abscisse du point le plus proche.
     * Permet de savoir où en est un bus à partir de la position reçue en UDP.
     */
    public double abscisse(double x, double y) {
        double meilleure = 0;
        double dMin = Double.MAX_VALUE;
        for (int i = 0; i < arrets.size() - 1; i++) {
            Arret a = arrets.get(i);
            Arret b = arrets.get(i + 1);
            double dx = b.getX() - a.getX();
            double dy = b.getY() - a.getY();
            double lg2 = dx * dx + dy * dy;
            double t = lg2 == 0 ? 0 : ((x - a.getX()) * dx + (y - a.getY()) * dy) / lg2;
            t = Math.max(0, Math.min(1, t));
            double d = distance(x, y, a.getX() + t * dx, a.getY() + t * dy);
            if (d < dMin) {
                dMin = d;
                meilleure = cumul[i] + t * (cumul[i + 1] - cumul[i]);
            }
        }
        return meilleure;
    }

    public static double distance(double x1, double y1, double x2, double y2) {
        return Math.hypot(x2 - x1, y2 - y1);
    }

    @Override
    public String toString() {
        return code + " - " + nom;
    }
}
