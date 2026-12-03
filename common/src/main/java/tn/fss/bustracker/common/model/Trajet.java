package tn.fss.bustracker.common.model;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Résultat du planificateur de trajet : une suite d'étapes lisibles.
 */
public class Trajet implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String depart;
    private final String arrivee;
    private final List<String> etapes;
    private final List<String> lignes;
    private final int dureeMinutes;
    private final int correspondances;

    public Trajet(String depart, String arrivee, List<String> etapes, List<String> lignes,
                  int dureeMinutes, int correspondances) {
        this.depart = depart;
        this.arrivee = arrivee;
        this.etapes = new ArrayList<>(etapes);
        this.lignes = new ArrayList<>(lignes);
        this.dureeMinutes = dureeMinutes;
        this.correspondances = correspondances;
    }

    public String getDepart() { return depart; }
    public String getArrivee() { return arrivee; }
    public List<String> getEtapes() { return Collections.unmodifiableList(etapes); }
    public List<String> getLignes() { return Collections.unmodifiableList(lignes); }
    public int getDureeMinutes() { return dureeMinutes; }
    public int getCorrespondances() { return correspondances; }

    @Override
    public String toString() {
        return depart + " → " + arrivee + " : " + dureeMinutes + " min, "
                + correspondances + " correspondance(s) via " + String.join(", ", lignes);
    }
}
