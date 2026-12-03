package tn.fss.bustracker.common.config;

/**
 * Ports et adresses réseau du système (contrat partagé).
 * Chaque valeur peut être surchargée par une propriété système, par exemple -Drmi.host=192.168.1.10
 */
public final class Ports {

    public static final int UDP_POSITIONS = 5000;
    public static final int RMI_REGISTRY = 1099;
    public static final int ORB_NAMING = 1050;
    public static final int TCP_CHAT = 6000;
    public static final int ACTIVEMQ = 61616;

    /** Nom JNDI du service RMI central. */
    public static final String RMI_SERVICE_NAME = "BusService";
    /** Nom du service planning dans le Naming Service CORBA. */
    public static final String CORBA_PLANNING_NAME = "ServicePlanning";

    private Ports() {
    }

    public static String rmiHost() {
        return System.getProperty("rmi.host", "localhost");
    }

    public static String orbHost() {
        return System.getProperty("orb.host", "localhost");
    }

    public static String brokerUrl() {
        return System.getProperty("jms.url", "tcp://localhost:" + ACTIVEMQ);
    }

    /** URL JNDI du service RMI : rmi://host:1099/BusService */
    public static String rmiJndiUrl() {
        return "rmi://" + rmiHost() + ":" + RMI_REGISTRY + "/" + RMI_SERVICE_NAME;
    }
}
