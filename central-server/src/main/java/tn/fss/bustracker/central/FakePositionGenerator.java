package tn.fss.bustracker.central;

import tn.fss.bustracker.common.model.Arret;
import tn.fss.bustracker.common.model.Ligne;
import tn.fss.bustracker.common.model.Position;
import tn.fss.bustracker.common.model.Reseau;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Mode démo : génère de fausses positions (deux bus par ligne) pour tester
 * le serveur RMI sans le simulateur UDP ni le serveur de positions.
 * Lancer le serveur central avec l'option --demo.
 */
public class FakePositionGenerator {

    private static final long PERIODE_S = 2;

    private final PositionStore store;
    private final List<BusFictif> bus = new ArrayList<>();
    private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "demo-positions");
        t.setDaemon(true);
        return t;
    });
    private final Random random = new Random();

    public FakePositionGenerator(PositionStore store) {
        this.store = store;
        int n = 1;
        for (Ligne l : Reseau.getLignes()) {
            bus.add(new BusFictif(String.format("BUS%02d", n++), l, 0.0));
            bus.add(new BusFictif(String.format("BUS%02d", n++), l, 0.5));
        }
    }

    public void demarrer() {
        executor.scheduleAtFixedRate(this::avancer, 0, PERIODE_S, TimeUnit.SECONDS);
        System.out.println("[demo] " + bus.size() + " bus fictifs démarrés");
    }

    public void arreter() {
        executor.shutdownNow();
    }

    private void avancer() {
        long now = System.currentTimeMillis() / 1000;
        for (BusFictif b : bus) {
            double vitesse = 25 + random.nextInt(15);           // km/h
            double unitesParSeconde = vitesse / 3.6 / 10.0;       // 1 unité = 10 m
            b.avancer(unitesParSeconde * PERIODE_S);
            double[] xy = b.coordonnees();
            b.passagers = Math.max(0, Math.min(60, b.passagers + random.nextInt(7) - 3));
            store.mettreAJour(new Position(b.id, b.ligne.getCode(), xy[0], xy[1], vitesse, b.passagers, now));
        }
    }

    /** Bus qui parcourt la polyligne des arrêts de sa ligne puis repart du terminus. */
    private static final class BusFictif {
        final String id;
        final Ligne ligne;
        final double longueur;
        double parcouru;
        int passagers = 10;

        BusFictif(String id, Ligne ligne, double departRelatif) {
            this.id = id;
            this.ligne = ligne;
            this.longueur = longueur(ligne);
            this.parcouru = departRelatif * longueur;
        }

        void avancer(double d) {
            parcouru = (parcouru + d) % longueur;
        }

        double[] coordonnees() {
            List<Arret> a = ligne.getArrets();
            double reste = parcouru;
            for (int i = 0; i < a.size() - 1; i++) {
                Arret p = a.get(i);
                Arret q = a.get(i + 1);
                double seg = Math.hypot(q.getX() - p.getX(), q.getY() - p.getY());
                if (reste <= seg) {
                    double t = reste / seg;
                    return new double[]{p.getX() + t * (q.getX() - p.getX()), p.getY() + t * (q.getY() - p.getY())};
                }
                reste -= seg;
            }
            Arret last = a.get(a.size() - 1);
            return new double[]{last.getX(), last.getY()};
        }

        static double longueur(Ligne l) {
            double total = 0;
            List<Arret> a = l.getArrets();
            for (int i = 0; i < a.size() - 1; i++) {
                total += Math.hypot(a.get(i + 1).getX() - a.get(i).getX(), a.get(i + 1).getY() - a.get(i).getY());
            }
            return total;
        }
    }
}
