package tn.fss.bustracker.common.model;

import javax.jms.JMSException;
import javax.jms.Message;
import javax.jms.TextMessage;
import java.io.Serializable;

/**
 * Perturbation diffusée sur topic.perturbations.
 *
 * <p>Format du message (commun à tous les modules) : un {@link TextMessage} dont le texte
 * est lisible par un humain, avec les propriétés JMS « ligne », « type » et « idBus ».
 * La propriété « ligne » permet de filtrer avec un sélecteur (ex. "ligne = 'L1'") et sert
 * au serveur central pour relayer la perturbation aux alertes RMI de la ligne.</p>
 */
public class Perturbation implements Serializable {

    private static final long serialVersionUID = 1L;

    public enum Type {
        HORS_LIGNE("Bus hors ligne"),
        IMMOBILE("Bus immobile"),
        RETABLI("Service rétabli"),
        /** message sans type précis : incident chauffeur, annonce de l'administration... */
        INFO("Information");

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

    /** Remplit un TextMessage JMS avec cette perturbation. */
    public void ecrireDans(TextMessage m) throws JMSException {
        m.setText(message);
        m.setStringProperty("type", type.name());
        if (ligne != null) {
            m.setStringProperty("ligne", ligne);
        }
        if (idBus != null) {
            m.setStringProperty("idBus", idBus);
        }
    }

    /**
     * Lit une perturbation reçue. Les messages publiés par les autres modules (incidents,
     * annonces) n'ont pas toujours de type : ils deviennent des perturbations INFO.
     *
     * @return la perturbation, ou null si le message n'est pas un TextMessage
     */
    public static Perturbation lireDepuis(Message m) throws JMSException {
        if (!(m instanceof TextMessage)) {
            return null;
        }
        Type type = Type.INFO;
        String t = m.getStringProperty("type");
        if (t != null) {
            try {
                type = Type.valueOf(t);
            } catch (IllegalArgumentException e) {
                type = Type.INFO;
            }
        }
        long horodatage = m.getJMSTimestamp() > 0 ? m.getJMSTimestamp() : System.currentTimeMillis();
        return new Perturbation(type, m.getStringProperty("idBus"), m.getStringProperty("ligne"),
                ((TextMessage) m).getText(), horodatage);
    }

    @Override
    public String toString() {
        return "[" + type.getLibelle() + "] " + message;
    }
}
