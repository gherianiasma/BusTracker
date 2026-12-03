package tn.fss.bustracker.common.model;

import java.io.Serializable;

/**
 * Position d'un bus à un instant donné.
 * Format du datagramme UDP (contrat) : ligne;idBus;x;y;vitesse;passagers;timestamp
 * Exemple : L1;BUS03;245;310;32;18;1733241600
 */
public class Position implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String idBus;
    private final String ligne;
    private final double x;
    private final double y;
    /** vitesse en km/h */
    private final double vitesse;
    private final int passagers;
    /** timestamp en secondes (epoch) */
    private final long timestamp;

    public Position(String idBus, String ligne, double x, double y,
                    double vitesse, int passagers, long timestamp) {
        this.idBus = idBus;
        this.ligne = ligne;
        this.x = x;
        this.y = y;
        this.vitesse = vitesse;
        this.passagers = passagers;
        this.timestamp = timestamp;
    }

    /** Construit une Position à partir d'un datagramme UDP au format du contrat. */
    public static Position fromDatagram(String data) {
        String[] p = data.trim().split(";");
        if (p.length != 7) {
            throw new IllegalArgumentException("Datagramme invalide : " + data);
        }
        return new Position(p[1], p[0],
                Double.parseDouble(p[2]), Double.parseDouble(p[3]),
                Double.parseDouble(p[4]), Integer.parseInt(p[5]), Long.parseLong(p[6]));
    }

    public String toDatagram() {
        return ligne + ";" + idBus + ";" + (int) x + ";" + (int) y + ";"
                + (int) vitesse + ";" + passagers + ";" + timestamp;
    }

    public String getIdBus() { return idBus; }
    public String getLigne() { return ligne; }
    public double getX() { return x; }
    public double getY() { return y; }
    public double getVitesse() { return vitesse; }
    public int getPassagers() { return passagers; }
    public long getTimestamp() { return timestamp; }

    @Override
    public String toString() {
        return idBus + "(" + ligne + ") @(" + (int) x + "," + (int) y + ") "
                + (int) vitesse + " km/h, " + passagers + " passagers";
    }
}
