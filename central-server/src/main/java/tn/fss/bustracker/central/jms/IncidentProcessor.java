package tn.fss.bustracker.central.jms;

import tn.fss.bustracker.central.SuiviIncidents;
import tn.fss.bustracker.common.config.JmsNames;
import tn.fss.bustracker.common.jms.JmsConnection;
import tn.fss.bustracker.common.model.Incident;

import javax.jms.JMSException;
import javax.jms.Message;
import javax.jms.MessageConsumer;
import javax.jms.ObjectMessage;
import javax.jms.Session;

/**
 * Consommateur de queue.incidents en mode CLIENT_ACKNOWLEDGE.
 *
 * Le message n'est acquitté (acknowledge) qu'APRÈS son traitement complet :
 * si le serveur plante en cours de route, le broker redélivrera l'incident.
 * En cas d'erreur, session.recover() demande une nouvelle livraison.
 * Le broker livre les messages par ordre de priorité JMS (ACCIDENT avant BUS_PLEIN).
 */
public class IncidentProcessor implements Runnable {

    private final JmsConnection jms;
    private final DiffuseurJms diffuseur;
    private final SuiviIncidents suivi;
    private volatile boolean actif = true;

    public IncidentProcessor(JmsConnection jms, DiffuseurJms diffuseur, SuiviIncidents suivi) {
        this.jms = jms;
        this.diffuseur = diffuseur;
        this.suivi = suivi;
    }

    public Thread demarrer() {
        Thread t = new Thread(this, "traitement-incidents");
        t.setDaemon(true);
        t.start();
        return t;
    }

    public void arreter() {
        actif = false;
    }

    @Override
    public void run() {
        try {
            Session session = jms.session(false, Session.CLIENT_ACKNOWLEDGE);
            MessageConsumer consumer = session.createConsumer(jms.destination(JmsNames.QUEUE_INCIDENTS));
            System.out.println("Traitement des incidents sur " + JmsNames.QUEUE_INCIDENTS + " (CLIENT_ACKNOWLEDGE)");
            while (actif) {
                Message m = consumer.receive(1000);
                if (m == null) {
                    continue;
                }
                try {
                    traiter(m);
                    m.acknowledge();
                } catch (Exception e) {
                    System.err.println("Échec du traitement, redélivrance demandée : " + e.getMessage());
                    session.recover();
                }
            }
            session.close();
        } catch (JMSException e) {
            System.err.println("Traitement des incidents arrêté : " + e.getMessage());
        }
    }

    private void traiter(Message m) throws JMSException {
        if (!(m instanceof ObjectMessage) || !(((ObjectMessage) m).getObject() instanceof Incident)) {
            System.err.println("Message ignoré sur la queue incidents : " + m);
            return;
        }
        Incident incident = (Incident) ((ObjectMessage) m).getObject();
        System.out.println("[incident] prio " + m.getJMSPriority() + (m.getJMSRedelivered() ? " (redélivré) " : " ")
                + incident);

        suivi.ajouter(incident);
        diffuseur.perturbation(incident.getLigne(), incident.toMessagePerturbation());
        diffuseur.admin("INCIDENT", incident);
    }
}
