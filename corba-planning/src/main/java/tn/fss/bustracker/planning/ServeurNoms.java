package tn.fss.bustracker.planning;

import tn.fss.bustracker.common.config.Ports;

/**
 * Lance le Naming Service CORBA sur le port 1050.
 * Équivalent de « tnameserv -ORBInitialPort 1050 » (outil retiré du JDK depuis Java 11).
 */
public final class ServeurNoms {

    private ServeurNoms() {
    }

    public static void main(String[] args) {
        System.out.println("Naming Service CORBA sur le port " + Ports.ORB_NAMING + "...");
        com.sun.corba.ee.impl.naming.cosnaming.TransientNameServer.main(
                new String[]{"-ORBInitialPort", String.valueOf(Ports.ORB_NAMING)});
    }
}
