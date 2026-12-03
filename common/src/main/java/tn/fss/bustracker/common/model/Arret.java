package tn.fss.bustracker.common.model;

import java.io.Serializable;
import java.util.Objects;

/**
 * Arrêt de bus, avec ses coordonnées sur la carte (1 unité = 10 mètres).
 */
public class Arret implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String nom;
    private final double x;
    private final double y;

    public Arret(String nom, double x, double y) {
        this.nom = nom;
        this.x = x;
        this.y = y;
    }

    public String getNom() { return nom; }
    public double getX() { return x; }
    public double getY() { return y; }

    public double distance(double px, double py) {
        return Math.hypot(px - x, py - y);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Arret && ((Arret) o).nom.equalsIgnoreCase(nom);
    }

    @Override
    public int hashCode() {
        return Objects.hash(nom.toLowerCase());
    }

    @Override
    public String toString() { return nom; }
}
