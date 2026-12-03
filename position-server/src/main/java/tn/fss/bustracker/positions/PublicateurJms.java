package tn.fss.bustracker.positions;

import tn.fss.bustracker.common.config.JmsNames;
import tn.fss.bustracker.common.config.Ports;
import tn.fss.bustracker.common.config.TempsReel;
import tn.fss.bustracker.common.jms.FabriqueJms;
import tn.fss.bustracker.common.model.Perturbation;
import tn.fss.bustracker.common.model.Position;

import javax.jms.Connection;
import javax.jms.DeliveryMode;
import javax.jms.JMSException;
import javax.jms.Message;
import javax.jms.MessageProducer;
import javax.jms.ObjectMessage;
import javax.jms.Session;
import javax.jms.TextMessage;
import javax.jms.Topic;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Publie les positions sur topic.bus.Lx et les perturbations sur topic.perturbations.
 *
 * <ul>
 *   <li>Positions : ObjectMessage NON_PERSISTENT avec une durée de vie (setTimeToLive) :
 *       une position périmée est supprimée par le broker au lieu d'être livrée.</li>
 *   <li>Perturbations : TextMessage + propriété « ligne », priorité plus haute que les positions.</li>
 * </ul>
 *
 * <p>La connexion n'utilise pas le transport failover : si le broker tombe, un envoi
 * bloquerait le thread de réception UDP. On gère donc la reconnexion nous-mêmes.</p>
 *
 * <p>Une session JMS ne doit être utilisée que par un thread à la fois : les méthodes
 * de publication sont synchronisées (thread UDP + thread de surveillance).</p>
 *
 * <p>Si le broker est arrêté, les publications échouent sans bloquer la réception UDP,
 * et une reconnexion est retentée au plus toutes les {@value #DELAI_RECONNEXION_MS} ms.</p>
 */
public class PublicateurJms implements AutoCloseable {

    private static final long DELAI_RECONNEXION_MS = 5000;
    private static final int PRIORITE_POSITION = 4;
    private static final int PRIORITE_PERTURBATION = 7;
    /** une perturbation n'a plus d'intérêt après 10 minutes */
    private static final long TTL_PERTURBATION_MS = 10 * 60 * 1000L;

    private final Map<String, Topic> topics = new HashMap<>();
    private final AtomicLong publiees = new AtomicLong();
    private final AtomicLong perdues = new AtomicLong();

    private Connection connexion;
    private Session session;
    private MessageProducer producteur;
    private long derniereTentative;

    /** Connexion au broker ; renvoie false si le broker est injoignable. */
    public synchronized boolean connecter() {
        derniereTentative = System.currentTimeMillis();
        try {
            connexion = FabriqueJms.connectionFactory().createConnection();
            connexion.setExceptionListener(e -> {
                Journal.erreur("connexion JMS perdue", e);
                deconnecter();
            });
            connexion.start();
            session = connexion.createSession(false, Session.AUTO_ACKNOWLEDGE);
            // producteur "anonyme" : la destination est donnée à chaque envoi
            producteur = session.createProducer(null);
            topics.clear();
            Journal.info("Connecté au broker JMS " + Ports.brokerUrl());
            return true;
        } catch (JMSException e) {
            Journal.erreur("broker JMS injoignable (" + Ports.brokerUrl() + ")", e);
            deconnecter();
            return false;
        }
    }

    /** Publie une position sur le topic de sa ligne. */
    public synchronized void publierPosition(Position p) {
        if (!pret()) {
            perdues.incrementAndGet();
            return;
        }
        try {
            ObjectMessage m = session.createObjectMessage(p);
            // propriétés : permettent un filtrage par sélecteur côté abonné
            m.setStringProperty("idBus", p.getIdBus());
            m.setStringProperty("ligne", p.getLigne());
            envoyer(JmsNames.topicBus(p.getLigne()), m, DeliveryMode.NON_PERSISTENT,
                    PRIORITE_POSITION, TempsReel.TTL_POSITION_MS);
        } catch (JMSException e) {
            echec("publication de la position de " + p.getIdBus(), e);
        }
    }

    /** Publie une perturbation sur topic.perturbations. */
    public synchronized void publierPerturbation(Perturbation pb) {
        if (!pret()) {
            perdues.incrementAndGet();
            return;
        }
        try {
            // même format que le serveur central : texte + propriété « ligne »
            TextMessage m = session.createTextMessage();
            pb.ecrireDans(m);
            envoyer(JmsNames.TOPIC_PERTURBATIONS, m, DeliveryMode.NON_PERSISTENT, PRIORITE_PERTURBATION,
                    TTL_PERTURBATION_MS);
            Journal.info("Perturbation publiée : " + pb);
        } catch (JMSException e) {
            echec("publication d'une perturbation", e);
        }
    }

    private void envoyer(String nomTopic, Message m, int mode, int priorite, long ttl) throws JMSException {
        Topic t = topics.get(nomTopic);
        if (t == null) {
            t = session.createTopic(nomTopic);
            topics.put(nomTopic, t);
        }
        producteur.send(t, m, mode, priorite, ttl);
        publiees.incrementAndGet();
    }

    /** Vrai si la session est utilisable ; sinon retente une connexion de temps en temps. */
    private boolean pret() {
        if (session != null) {
            return true;
        }
        if (System.currentTimeMillis() - derniereTentative >= DELAI_RECONNEXION_MS) {
            return connecter();
        }
        return false;
    }

    private void echec(String quoi, JMSException e) {
        perdues.incrementAndGet();
        Journal.erreur(quoi, e);
        deconnecter();
    }

    private synchronized void deconnecter() {
        Connection c = connexion;
        connexion = null;
        session = null;
        producteur = null;
        if (c != null) {
            try {
                c.close();
            } catch (JMSException ignore) {
                // la connexion est déjà inutilisable
            }
        }
    }

    public synchronized boolean estConnecte() {
        return session != null;
    }

    public long getPubliees() { return publiees.get(); }
    public long getPerdues() { return perdues.get(); }

    @Override
    public void close() {
        deconnecter();
    }
}
