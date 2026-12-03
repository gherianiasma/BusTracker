package tn.fss.bustracker.chauffeur;

import tn.fss.bustracker.common.config.JmsNames;
import tn.fss.bustracker.common.jms.JmsConnection;
import tn.fss.bustracker.common.model.Incident;

import javax.jms.DeliveryMode;
import javax.jms.JMSException;
import javax.jms.MessageConsumer;
import javax.jms.MessageProducer;
import javax.jms.ObjectMessage;
import javax.jms.Session;
import javax.jms.TextMessage;
import java.util.function.Consumer;

/**
 * Émission des incidents vers queue.incidents (point à point).
 * - mode PERSISTENT : l'incident est conservé par le broker même si personne
 *   ne le traite encore, ou si le broker redémarre ;
 * - priorité JMS selon le type (ACCIDENT 9 ... AUTRE 2).
 * Écoute aussi topic.perturbations pour afficher les messages du centre.
 */
public class IncidentSender implements AutoCloseable {

    private final JmsConnection jms;
    private final Session session;
    private final MessageProducer producer;

    public IncidentSender() throws JMSException {
        jms = JmsConnection.ouvrir(null);
        session = jms.session(false, Session.AUTO_ACKNOWLEDGE);
        producer = session.createProducer(jms.destination(JmsNames.QUEUE_INCIDENTS));
        producer.setDeliveryMode(DeliveryMode.PERSISTENT);
    }

    /** Envoi synchronisé : une session JMS ne doit pas être utilisée par deux threads à la fois. */
    public synchronized void envoyer(Incident incident) throws JMSException {
        ObjectMessage m = session.createObjectMessage(incident);
        // propriétés utilisables dans des sélecteurs JMS
        m.setStringProperty("type", incident.getType().name());
        m.setStringProperty("ligne", incident.getLigne());
        m.setStringProperty("bus", incident.getIdBus());
        producer.send(m, DeliveryMode.PERSISTENT, incident.getPriorite(), 0);
    }

    /** Abonnement aux messages diffusés sur topic.perturbations (session dédiée). */
    public void ecouterPerturbations(Consumer<String> ecouteur) throws JMSException {
        Session s = jms.session(false, Session.AUTO_ACKNOWLEDGE);
        MessageConsumer consumer = s.createConsumer(jms.destination(JmsNames.TOPIC_PERTURBATIONS));
        consumer.setMessageListener(m -> {
            try {
                if (m instanceof TextMessage) {
                    ecouteur.accept(((TextMessage) m).getText());
                } else if (m instanceof ObjectMessage) {
                    ecouteur.accept(String.valueOf(((ObjectMessage) m).getObject()));
                }
            } catch (JMSException e) {
                System.err.println("Message illisible : " + e.getMessage());
            }
        });
    }

    @Override
    public void close() {
        jms.close();
    }
}
