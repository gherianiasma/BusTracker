package tn.fss.bustracker.common.model;

/**
 * Types d'incidents remontés par les chauffeurs.
 * La priorité correspond à la priorité JMS (0 = basse, 9 = haute).
 */
public enum TypeIncident {
    ACCIDENT("Accident", 9),
    PANNE("Panne", 8),
    RETARD("Retard", 5),
    BUS_PLEIN("Bus plein", 4),
    AUTRE("Autre", 2);

    private final String libelle;
    private final int priorite;

    TypeIncident(String libelle, int priorite) {
        this.libelle = libelle;
        this.priorite = priorite;
    }

    public String getLibelle() { return libelle; }

    public int getPriorite() { return priorite; }

    @Override
    public String toString() { return libelle; }
}
