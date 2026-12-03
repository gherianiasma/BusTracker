package tn.fss.bustracker.central.jms;

import tn.fss.bustracker.central.PositionStore;
import tn.fss.bustracker.common.config.JmsNames;
import tn.fss.bustracker.common.jms.JmsConnection;
import tn.fss.bustracker.common.model.Position;

import javax.jms.JMSException;
import javax.jms.Message;
import javax.jms.MessageConsumer;
import javax.jms.ObjectMessage;
import javax.jms.Session;
import javax.jms.TextMessage;

/**
 * Abonné JMS aux positions publiées par le serveur de positions sur topic.bus.Lx.
 * Le joker ActiveMQ « topic.bus.> » permet de recevoir toutes les lignes avec un seul abonnement.
 * Accepte un ObjectMessage (Position) ou un TextMessage au format du datagramme UDP.
 */
public class PositionSubscriber implements AutoCloseable {

    private final PositionStore store;
    private JmsConnection jms;

    public PositionSubscriber(PositionStore store) {
        this.store = store;
    }

    public void demarrer() throws JMSException {
        jms = JmsConnection.ouvrir(null);
        Session session = jms.session(false, Session.AUTO_ACKNOWLEDGE);
        MessageConsumer consumer = session.createConsumer(jms.destination(JmsNames.TOPIC_BUS_ALL));
        consumer.setMessageListener(this::onMessage);
        System.out.println("Abonné aux positions sur " + JmsNames.TOPIC_BUS_ALL);
    }

    private void onMessage(Message m) {
        try {
            Position p = null;
            if (m instanceof ObjectMessage && ((ObjectMessage) m).getObject() instanceof Position) {
                p = (Position) ((ObjectMessage) m).getObject();
            } else if (m instanceof TextMessage) {
                p = Position.fromDatagram(((TextMessage) m).getText());
            }
            if (p != null) {
                store.mettreAJour(p);
            }
        } catch (JMSException | IllegalArgumentException e) {
            System.err.println("Position ignorée : " + e.getMessage());
        }
    }

    @Override
    public void close() {
        if (jms != null) {
            jms.close();
        }
    }
}
