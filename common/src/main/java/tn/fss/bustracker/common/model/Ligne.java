package tn.fss.bustracker.common.model;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Ligne de bus circulaire : le bus part du premier arrêt, dessert les suivants
 * puis revient au premier arrêt.
 *
 * <p>La position d'un bus sur la ligne est repérée par son abscisse curviligne
 * {@code s} : la distance parcourue depuis le premier arrêt, comprise entre 0 et
 * {@link #getLongueur()}.</p>
 */
public class Ligne implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String code;
    private final String nom;
    /** couleur d'affichage au format 0xRRGGBB */
    private final int couleur;
    private final List<Arret> arrets;
    /** abscisse de chaque arrêt ; cumul[i] = distance du premier arrêt à l'arrêt i */
    private final double[] cumul;
    private final double longueur;

    public Ligne(String code, String nom, int couleur, List<Arret> arrets) {
        if (arrets == null || arrets.size() < 2) {
            throw new IllegalArgumentException("Une ligne doit avoir au moins deux arrêts");
        }
        this.code = code;
        this.nom = nom;
        this.couleur = couleur;
        this.arrets = Collections.unmodifiableList(new ArrayList<>(arrets));
        this.cumul = new double[arrets.size() + 1];
        for (int i = 1; i <= arrets.size(); i++) {
            Arret a = arrets.get(i - 1);
            Arret b = arrets.get(i % arrets.size());
            cumul[i] = cumul[i - 1] + distance(a.getX(), a.getY(), b.getX(), b.getY());
        }
        this.longueur = cumul[arrets.size()];
    }

    public String getCode() { return code; }
    public String getNom() { return nom; }
    public int getCouleur() { return couleur; }
    public List<Arret> getArrets() { return arrets; }
    public double getLongueur() { return longueur; }

    public boolean dessert(String nomArret) {
        return indexArret(nomArret) >= 0;
    }

    public int indexArret(String nomArret) {
        for (int i = 0; i < arrets.size(); i++) {
            if (arrets.get(i).getNom().equals(nomArret)) {
                return i;
            }
        }
        return -1;
    }

    /** Abscisse curviligne de l'arrêt d'indice i. */
    public double abscisseArret(int i) {
        return cumul[i];
    }

    /** Ramène une abscisse quelconque dans l'intervalle [0, longueur[. */
    public double normaliser(double s) {
        double r = s % longueur;
        return r < 0 ? r + longueur : r;
    }

    /** Point (x, y) de la ligne situé à l'abscisse s. */
    public double[] point(double s) {
        s = normaliser(s);
        int i = segment(s);
        Arret a = arrets.get(i);
        Arret b = arrets.get((i + 1) % arrets.size());
        double lg = cumul[i + 1] - cumul[i];
        double t = lg == 0 ? 0 : (s - cumul[i]) / lg;
        return new double[]{a.getX() + t * (b.getX() - a.getX()), a.getY() + t * (b.getY() - a.getY())};
    }

    /** Indice du segment [arrêt i, arrêt i+1] qui contient l'abscisse s. */
    public int segment(double s) {
        s = normaliser(s);
        for (int i = 0; i < arrets.size(); i++) {
            if (s < cumul[i + 1]) {
                return i;
            }
        }
        return arrets.size() - 1;
    }

    /**
     * Projette un point (x, y) sur la ligne et renvoie l'abscisse du point le plus proche.
     * Sert à retrouver où se trouve un bus à partir de sa position reçue en UDP.
     */
    public double abscisse(double x, double y) {
        double meilleure = 0;
        double dMin = Double.MAX_VALUE;
        for (int i = 0; i < arrets.size(); i++) {
            Arret a = arrets.get(i);
            Arret b = arrets.get((i + 1) % arrets.size());
            double dx = b.getX() - a.getX();
            double dy = b.getY() - a.getY();
            double lg2 = dx * dx + dy * dy;
            double t = lg2 == 0 ? 0 : ((x - a.getX()) * dx + (y - a.getY()) * dy) / lg2;
            t = Math.max(0, Math.min(1, t));
            double px = a.getX() + t * dx;
            double py = a.getY() + t * dy;
            double d = distance(x, y, px, py);
            if (d < dMin) {
                dMin = d;
                meilleure = cumul[i] + t * (cumul[i + 1] - cumul[i]);
            }
        }
        return normaliser(meilleure);
    }

    /** Distance à parcourir, dans le sens de la ligne, pour aller de l'abscisse depuis à l'abscisse vers. */
    public double distanceDevant(double depuis, double vers) {
        return normaliser(vers - depuis);
    }

    public static double distance(double x1, double y1, double x2, double y2) {
        return Math.hypot(x2 - x1, y2 - y1);
    }

    @Override
    public String toString() {
        return code + " - " + nom;
    }
}
