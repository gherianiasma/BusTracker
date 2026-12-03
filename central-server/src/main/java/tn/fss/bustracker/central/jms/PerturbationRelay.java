package tn.fss.bustracker.central.jms;

import tn.fss.bustracker.central.AlerteManager;
import tn.fss.bustracker.common.config.JmsNames;
import tn.fss.bustracker.common.jms.JmsConnection;

import javax.jms.JMSException;
import javax.jms.MessageConsumer;
import javax.jms.Session;
import javax.jms.TextMessage;

/**
 * Relais topic.perturbations → callbacks RMI.
 * Toute perturbation (incident chauffeur, bus immobile détecté par le serveur de positions,
 * annonce de l'admin) est transmise aux étudiants qui ont une alerte sur la ligne concernée.
 */
public class PerturbationRelay {

    private final AlerteManager alertes;

    public PerturbationRelay(AlerteManager alertes) {
        this.alertes = alertes;
    }

    public void demarrer(JmsConnection jms) throws JMSException {
        Session session = jms.session(false, Session.AUTO_ACKNOWLEDGE);
        MessageConsumer consumer = session.createConsumer(jms.destination(JmsNames.TOPIC_PERTURBATIONS));
        consumer.setMessageListener(m -> {
            try {
                if (m instanceof TextMessage) {
                    String ligne = m.getStringProperty("ligne");
                    alertes.diffuserPerturbation(ligne, ((TextMessage) m).getText());
                }
            } catch (JMSException e) {
                System.err.println("Perturbation illisible : " + e.getMessage());
            }
        });
    }
}
