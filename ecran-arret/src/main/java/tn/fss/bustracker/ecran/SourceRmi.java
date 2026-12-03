package tn.fss.bustracker.ecran;

import tn.fss.bustracker.common.config.Ports;
import tn.fss.bustracker.common.model.Passage;
import tn.fss.bustracker.common.rmi.BusService;

import javax.naming.Context;
import javax.naming.InitialContext;
import javax.naming.NamingException;
import java.rmi.RemoteException;
import java.util.Hashtable;
import java.util.List;

/**
 * Accès au serveur central : lookup JNDI de BusService dans l'annuaire RMI,
 * puis appel de prochainsPassages(arret).
 */
public class SourceRmi {

    private BusService service;

    public synchronized List<Passage> prochainsPassages(String arret) throws NamingException, RemoteException {
        try {
            return service().prochainsPassages(arret);
        } catch (RemoteException e) {
            service = null; // le serveur a peut-être redémarré : nouveau lookup au prochain appel
            throw e;
        }
    }

    private BusService service() throws NamingException {
        if (service == null) {
            Hashtable<String, String> env = new Hashtable<>();
            env.put(Context.INITIAL_CONTEXT_FACTORY, "com.sun.jndi.rmi.registry.RegistryContextFactory");
            env.put(Context.PROVIDER_URL, "rmi://" + Ports.rmiHost() + ":" + Ports.RMI_REGISTRY);
            Context ctx = new InitialContext(env);
            try {
                service = (BusService) ctx.lookup(Ports.RMI_SERVICE_NAME);
            } finally {
                ctx.close();
            }
        }
        return service;
    }
}
