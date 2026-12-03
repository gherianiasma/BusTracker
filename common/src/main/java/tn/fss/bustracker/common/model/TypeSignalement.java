package tn.fss.bustracker.common.model;

/**
 * Types de signalements envoyés par les étudiants.
 */
public enum TypeSignalement {
    BUS_NON_PASSE("Bus non passé"),
    SURCHARGE("Bus surchargé"),
    RETARD("Retard important"),
    PROPRETE("Propreté"),
    COMPORTEMENT("Comportement"),
    AUTRE("Autre");

    private final String libelle;

    TypeSignalement(String libelle) {
        this.libelle = libelle;
    }

    public String getLibelle() { return libelle; }

    @Override
    public String toString() { return libelle; }
}
