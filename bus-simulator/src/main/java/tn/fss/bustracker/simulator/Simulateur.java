package tn.fss.bustracker.simulator;

import tn.fss.bustracker.common.model.Ligne;
import tn.fss.bustracker.common.model.Reseau;

import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Gère la flotte de bus simulés : un thread par bus.
 */
public class Simulateur {

    private final List<Bus> bus = new CopyOnWriteArrayList<>();
    private final List<Thread> threads = new CopyOnWriteArrayList<>();
    private final AtomicReference<InetSocketAddress> serveur = new AtomicReference<>();
    private int compteur;

    public Simulateur(InetSocketAddress serveurInitial) {
        serveur.set(serveurInitial);
    }

    /** Crée nbParLigne bus sur chaque ligne, répartis le long du parcours. */
    public void demarrerFlotte(int nbParLigne) {
        for (Ligne l : Reseau.getLignes()) {
            for (int i = 0; i < nbParLigne; i++) {
                ajouterBus(l, l.getLongueur() * i / nbParLigne);
            }
        }
    }

    /** Ajoute un bus sur la ligne donnée et démarre son thread. */
    public synchronized Bus ajouterBus(Ligne ligne, double abscisseDepart) {
        compteur++;
        String id = String.format("BUS%02d", compteur);
        Bus b = new Bus(id, ligne, abscisseDepart, serveur, compteur * 7919L);
        // thread non-daemon : il maintient la JVM en vie, même en mode console
        Thread t = new Thread(b, "bus-" + id);
        bus.add(b);
        threads.add(t);
        t.start(); // start() et non run() : sinon pas de nouveau thread
        return b;
    }

    public List<Bus> getBus() {
        return Collections.unmodifiableList(new ArrayList<>(bus));
    }

    public InetSocketAddress getServeur() {
        return serveur.get();
    }

    public void setServeur(InetSocketAddress adresse) {
        serveur.set(adresse);
    }

    /** Arrête tous les bus et attend la fin de leurs threads. */
    public void arreter() {
        for (Bus b : bus) {
            b.arreter();
        }
        for (Thread t : threads) {
            t.interrupt();
            try {
                t.join(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }
}
