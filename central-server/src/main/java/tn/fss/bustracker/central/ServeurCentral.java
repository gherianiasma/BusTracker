package tn.fss.bustracker.central;

import tn.fss.bustracker.central.jms.DiffuseurJms;
import tn.fss.bustracker.central.jms.IncidentProcessor;
import tn.fss.bustracker.central.jms.PerturbationRelay;
import tn.fss.bustracker.central.jms.PositionSubscriber;
import tn.fss.bustracker.central.jms.SignalementProcessor;
import tn.fss.bustracker.common.config.Ports;
import tn.fss.bustracker.common.jms.JmsConnection;

import javax.jms.JMSException;
import javax.naming.Context;
import javax.naming.InitialContext;
import javax.naming.NamingException;
import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.util.Arrays;
import java.util.Hashtable;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Point d'entrée du serveur central.
 * 1. crée le registre RMI (port 1099)
 * 2. publie BusService dans l'annuaire via JNDI (rmi://host:1099/BusService)
 * 3. se connecte à ActiveMQ : positions (topic.bus.>), incidents (queue.incidents),
 *    relais des perturbations vers les callbacks, statistiques sur topic.admin.
 *
 * Options : --demo  génère de fausses positions (sans simulateur UDP)
 */
public class ServeurCentral {

    private static final long PERIODE_STATS_S = 5;

    public static void main(String[] args) throws Exception {
        List<String> options = Arrays.asList(args);
        boolean demo = options.contains("--demo");

        PositionStore store = new PositionStore();
        if (demo) {
            new FakePositionGenerator(store).demarrer();
        }

        BusServiceImpl service = new BusServiceImpl(store);
        publierJndi(service);
        System.out.println("Serveur central prêt : " + Ports.rmiJndiUrl() + (demo ? " (mode démo)" : ""));

        // la partie JMS démarre en arrière-plan : le service RMI reste disponible sans broker
        Thread jmsThread = new Thread(() -> demarrerJms(service, store, demo), "init-jms");
        jmsThread.setDaemon(true);
        jmsThread.start();
    }

    private static void demarrerJms(BusServiceImpl service, PositionStore store, boolean demo) {
        try {
            JmsConnection jms = JmsConnection.ouvrir("serveur-central");
            if (!demo) {
                new PositionSubscriber(store).demarrer();
            }
            DiffuseurJms diffuseur = new DiffuseurJms(jms);
            new IncidentProcessor(jms, diffuseur, service.getSuivi()).demarrer();
            new PerturbationRelay(service.getAlertes()).demarrer(jms);
            new SignalementProcessor(diffuseur, service.getSuivi()).demarrer(jms);

            ScheduledExecutorService stats = Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "publication-stats");
                t.setDaemon(true);
                return t;
            });
            stats.scheduleAtFixedRate(() -> {
                try {
                    diffuseur.admin("STATS", service.getStatistiques());
                } catch (JMSException e) {
                    System.err.println("Publication des statistiques impossible : " + e.getMessage());
                }
            }, PERIODE_STATS_S, PERIODE_STATS_S, TimeUnit.SECONDS);

            Runtime.getRuntime().addShutdownHook(new Thread(jms::close));
            System.out.println("JMS connecté : " + Ports.brokerUrl());
        } catch (JMSException e) {
            System.err.println("ActiveMQ injoignable (" + Ports.brokerUrl() + ") : fonctions JMS désactivées. "
                    + e.getMessage());
        }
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
