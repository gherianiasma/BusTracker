package tn.fss.bustracker.common.jms;

import tn.fss.bustracker.common.config.JmsNames;
import tn.fss.bustracker.common.model.Perturbation;
import tn.fss.bustracker.common.model.Position;

import javax.jms.JMSException;
import javax.jms.Message;
import javax.jms.MessageConsumer;
import javax.jms.ObjectMessage;
import javax.jms.Session;
import javax.jms.TextMessage;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Abonnement sélectif aux topics de positions (topic.bus.L1, L2, L3) et au topic
 * des perturbations. Utilisé par la carte en direct et par l'écran d'arrêt.
 *
 * <p>La connexion est obtenue par JNDI avec {@link JmsConnection} (reconnexion automatique
 * si le broker redémarre). Une session JMS est mono-thread : chaque ligne a donc sa propre
 * session et son propre consommateur ; se désabonner revient à fermer cette session.</p>
 *
 * <p>Les méthodes de l'{@link Ecouteur} sont appelées dans les threads de JMS : une
 * interface Swing doit repasser par SwingUtilities.invokeLater.</p>
 */
public class AbonnementTopicsBus implements AutoCloseable {

    /** Reçoit les messages des topics. */
    public interface Ecouteur {
        void positionRecue(Position position);

        void perturbationRecue(Perturbation perturbation);

        /** Erreur JMS (broker arrêté, message illisible...). */
        default void erreur(Exception e) {
            System.err.println("JMS : " + e.getMessage());
        }
    }

    private final Ecouteur ecouteur;
    private final Map<String, Session> sessionsParLigne = new HashMap<>();
    private JmsConnection jms;

    public AbonnementTopicsBus(Ecouteur ecouteur) {
        this.ecouteur = ecouteur;
    }

    /** Se connecte au broker et s'abonne au topic des perturbations. */
    public synchronized void connecter() throws JMSException {
        if (jms != null) {
            return;
        }
        JmsConnection c = JmsConnection.ouvrir(null); // ouvrir() démarre déjà la connexion
        try {
            c.getConnection().setExceptionListener(ecouteur::erreur);
            Session s = c.session(false, Session.AUTO_ACKNOWLEDGE);
            MessageConsumer consommateur = s.createConsumer(c.destination(JmsNames.TOPIC_PERTURBATIONS));
            consommateur.setMessageListener(this::traiterPerturbation);
        } catch (JMSException e) {
            c.close();
            throw e;
        }
        jms = c;
    }

    public synchronized boolean estConnecte() {
        return jms != null;
    }

    /** S'abonne au topic de la ligne donnée (sans effet si déjà abonné). */
    public synchronized void abonner(String ligne) throws JMSException {
        if (jms == null) {
            throw new IllegalStateException("connecter() doit être appelé avant abonner()");
        }
        if (sessionsParLigne.containsKey(ligne)) {
            return;
        }
        Session s = jms.session(false, Session.AUTO_ACKNOWLEDGE);
        MessageConsumer c = s.createConsumer(jms.destination(JmsNames.topicBus(ligne)));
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
            Position p = null;
            if (m instanceof ObjectMessage) {
                Object o = ((ObjectMessage) m).getObject();
                if (o instanceof Position) {
                    p = (Position) o;
                }
            } else if (m instanceof TextMessage) {
                // tolère aussi une position au format du datagramme UDP
                p = Position.fromDatagram(((TextMessage) m).getText());
            }
            if (p != null) {
                ecouteur.positionRecue(p);
            }
        } catch (JMSException | IllegalArgumentException e) {
            ecouteur.erreur(e);
        }
    }

    private void traiterPerturbation(Message m) {
        try {
            Perturbation p = Perturbation.lireDepuis(m);
            if (p != null) {
                ecouteur.perturbationRecue(p);
            }
        } catch (JMSException e) {
            ecouteur.erreur(e);
        }
    }

    @Override
    public synchronized void close() {
        sessionsParLigne.clear();
        if (jms != null) {
            jms.close(); // ferme aussi toutes les sessions
            jms = null;
        }
    }
}
