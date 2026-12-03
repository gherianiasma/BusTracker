package tn.fss.bustracker.common.jms;

import org.apache.activemq.ActiveMQConnectionFactory;
import tn.fss.bustracker.common.config.JmsNames;
import tn.fss.bustracker.common.config.Ports;

import javax.jms.Connection;
import javax.jms.ConnectionFactory;
import javax.jms.Destination;
import javax.jms.JMSException;
import javax.jms.Session;
import javax.naming.Context;
import javax.naming.InitialContext;
import javax.naming.NamingException;
import java.util.Arrays;
import java.util.Hashtable;

/**
 * Classe utilitaire d'accès à ActiveMQ.
 * La fabrique de connexions et les destinations sont obtenues par lookup JNDI
 * (fournisseur ActiveMQInitialContextFactory), comme dans le cours.
 *
 * <pre>
 * try (JmsConnection jms = JmsConnection.ouvrir("chauffeur-BUS03")) {
 *     Session s = jms.session(false, Session.AUTO_ACKNOWLEDGE);
 *     MessageProducer p = s.createProducer(jms.destination(JmsNames.QUEUE_INCIDENTS));
 *     ...
 * }
 * </pre>
 */
public final class JmsConnection implements AutoCloseable {

    private final Context jndi;
    private final Connection connection;

    private JmsConnection(Context jndi, Connection connection) {
        this.jndi = jndi;
        this.connection = connection;
    }

    /**
     * Ouvre et démarre une connexion vers le broker (URL configurable avec -Djms.url=...).
     * @param clientId identifiant du client (null autorisé), requis pour les abonnements durables
     */
    public static JmsConnection ouvrir(String clientId) throws JMSException {
        try {
            Context ctx = new InitialContext(environnementJndi());
            ConnectionFactory factory = (ConnectionFactory) ctx.lookup("ConnectionFactory");
            if (factory instanceof ActiveMQConnectionFactory) {
                // ObjectMessage : n'accepter que nos classes (sécurité de la désérialisation)
                ((ActiveMQConnectionFactory) factory).setTrustedPackages(Arrays.asList(
                        "tn.fss.bustracker", "java.util", "java.lang", "java.time"));
            }
            Connection c = factory.createConnection();
            if (clientId != null) {
                c.setClientID(clientId);
            }
            c.start();
            return new JmsConnection(ctx, c);
        } catch (NamingException e) {
            JMSException ex = new JMSException("Configuration JNDI invalide : " + e.getMessage());
            ex.setLinkedException(e);
            throw ex;
        }
    }

    /** Environnement JNDI : fabrique + destinations déclarées sous leur nom logique. */
    static Hashtable<String, String> environnementJndi() {
        Hashtable<String, String> env = new Hashtable<>();
        env.put(Context.INITIAL_CONTEXT_FACTORY, "org.apache.activemq.jndi.ActiveMQInitialContextFactory");
        // failover : reconnexion automatique si le broker redémarre
        env.put(Context.PROVIDER_URL, "failover:(" + Ports.brokerUrl()
                + ")?startupMaxReconnectAttempts=5&maxReconnectDelay=5000");
        env.put("connectionFactoryNames", "ConnectionFactory");
        for (String t : new String[]{JmsNames.TOPIC_BUS_L1, JmsNames.TOPIC_BUS_L2, JmsNames.TOPIC_BUS_L3,
                JmsNames.TOPIC_BUS_ALL, JmsNames.TOPIC_PERTURBATIONS, JmsNames.TOPIC_ADMIN}) {
            env.put("topic." + t, t);
        }
        for (String q : new String[]{JmsNames.QUEUE_INCIDENTS, JmsNames.QUEUE_SIGNALEMENTS}) {
            env.put("queue." + q, q);
        }
        return env;
    }

    /**
     * Destination par son nom logique (ex. "queue.incidents", "topic.bus.L2").
     * Un topic de ligne non déclaré est résolu dynamiquement.
     */
    public Destination destination(String nom) throws JMSException {
        try {
            return (Destination) jndi.lookup(nom);
        } catch (NamingException e) {
            try {
                return (Destination) jndi.lookup((nom.startsWith("queue.") ? "dynamicQueues/" : "dynamicTopics/") + nom);
            } catch (NamingException e2) {
                throw new JMSException("Destination inconnue : " + nom);
            }
        }
    }

    public Session session(boolean transactionnelle, int modeAcquittement) throws JMSException {
        return connection.createSession(transactionnelle, modeAcquittement);
    }

    public Connection getConnection() {
        return connection;
    }

    @Override
    public void close() {
        try {
            connection.close();
        } catch (JMSException e) {
            System.err.println("Fermeture JMS : " + e.getMessage());
        }
        try {
            jndi.close();
        } catch (NamingException ignored) {
            // rien à faire
        }
    }
}
