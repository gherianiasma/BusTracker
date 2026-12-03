package tn.fss.bustracker.common.model;

import java.io.Serializable;
import java.util.Objects;

/**
 * Arrêt de bus, repéré par ses coordonnées sur la carte (unités de la carte).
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

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Arret)) return false;
        return nom.equals(((Arret) o).nom);
    }

    @Override
    public int hashCode() {
        return Objects.hash(nom);
    }

    @Override
    public String toString() {
        return nom;
    }
}
