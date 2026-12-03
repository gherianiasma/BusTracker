package tn.fss.bustracker.common.model;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Incident envoyé par l'application chauffeur sur queue.incidents.
 */
public class Incident implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String id;
    private final String idBus;
    private final String ligne;
    private final TypeIncident type;
    private final String description;
    /** retard estimé en minutes (utile pour le type RETARD) */
    private final int retardMinutes;
    private final LocalDateTime date;

    public Incident(String idBus, String ligne, TypeIncident type, String description, int retardMinutes) {
        this.id = UUID.randomUUID().toString().substring(0, 8);
        this.idBus = idBus;
        this.ligne = ligne;
        this.type = type;
        this.description = description == null ? "" : description;
        this.retardMinutes = retardMinutes;
        this.date = LocalDateTime.now();
    }

    public String getId() { return id; }
    public String getIdBus() { return idBus; }
    public String getLigne() { return ligne; }
    public TypeIncident getType() { return type; }
    public String getDescription() { return description; }
    public int getRetardMinutes() { return retardMinutes; }
    public LocalDateTime getDate() { return date; }

    /** Priorité JMS de l'incident, déduite de son type. */
    public int getPriorite() { return type.getPriorite(); }

    /** Message lisible destiné aux étudiants (topic.perturbations). */
    public String toMessagePerturbation() {
        switch (type) {
            case RETARD:
                return "Ligne " + ligne + " : le bus " + idBus + " a environ "
                        + retardMinutes + " min de retard.";
            case PANNE:
                return "Ligne " + ligne + " : le bus " + idBus + " est en panne. " + description;
            case ACCIDENT:
                return "Ligne " + ligne + " : accident impliquant le bus " + idBus + ". " + description;
            case BUS_PLEIN:
                return "Ligne " + ligne + " : le bus " + idBus + " est complet.";
            default:
                return "Ligne " + ligne + " (" + idBus + ") : " + description;
        }
    }

    @Override
    public String toString() {
        return "[" + type + "] " + idBus + " / " + ligne
                + (description.isEmpty() ? "" : " - " + description);
    }
}
