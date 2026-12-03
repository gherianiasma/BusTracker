package tn.fss.bustracker.planning;

import org.omg.CORBA.ORB;
import org.omg.CosNaming.NamingContextExt;
import org.omg.CosNaming.NamingContextExtHelper;
import tn.fss.bustracker.common.config.Ports;

import java.util.Properties;

/**
 * Initialisation de l'ORB GlassFish et accès au Naming Service CORBA (port 1050).
 * Utilisé par le serveur planning et par ses clients (serveur central).
 */
public final class OrbUtil {

    private OrbUtil() {
    }

    public static ORB initOrb(String[] args) {
        Properties props = new Properties();
        props.put("org.omg.CORBA.ORBClass", "com.sun.corba.ee.impl.orb.ORBImpl");
        props.put("org.omg.CORBA.ORBSingletonClass", "com.sun.corba.ee.impl.orb.ORBSingleton");
        props.put("org.omg.CORBA.ORBInitialHost", Ports.orbHost());
        props.put("org.omg.CORBA.ORBInitialPort", String.valueOf(Ports.ORB_NAMING));
        return ORB.init(args, props);
    }

    /**
     * Contexte de nommage racine. Le serveur de noms GlassFish publie sa référence
     * sous la clé « NamingService » : on passe donc par une URL corbaloc si besoin.
     */
    public static NamingContextExt namingContext(ORB orb) throws Exception {
        try {
            return NamingContextExtHelper.narrow(orb.resolve_initial_references("NameService"));
        } catch (Exception e) {
            String url = "corbaloc:iiop:" + Ports.orbHost() + ":" + Ports.ORB_NAMING + "/NamingService";
            return NamingContextExtHelper.narrow(orb.string_to_object(url));
        }
    }
}
