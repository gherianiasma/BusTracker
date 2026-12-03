package tn.fss.bustracker.common.config;

/**
 * Noms des destinations JMS (contrat partagé entre tous les modules).
 */
public final class JmsNames {

    /** Préfixe des topics de positions : topic.bus.L1, topic.bus.L2, ... */
    public static final String TOPIC_BUS_PREFIX = "topic.bus.";
    /** Joker ActiveMQ pour s'abonner à toutes les lignes. */
    public static final String TOPIC_BUS_ALL = "topic.bus.>";

    public static final String TOPIC_BUS_L1 = TOPIC_BUS_PREFIX + "L1";
    public static final String TOPIC_BUS_L2 = TOPIC_BUS_PREFIX + "L2";
    public static final String TOPIC_BUS_L3 = TOPIC_BUS_PREFIX + "L3";

    /** Perturbations diffusées aux étudiants (retards, pannes, bus immobile...). */
    public static final String TOPIC_PERTURBATIONS = "topic.perturbations";
    /** Événements de supervision pour le tableau de bord admin. */
    public static final String TOPIC_ADMIN = "topic.admin";

    /** Incidents envoyés par les chauffeurs (persistants, avec priorité). */
    public static final String QUEUE_INCIDENTS = "queue.incidents";
    /** Signalements envoyés par les étudiants. */
    public static final String QUEUE_SIGNALEMENTS = "queue.signalements";

    private JmsNames() {
    }

    public static String topicBus(String ligne) {
        return TOPIC_BUS_PREFIX + ligne;
    }
}
