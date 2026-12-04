package tn.fss.bustracker.app;

import tn.fss.bustracker.common.config.Ports;
import tn.fss.bustracker.simulator.DecouverteServeur;
import tn.fss.bustracker.simulator.Simulateur;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

/**
 * Orchestration du système complet : démarre les serveurs dans le bon ordre,
 * en attendant que chacun soit prêt avant de lancer le suivant, puis les bus simulés.
 */
public class Systeme {

    public static final int BUS_PAR_LIGNE = 2;
    private static final long DELAI_MAX_MS = 40_000;

    private final ServiceProcessus positions = new ServiceProcessus("Broker JMS + serveur de positions",
            "ActiveMQ (61616) · réception UDP (5000) · publication sur topic.bus.Lx",
            "tn.fss.bustracker.positions.ServeurPositionsApp", Ports.ACTIVEMQ, "--embedded-broker", "--console");
    private final ServiceProcessus noms = new ServiceProcessus("Service de noms CORBA",
            "Naming Service (1050)",
            "tn.fss.bustracker.planning.ServeurNoms", Ports.ORB_NAMING);
    private final ServiceProcessus planning = new ServiceProcessus("Serveur planning CORBA",
            "ServicePlanning (IDL, ORB, POA) · horaires théoriques",
            "tn.fss.bustracker.planning.ServeurPlanning", -1)
            .pretQuandJournalContient("En attente de requêtes");
    private final ServiceProcessus central = new ServiceProcessus("Serveur central RMI",
            "BusService via JNDI (1099) · ETA, alertes, incidents, statistiques",
            "tn.fss.bustracker.central.ServeurCentral", Ports.RMI_REGISTRY);
    private final ServiceProcessus chat = new ServiceProcessus("Serveur de chat TCP",
            "Chat multi-thread (6000) · perturbations dans les salons",
            "tn.fss.bustracker.chat.ChatApp", Ports.TCP_CHAT, "serveur");

    private final List<ServiceProcessus> services = Arrays.asList(positions, noms, planning, central, chat);

    private volatile Simulateur simulateur;
    private volatile boolean enCours;

    public List<ServiceProcessus> getServices() {
        return services;
    }

    public Simulateur getSimulateur() {
        return simulateur;
    }

    public boolean estDemarre() {
        return services.stream().allMatch(ServiceProcessus::estPret) && simulateur != null;
    }

    public boolean estEnCours() {
        return enCours;
    }

    /**
     * Démarre tout (appel bloquant, à exécuter hors du thread Swing).
     * @param progression reçoit les étapes à afficher
     */
    public synchronized void demarrerTout(Consumer<String> progression) throws IOException, InterruptedException {
        enCours = true;
        try {
            for (ServiceProcessus s : services) {
                progression.accept("Démarrage : " + s.getNom() + "...");
                if (!s.estVivant() && s.getPortPret() >= 0 && ServiceProcessus.portOuvert(s.getPortPret())) {
                    throw new IOException("le port " + s.getPortPret() + " (" + s.getNom() + ") est déjà utilisé. "
                            + "BusTracker est sans doute déjà lancé dans une autre fenêtre : fermez-la puis réessayez.");
                }
                s.demarrer();
                attendre(s);
            }
            progression.accept("Démarrage des bus simulés...");
            demarrerSimulateur();
            progression.accept("Système démarré");
        } finally {
            enCours = false;
        }
    }

    private void attendre(ServiceProcessus s) throws InterruptedException, IOException {
        long fin = System.currentTimeMillis() + DELAI_MAX_MS;
        while (!s.estPret()) {
            if (!s.estVivant()) {
                throw new IOException(s.getNom() + " s'est arrêté au démarrage (voir son journal)");
            }
            if (System.currentTimeMillis() > fin) {
                throw new IOException(s.getNom() + " ne répond pas après " + DELAI_MAX_MS / 1000 + " s");
            }
            Thread.sleep(300);
        }
    }

    /** Les bus simulés tournent dans l'application : leur panneau de contrôle est un onglet. */
    public synchronized void demarrerSimulateur() {
        if (simulateur != null) {
            return;
        }
        // découverte du serveur de positions par broadcast UDP, comme le vrai simulateur
        InetSocketAddress serveur = DecouverteServeur.chercher();
        if (serveur == null) {
            serveur = new InetSocketAddress("localhost", Ports.UDP_POSITIONS);
        }
        Simulateur s = new Simulateur(serveur);
        s.demarrerFlotte(BUS_PAR_LIGNE);
        simulateur = s;
    }

    public synchronized void arreterTout() {
        Simulateur s = simulateur;
        if (s != null) {
            s.arreter();
            simulateur = null;
        }
        // ordre inverse : les clients des serveurs s'arrêtent avant le broker
        for (int i = services.size() - 1; i >= 0; i--) {
            services.get(i).arreter();
        }
    }
}
