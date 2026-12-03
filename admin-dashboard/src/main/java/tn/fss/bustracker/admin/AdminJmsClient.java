package tn.fss.bustracker.admin;

import tn.fss.bustracker.common.config.JmsNames;
import tn.fss.bustracker.common.jms.JmsConnection;
import tn.fss.bustracker.common.model.Incident;
import tn.fss.bustracker.common.model.Signalement;
import tn.fss.bustracker.common.model.Statistiques;

import javax.jms.JMSException;
import javax.jms.Message;
import javax.jms.MessageConsumer;
import javax.jms.MessageProducer;
import javax.jms.ObjectMessage;
import javax.jms.Session;
import javax.jms.TextMessage;
import java.io.Serializable;

/**
 * Côté JMS du tableau de bord :
 * - abonné à topic.admin (incidents, signalements, statistiques publiés par le serveur central) ;
 * - publie les annonces de l'administrateur sur topic.perturbations.
 */
public class AdminJmsClient implements AutoCloseable {

    /** Réactions de l'interface (appelées dans le thread JMS). */
    public interface Ecouteur {
        void incident(Incident i);

        void signalement(Signalement s);

        void statistiques(Statistiques s);
    }

    private final JmsConnection jms;
    private final Session sessionPublication;
    private final MessageProducer annonces;

    public AdminJmsClient(Ecouteur ecouteur) throws JMSException {
        jms = JmsConnection.ouvrir(null);

        Session sessionAbonnement = jms.session(false, Session.AUTO_ACKNOWLEDGE);
        MessageConsumer consumer = sessionAbonnement.createConsumer(jms.destination(JmsNames.TOPIC_ADMIN));
        consumer.setMessageListener(m -> dispatcher(m, ecouteur));

        sessionPublication = jms.session(false, Session.AUTO_ACKNOWLEDGE);
        annonces = sessionPublication.createProducer(jms.destination(JmsNames.TOPIC_PERTURBATIONS));
        annonces.setTimeToLive(10 * 60 * 1000L);
    }

    private static void dispatcher(Message m, Ecouteur e) {
        try {
            if (!(m instanceof ObjectMessage)) {
                return;
            }
            Serializable o = ((ObjectMessage) m).getObject();
            if (o instanceof Incident) {
                e.incident((Incident) o);
            } else if (o instanceof Signalement) {
                e.signalement((Signalement) o);
            } else if (o instanceof Statistiques) {
                e.statistiques((Statistiques) o);
            }
        } catch (JMSException ex) {
            System.err.println("Message admin illisible : " + ex.getMessage());
        }
    }

    /** Annonce à tous (ligne = null) ou à une ligne. */
    public synchronized void annoncer(String ligne, String texte) throws JMSException {
        TextMessage m = sessionPublication.createTextMessage("📢 Centre : " + texte);
        if (ligne != null) {
            m.setStringProperty("ligne", ligne);
        }
        annonces.send(m);
    }

    @Override
    public void close() {
        jms.close();
    }
}
