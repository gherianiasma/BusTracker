package tn.fss.bustracker.central;

import tn.fss.bustracker.central.jms.PositionSubscriber;
import tn.fss.bustracker.common.config.Ports;

import javax.naming.Context;
import javax.naming.InitialContext;
import javax.naming.NamingException;
import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.util.Arrays;
import java.util.Hashtable;
import java.util.List;

/**
 * Point d'entrée du serveur central.
 * 1. crée le registre RMI (port 1099)
 * 2. publie BusService dans l'annuaire via JNDI (rmi://host:1099/BusService)
 *
 * Par défaut, les positions arrivent par JMS (topic.bus.Lx).
 * Options : --demo  génère de fausses positions (sans simulateur UDP ni broker)
 */
public class ServeurCentral {

    public static void main(String[] args) throws Exception {
        List<String> options = Arrays.asList(args);
        boolean demo = options.contains("--demo");

        PositionStore store = new PositionStore();
        if (demo) {
            new FakePositionGenerator(store).demarrer();
        } else {
            // positions réelles : publiées par le serveur de positions sur topic.bus.Lx
            new PositionSubscriber(store).demarrer();
        }

        BusServiceImpl service = new BusServiceImpl(store);
        publierJndi(service);

        System.out.println("Serveur central prêt : " + Ports.rmiJndiUrl() + (demo ? " (mode démo)" : ""));
    }

    /** Crée le registre RMI puis y enregistre le service à travers l'API JNDI. */
    static Context publierJndi(BusServiceImpl service) throws RemoteException, NamingException {
        try {
            LocateRegistry.createRegistry(Ports.RMI_REGISTRY);
        } catch (RemoteException e) {
            System.out.println("Registre RMI déjà lancé sur le port " + Ports.RMI_REGISTRY + ", réutilisation.");
        }
        Context ctx = new InitialContext(jndiEnvironnement());
        ctx.rebind(Ports.RMI_SERVICE_NAME, service);
        return ctx;
    }

    /** Environnement JNDI pour le fournisseur « registre RMI ». */
    public static Hashtable<String, String> jndiEnvironnement() {
        Hashtable<String, String> env = new Hashtable<>();
        env.put(Context.INITIAL_CONTEXT_FACTORY, "com.sun.jndi.rmi.registry.RegistryContextFactory");
        env.put(Context.PROVIDER_URL, "rmi://" + Ports.rmiHost() + ":" + Ports.RMI_REGISTRY);
        return env;
    }
}
