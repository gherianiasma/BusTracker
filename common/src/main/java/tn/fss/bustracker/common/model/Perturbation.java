package tn.fss.bustracker.common.model;

import javax.jms.JMSException;
import javax.jms.MapMessage;
import java.io.Serializable;

/**
 * Perturbation détectée automatiquement par le serveur de positions et diffusée
 * sur topic.perturbations (bus hors ligne, bus immobile, retour à la normale).
 *
 * <p>Elle voyage dans un {@link MapMessage} (clé / valeur) : tous les clients peuvent
 * la lire sans partager de classe Java.</p>
 */
public class Perturbation implements Serializable {

    private static final long serialVersionUID = 1L;

    public enum Type {
        HORS_LIGNE("Bus hors ligne"),
        IMMOBILE("Bus immobile"),
        RETABLI("Service rétabli");

        private final String libelle;

        Type(String libelle) {
            this.libelle = libelle;
        }

        public String getLibelle() { return libelle; }
    }

    private final Type type;
    private final String idBus;
    private final String ligne;
    private final String message;
    private final long timestamp;

    public Perturbation(Type type, String idBus, String ligne, String message) {
        this(type, idBus, ligne, message, System.currentTimeMillis());
    }

    private Perturbation(Type type, String idBus, String ligne, String message, long timestamp) {
        this.type = type;
        this.idBus = idBus;
        this.ligne = ligne;
        this.message = message;
        this.timestamp = timestamp;
    }

    public Type getType() { return type; }
    public String getIdBus() { return idBus; }
    public String getLigne() { return ligne; }
    public String getMessage() { return message; }
    public long getTimestamp() { return timestamp; }

    /** Copie la perturbation dans un MapMessage JMS. */
    public void ecrireDans(MapMessage m) throws JMSException {
        m.setString("type", type.name());
        m.setString("idBus", idBus);
        m.setString("ligne", ligne);
        m.setString("message", message);
        m.setLong("timestamp", timestamp);
        // propriété utilisable par un sélecteur JMS : "ligne = 'L1'"
        m.setStringProperty("ligne", ligne);
    }

    /** Reconstruit une perturbation à partir d'un MapMessage JMS. */
    public static Perturbation lireDepuis(MapMessage m) throws JMSException {
        return new Perturbation(Type.valueOf(m.getString("type")), m.getString("idBus"),
                m.getString("ligne"), m.getString("message"), m.getLong("timestamp"));
    }

    @Override
    public String toString() {
        return "[" + type.getLibelle() + "] " + message;
    }
}
