package tn.fss.bustracker.client;

import tn.fss.bustracker.common.config.Ports;
import tn.fss.bustracker.common.rmi.BusService;

import javax.naming.Context;
import javax.naming.InitialContext;
import javax.naming.NamingException;
import java.util.Hashtable;

/**
 * Récupère le service RMI central par lookup JNDI (rmi://host:1099/BusService).
 * Hôte configurable : -Drmi.host=192.168.x.x
 */
public final class ServiceLocator {

    private static BusService service;

    private ServiceLocator() {
    }

    public static synchronized BusService busService() throws NamingException {
        if (service == null) {
            Hashtable<String, String> env = new Hashtable<>();
            env.put(Context.INITIAL_CONTEXT_FACTORY, "com.sun.jndi.rmi.registry.RegistryContextFactory");
            env.put(Context.PROVIDER_URL, "rmi://" + Ports.rmiHost() + ":" + Ports.RMI_REGISTRY);
            Context ctx = new InitialContext(env);
            service = (BusService) ctx.lookup(Ports.RMI_SERVICE_NAME);
            ctx.close();
        }
        return service;
    }

    /** Oublie la référence (après une RemoteException, pour se reconnecter au prochain appel). */
    public static synchronized void reinitialiser() {
        service = null;
    }
}
