package tn.fss.bustracker.central.jms;

import tn.fss.bustracker.common.config.JmsNames;
import tn.fss.bustracker.common.jms.JmsConnection;

import javax.jms.JMSException;
import javax.jms.Message;
import javax.jms.MessageProducer;
import javax.jms.ObjectMessage;
import javax.jms.Session;
import java.io.Serializable;

/**
 * Publication du serveur central sur les topics :
 * - topic.perturbations : messages texte pour les étudiants et les chauffeurs ;
 * - topic.admin : objets (Incident, Signalement, Statistiques) pour le tableau de bord.
 * Session dédiée, méthodes synchronisées (une session JMS n'est pas thread-safe).
 */
public class DiffuseurJms {

    /** Propriété JMS indiquant le contenu d'un message de topic.admin. */
    public static final String PROP_TYPE = "kind";

    private final Session session;
    private final MessageProducer perturbations;
    private final MessageProducer admin;

    public DiffuseurJms(JmsConnection jms) throws JMSException {
        session = jms.session(false, Session.AUTO_ACKNOWLEDGE);
        perturbations = session.createProducer(jms.destination(JmsNames.TOPIC_PERTURBATIONS));
        admin = session.createProducer(jms.destination(JmsNames.TOPIC_ADMIN));
        // une perturbation n'a plus d'intérêt après 10 minutes
        perturbations.setTimeToLive(10 * 60 * 1000L);
        // une statistique est vite périmée
        admin.setTimeToLive(60 * 1000L);
    }

    public synchronized void perturbation(String ligne, String texte) throws JMSException {
        Message m = session.createTextMessage(texte);
        if (ligne != null) {
            m.setStringProperty("ligne", ligne);
        }
        perturbations.send(m);
    }

    public synchronized void admin(String type, Serializable contenu) throws JMSException {
        ObjectMessage m = session.createObjectMessage(contenu);
        m.setStringProperty(PROP_TYPE, type);
        admin.send(m);
    }
}
