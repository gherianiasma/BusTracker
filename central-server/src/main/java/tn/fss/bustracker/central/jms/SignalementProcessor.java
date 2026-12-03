package tn.fss.bustracker.central.jms;

import tn.fss.bustracker.central.SuiviIncidents;
import tn.fss.bustracker.common.config.JmsNames;
import tn.fss.bustracker.common.jms.JmsConnection;
import tn.fss.bustracker.common.model.Signalement;

import javax.jms.JMSException;
import javax.jms.Message;
import javax.jms.MessageConsumer;
import javax.jms.ObjectMessage;
import javax.jms.Session;

/**
 * Consommateur asynchrone (MessageListener) de queue.signalements :
 * comptabilise chaque signalement et le transmet au tableau de bord via topic.admin.
 */
public class SignalementProcessor {

    private final DiffuseurJms diffuseur;
    private final SuiviIncidents suivi;

    public SignalementProcessor(DiffuseurJms diffuseur, SuiviIncidents suivi) {
        this.diffuseur = diffuseur;
        this.suivi = suivi;
    }

    public void demarrer(JmsConnection jms) throws JMSException {
        Session session = jms.session(false, Session.AUTO_ACKNOWLEDGE);
        MessageConsumer consumer = session.createConsumer(jms.destination(JmsNames.QUEUE_SIGNALEMENTS));
        consumer.setMessageListener(this::onMessage);
        System.out.println("Réception des signalements sur " + JmsNames.QUEUE_SIGNALEMENTS);
    }

    private void onMessage(Message m) {
        try {
            if (m instanceof ObjectMessage && ((ObjectMessage) m).getObject() instanceof Signalement) {
                Signalement s = (Signalement) ((ObjectMessage) m).getObject();
                System.out.println("[signalement] " + s);
                suivi.ajouterSignalement();
                diffuseur.admin("SIGNALEMENT", s);
            }
        } catch (JMSException e) {
            System.err.println("Signalement illisible : " + e.getMessage());
        }
    }
}
