package tn.fss.bustracker.common.jms;

import tn.fss.bustracker.common.config.JmsNames;
import tn.fss.bustracker.common.model.Perturbation;
import tn.fss.bustracker.common.model.Position;

import javax.jms.Connection;
import javax.jms.JMSException;
import javax.jms.MapMessage;
import javax.jms.Message;
import javax.jms.MessageConsumer;
import javax.jms.ObjectMessage;
import javax.jms.Session;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Abonnement sélectif aux topics de positions (topic.bus.L1, L2, L3) et au topic
 * des perturbations. Utilisé par la carte en direct et par l'écran d'arrêt.
 *
 * <p>Une session JMS est mono-thread : chaque ligne a donc sa propre session et son
 * propre consommateur. Se désabonner d'une ligne revient à fermer sa session.</p>
 *
 * <p>Les méthodes de l'{@link Ecouteur} sont appelées dans les threads de JMS : une
 * interface Swing doit repasser par SwingUtilities.invokeLater.</p>
 */
public class AbonnementTopicsBus implements AutoCloseable {

    /** Reçoit les messages des topics. */
    public interface Ecouteur {
        void positionRecue(Position position);

        void perturbationRecue(Perturbation perturbation);

        /** Erreur de connexion au broker (broker arrêté, réseau coupé...). */
        default void erreur(Exception e) {
            e.printStackTrace();
        }
    }

    private final Ecouteur ecouteur;
    private final Map<String, Session> sessionsParLigne = new HashMap<>();
    private Connection connexion;
    private Session sessionPerturbations;

    public AbonnementTopicsBus(Ecouteur ecouteur) {
        this.ecouteur = ecouteur;
    }

    /** Se connecte au broker et s'abonne au topic des perturbations. */
    public synchronized void connecter() throws JMSException {
        if (connexion != null) {
            return;
        }
        connexion = FabriqueJms.connectionFactory().createConnection();
        connexion.setExceptionListener(ecouteur::erreur);
        sessionPerturbations = connexion.createSession(false, Session.AUTO_ACKNOWLEDGE);
        MessageConsumer c = sessionPerturbations.createConsumer(
                sessionPerturbations.createTopic(JmsNames.TOPIC_PERTURBATIONS));
        c.setMessageListener(this::traiterPerturbation);
        // sans start(), aucun message ne serait délivré
        connexion.start();
    }

    /** S'abonne au topic de la ligne donnée (sans effet si déjà abonné). */
    public synchronized void abonner(String ligne) throws JMSException {
        if (connexion == null) {
            throw new IllegalStateException("connecter() doit être appelé avant abonner()");
        }
        if (sessionsParLigne.containsKey(ligne)) {
            return;
        }
        Session s = connexion.createSession(false, Session.AUTO_ACKNOWLEDGE);
        MessageConsumer c = s.createConsumer(s.createTopic(JmsNames.topicBus(ligne)));
        c.setMessageListener(this::traiterPosition);
        sessionsParLigne.put(ligne, s);
    }

    /** Se désabonne du topic de la ligne donnée. */
    public synchronized void desabonner(String ligne) {
        Session s = sessionsParLigne.remove(ligne);
        if (s != null) {
            try {
                s.close();
            } catch (JMSException e) {
                ecouteur.erreur(e);
            }
        }
    }

    /** Remplace les abonnements actuels par les lignes données. */
    public synchronized void abonnerSeulement(Set<String> lignes) throws JMSException {
        for (String l : new HashSet<>(sessionsParLigne.keySet())) {
            if (!lignes.contains(l)) {
                desabonner(l);
            }
        }
        for (String l : lignes) {
            abonner(l);
        }
    }

    public synchronized Set<String> lignesAbonnees() {
        return Collections.unmodifiableSet(new HashSet<>(sessionsParLigne.keySet()));
    }

    private void traiterPosition(Message m) {
        try {
            if (m instanceof ObjectMessage) {
                Object o = ((ObjectMessage) m).getObject();
                if (o instanceof Position) {
                    ecouteur.positionRecue((Position) o);
                }
            }
        } catch (JMSException e) {
            ecouteur.erreur(e);
        }
    }

    private void traiterPerturbation(Message m) {
        try {
            if (m instanceof MapMessage) {
                ecouteur.perturbationRecue(Perturbation.lireDepuis((MapMessage) m));
            }
        } catch (JMSException | IllegalArgumentException e) {
            ecouteur.erreur(e);
        }
    }

    @Override
    public synchronized void close() {
        sessionsParLigne.clear();
        if (connexion != null) {
            try {
                // fermer la connexion ferme aussi toutes ses sessions
                connexion.close();
            } catch (JMSException e) {
                ecouteur.erreur(e);
            } finally {
                connexion = null;
            }
        }
    }
}
