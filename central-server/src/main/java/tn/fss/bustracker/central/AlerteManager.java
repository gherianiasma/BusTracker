package tn.fss.bustracker.central;

import tn.fss.bustracker.common.model.Passage;
import tn.fss.bustracker.common.rmi.AlerteCallback;

import java.rmi.RemoteException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Gestion des alertes « préviens-moi » et des rappels (callbacks RMI) vers les clients.
 *
 * Synchronisation : la liste est modifiée par les threads RMI (enregistrer/annuler)
 * et parcourue par le thread de surveillance. Les accès sont protégés par le verrou
 * de la liste, et les callbacks distants sont appelés HORS du verrou pour qu'un
 * client lent ne bloque pas le serveur.
 */
public class AlerteManager {

    /** Fournit les prochains passages d'une ligne à un arrêt (le calcul d'ETA). */
    @FunctionalInterface
    public interface SourcePassages {
        List<Passage> passages(String ligne, String arret) throws RemoteException;
    }

    private static final long PERIODE_S = 3;

    private final List<Alerte> alertes = new ArrayList<>();
    private final AtomicLong sequence = new AtomicLong();
    private final SourcePassages source;
    private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "surveillance-alertes");
        t.setDaemon(true);
        return t;
    });

    public AlerteManager(SourcePassages source) {
        this.source = source;
    }

    public void demarrer() {
        executor.scheduleWithFixedDelay(this::verifier, PERIODE_S, PERIODE_S, TimeUnit.SECONDS);
    }

    public long enregistrer(String ligne, String arret, int minutesAvant, AlerteCallback callback) {
        Alerte a = new Alerte(sequence.incrementAndGet(), ligne, arret, minutesAvant, callback);
        synchronized (alertes) {
            alertes.add(a);
        }
        log("alerte #" + a.id + " enregistrée : " + ligne + " à " + arret + " (" + minutesAvant + " min avant)");
        return a.id;
    }

    public boolean annuler(long id) {
        synchronized (alertes) {
            return alertes.removeIf(a -> a.id == id);
        }
    }

    public int nombreActives() {
        synchronized (alertes) {
            return alertes.size();
        }
    }

    /** Transmet une perturbation à tous les clients qui suivent cette ligne (null = toutes). */
    public void diffuserPerturbation(String ligne, String message) {
        List<Alerte> cibles = new ArrayList<>();
        synchronized (alertes) {
            for (Alerte a : alertes) {
                if (ligne == null || a.ligne.equalsIgnoreCase(ligne)) {
                    cibles.add(a);
                }
            }
        }
        for (Alerte a : cibles) {
            try {
                a.callback.perturbation(a.ligne, message);
            } catch (RemoteException e) {
                clientInjoignable(a);
            }
        }
    }

    /** Tâche périodique : déclenche les alertes dont le bus est assez proche. */
    private void verifier() {
        List<Alerte> copie;
        synchronized (alertes) {
            copie = new ArrayList<>(alertes);
        }
        for (Alerte a : copie) {
            try {
                for (Passage p : source.passages(a.ligne, a.arret)) {
                    if (p.getMinutes() <= a.minutesAvant) {
                        a.callback.busBientotLa(p);
                        annuler(a.id);
                        log("alerte #" + a.id + " déclenchée : " + p);
                        break;
                    }
                }
            } catch (RemoteException e) {
                clientInjoignable(a);
            } catch (RuntimeException e) {
                System.err.println("Erreur alerte #" + a.id + " : " + e.getMessage());
            }
        }
    }

    private void clientInjoignable(Alerte a) {
        annuler(a.id);
        log("client de l'alerte #" + a.id + " injoignable : alerte supprimée");
    }

    private static void log(String msg) {
        System.out.println("[alertes] " + msg);
    }

    private static final class Alerte {
        final long id;
        final String ligne;
        final String arret;
        final int minutesAvant;
        final AlerteCallback callback;

        Alerte(long id, String ligne, String arret, int minutesAvant, AlerteCallback callback) {
            this.id = id;
            this.ligne = ligne;
            this.arret = arret;
            this.minutesAvant = minutesAvant;
            this.callback = callback;
        }
    }
}
