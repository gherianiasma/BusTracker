package tn.fss.bustracker.chat;

import tn.fss.bustracker.common.config.JmsNames;
import tn.fss.bustracker.common.jms.JmsConnection;
import tn.fss.bustracker.common.model.Perturbation;

import javax.jms.JMSException;
import javax.jms.MessageConsumer;
import javax.jms.Session;

/**
 * Pont JMS -&gt; chat : chaque perturbation publiée sur topic.perturbations est postée
 * comme message système dans le salon de sa ligne (et dans le salon général).
 */
public class PontPerturbations implements AutoCloseable {

    private final JmsConnection jms;

    public PontPerturbations(ServeurChat serveur) throws JMSException {
        jms = JmsConnection.ouvrir(null);
        try {
            Session s = jms.session(false, Session.AUTO_ACKNOWLEDGE);
            MessageConsumer c = s.createConsumer(jms.destination(JmsNames.TOPIC_PERTURBATIONS));
            c.setMessageListener(m -> {
                try {
                    Perturbation p = Perturbation.lireDepuis(m);
                    if (p == null) {
                        return;
                    }
                    String texte = "⚠ " + p.getMessage();
                    if (p.getLigne() != null) {
                        serveur.diffuserSysteme(p.getLigne(), texte);
                    }
                    serveur.diffuserSysteme(Protocole.SALON_PAR_DEFAUT, texte);
                } catch (JMSException e) {
                    System.err.println("Perturbation illisible : " + e.getMessage());
                }
            });
        } catch (JMSException e) {
            jms.close();
            throw e;
        }
    }

    @Override
    public void close() {
        jms.close();
    }
}
