package tn.fss.bustracker.common.model;

import java.io.Serializable;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * Prochain passage estimé d'un bus à un arrêt.
 */
public class Passage implements Serializable, Comparable<Passage> {

    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    private final String ligne;
    private final String idBus;
    private final String arret;
    /** temps d'attente estimé en minutes */
    private final int minutes;
    private final LocalTime heureEstimee;
    /** taux d'occupation du bus (0..100) */
    private final int occupation;

    public Passage(String ligne, String idBus, String arret, int minutes, int occupation) {
        this.ligne = ligne;
        this.idBus = idBus;
        this.arret = arret;
        this.minutes = minutes;
        this.occupation = occupation;
        this.heureEstimee = LocalTime.now().plusMinutes(minutes).withSecond(0).withNano(0);
    }

    public String getLigne() { return ligne; }
    public String getIdBus() { return idBus; }
    public String getArret() { return arret; }
    public int getMinutes() { return minutes; }
    public LocalTime getHeureEstimee() { return heureEstimee; }
    public int getOccupation() { return occupation; }

    @Override
    public int compareTo(Passage o) {
        return Integer.compare(minutes, o.minutes);
    }

    @Override
    public String toString() {
        String quand = minutes <= 0 ? "à l'approche" : "dans " + minutes + " min";
        return ligne + " (" + idBus + ") → " + arret + " : " + quand
                + " [" + heureEstimee.format(HH_MM) + "]";
    }
}
