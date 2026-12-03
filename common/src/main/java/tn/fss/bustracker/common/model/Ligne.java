package tn.fss.bustracker.common.model;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Ligne de bus : un code (L1), un nom, une couleur et une suite ordonnée d'arrêts.
 */
public class Ligne implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String code;
    private final String nom;
    /** couleur d'affichage au format #RRGGBB */
    private final String couleur;
    private final List<Arret> arrets;

    public Ligne(String code, String nom, String couleur, List<Arret> arrets) {
        this.code = code;
        this.nom = nom;
        this.couleur = couleur;
        this.arrets = new ArrayList<>(arrets);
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

    @Override
    public String toString() {
        return code + " - " + nom;
    }
}
