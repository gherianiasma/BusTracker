package tn.fss.bustracker.client.signalement;

import tn.fss.bustracker.common.config.JmsNames;
import tn.fss.bustracker.common.jms.JmsConnection;
import tn.fss.bustracker.common.model.Signalement;

import javax.jms.DeliveryMode;
import javax.jms.JMSException;
import javax.jms.MessageProducer;
import javax.jms.ObjectMessage;
import javax.jms.Session;

/**
 * Envoi d'un signalement étudiant sur queue.signalements (point à point, persistant).
 * Connexion ouverte à la demande : un étudiant signale rarement.
 */
public final class SignalementSender {

    private SignalementSender() {
    }

    public static void envoyer(Signalement s) throws JMSException {
        try (JmsConnection jms = JmsConnection.ouvrir(null)) {
            Session session = jms.session(false, Session.AUTO_ACKNOWLEDGE);
            MessageProducer producer = session.createProducer(jms.destination(JmsNames.QUEUE_SIGNALEMENTS));
            producer.setDeliveryMode(DeliveryMode.PERSISTENT);
            ObjectMessage m = session.createObjectMessage(s);
            m.setStringProperty("type", s.getType().name());
            m.setStringProperty("ligne", s.getLigne());
            producer.send(m);
        }
    }
}
