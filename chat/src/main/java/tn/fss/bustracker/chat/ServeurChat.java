package tn.fss.bustracker.chat;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Serveur de chat TCP multi-thread.
 *
 * <ul>
 *   <li>Le thread principal accepte les connexions (ServerSocket.accept) ;</li>
 *   <li>chaque client est servi par un {@link SessionClient} exécuté dans un pool de threads ;</li>
 *   <li>les salons et les pseudos sont des structures concurrentes partagées par tous ces threads.</li>
 * </ul>
 */
public class ServeurChat implements AutoCloseable {

    /** nombre maximal de clients servis en même temps (taille du pool) */
    private static final int MAX_CLIENTS = 100;
    private static final int TAILLE_HISTORIQUE = 20;

    private final ServerSocket serveur;
    private final ExecutorService pool = Executors.newFixedThreadPool(MAX_CLIENTS, r -> {
        Thread t = new Thread(r, "chat-client-" + COMPTEUR.incrementAndGet());
        t.setDaemon(true);
        return t;
    });
    private static final AtomicInteger COMPTEUR = new AtomicInteger();

    /** pseudo -> session : garantit l'unicité des pseudos */
    private final Map<String, SessionClient> pseudos = new ConcurrentHashMap<>();
    /** salon -> membres */
    private final Map<String, Set<SessionClient>> salons = new ConcurrentHashMap<>();
    /** salon -> derniers messages (déjà formatés), protégé par synchronized sur la file */
    private final Map<String, Deque<String>> historiques = new ConcurrentHashMap<>();
    private volatile boolean actif = true;

    public ServeurChat(int port) throws IOException {
        this.serveur = new ServerSocket(port);
        for (String s : Protocole.SALONS) {
            salons.put(s, new CopyOnWriteArraySet<>());
            historiques.put(s, new ArrayDeque<>());
        }
    }

    public int getPort() {
        return serveur.getLocalPort();
    }

    /** Boucle d'acceptation (bloquante). */
    public void servir() {
        System.out.println("Serveur de chat en écoute sur le port " + getPort());
        while (actif) {
            try {
                Socket s = serveur.accept();
                pool.execute(new SessionClient(s, this));
            } catch (SocketException e) {
                if (actif) {
                    System.err.println("Erreur d'acceptation : " + e.getMessage());
                }
            } catch (IOException e) {
                System.err.println("Erreur d'acceptation : " + e.getMessage());
            }
        }
    }

    /** Démarre la boucle d'acceptation dans un thread séparé. */
    public Thread demarrer() {
        Thread t = new Thread(this::servir, "chat-acceptation");
        t.start();
        return t;
    }

    // ------------------------------------------------- opérations appelées par les sessions

    /** Réserve un pseudo ; false s'il est déjà pris. */
    boolean reserverPseudo(String pseudo, SessionClient s) {
        return pseudos.putIfAbsent(pseudo.toLowerCase(), s) == null;
    }

    void entrer(String salon, SessionClient s) {
        salons.get(salon).add(s);
        Deque<String> h = historiques.get(salon);
        List<String> copie;
        synchronized (h) {
            copie = new ArrayList<>(h);
        }
        for (String ligne : copie) {
            s.envoyer(ligne);
        }
        diffuserSysteme(salon, s.getPseudo() + " a rejoint le salon");
        diffuserMembres(salon);
    }

    void sortir(String salon, SessionClient s) {
        if (salon != null && salons.get(salon).remove(s)) {
            diffuserSysteme(salon, s.getPseudo() + " a quitté le salon");
            diffuserMembres(salon);
        }
    }

    void deconnecter(SessionClient s) {
        sortir(s.getSalon(), s);
        if (s.getPseudo() != null) {
            pseudos.remove(s.getPseudo().toLowerCase(), s);
        }
    }

    void diffuserMessage(String salon, String pseudo, String texte) {
        diffuser(salon, Protocole.MSG + " " + salon + "|" + Protocole.heure() + "|" + pseudo + "|" + texte, true);
    }

    /** Message du système (arrivées, départs, perturbations) dans un salon. */
    public void diffuserSysteme(String salon, String texte) {
        if (salons.containsKey(salon)) {
            diffuser(salon, Protocole.SYSTEME + " " + salon + "|" + Protocole.heure() + "|"
                    + Protocole.nettoyer(texte), false);
        }
    }

    private void diffuserMembres(String salon) {
        Set<String> noms = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (SessionClient c : salons.get(salon)) {
            noms.add(c.getPseudo());
        }
        diffuser(salon, Protocole.MEMBRES + " " + salon + "|" + String.join(",", noms), false);
    }

    private void diffuser(String salon, String ligne, boolean historiser) {
        if (historiser) {
            Deque<String> h = historiques.get(salon);
            synchronized (h) {
                h.addLast(ligne);
                if (h.size() > TAILLE_HISTORIQUE) {
                    h.removeFirst();
                }
            }
        }
        for (SessionClient c : salons.get(salon)) {
            c.envoyer(ligne);
        }
    }

    public int getNombreConnectes() {
        return pseudos.size();
    }

    @Override
    public void close() {
        actif = false;
        try {
            serveur.close();
        } catch (IOException ignore) {
            // déjà fermé
        }
        for (SessionClient s : pseudos.values()) {
            s.fermer();
        }
        pool.shutdownNow();
    }
}
