package tn.fss.bustracker.positions;

import tn.fss.bustracker.common.config.TempsReel;
import tn.fss.bustracker.common.model.Arret;
import tn.fss.bustracker.common.model.Ligne;
import tn.fss.bustracker.common.model.Perturbation;
import tn.fss.bustracker.common.model.Position;
import tn.fss.bustracker.common.model.Reseau;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Surveillance périodique des bus (heartbeat) :
 * <ul>
 *   <li>plus aucun datagramme depuis 30 s : bus HORS LIGNE ;</li>
 *   <li>positions reçues mais inchangées depuis 20 s : bus IMMOBILE ;</li>
 *   <li>retour à la normale : SERVICE RÉTABLI.</li>
 * </ul>
 * Chaque changement d'état est publié une seule fois sur topic.perturbations.
 */
public class SurveillanceBus implements AutoCloseable {

    private static final long PERIODE_MS = 2000;

    private final RegistrePositions registre;
    private final Consumer<Perturbation> publication;
    private final ScheduledExecutorService planificateur = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "surveillance-bus");
        t.setDaemon(true);
        return t;
    });

    public SurveillanceBus(RegistrePositions registre, Consumer<Perturbation> publication) {
        this.registre = registre;
        this.publication = publication;
    }

    public void demarrer() {
        planificateur.scheduleAtFixedRate(this::verifier, PERIODE_MS, PERIODE_MS, TimeUnit.MILLISECONDS);
        Journal.info("Surveillance des bus active (hors ligne : " + TempsReel.DELAI_HORS_LIGNE_MS / 1000
                + " s, immobile : " + TempsReel.DELAI_IMMOBILE_MS / 1000 + " s)");
    }

    /** Un passage de surveillance (public pour pouvoir le tester). */
    public void verifier() {
        long maintenant = System.currentTimeMillis();
        try {
            for (SuiviBus s : registre.instantane()) {
                SuiviBus.Statut attendu = statutAttendu(s, maintenant);
                if (attendu != s.getStatut()) {
                    changerStatut(s, attendu);
                }
            }
        } catch (RuntimeException e) {
            // une exception non attrapée arrêterait définitivement la tâche planifiée
            Journal.erreur("surveillance des bus", e);
        }
    }

    static SuiviBus.Statut statutAttendu(SuiviBus s, long maintenant) {
        if (maintenant - s.getDerniereReception() > TempsReel.DELAI_HORS_LIGNE_MS) {
            return SuiviBus.Statut.HORS_LIGNE;
        }
        // immobile = on continue de recevoir ses positions, mais elles ne changent plus
        // (un bus muet n'est pas « immobile » : il sera signalé hors ligne)
        if (s.getDerniereReception() - s.getDernierMouvement() > TempsReel.DELAI_IMMOBILE_MS) {
            return SuiviBus.Statut.IMMOBILE;
        }
        return SuiviBus.Statut.NORMAL;
    }

    private void changerStatut(SuiviBus s, SuiviBus.Statut nouveau) {
        registre.modifier(s.getIdBus(), actuel -> actuel.avecStatut(nouveau));
        Position p = s.getPosition();
        String lieu = "près de « " + arretLePlusProche(p) + " »";
        Perturbation pb;
        switch (nouveau) {
            case HORS_LIGNE:
                pb = new Perturbation(Perturbation.Type.HORS_LIGNE, p.getIdBus(), p.getLigne(),
                        "Ligne " + p.getLigne() + " : le bus " + p.getIdBus() + " ne donne plus de nouvelles depuis "
                                + TempsReel.DELAI_HORS_LIGNE_MS / 1000 + " s (dernière position " + lieu + ").");
                break;
            case IMMOBILE:
                pb = new Perturbation(Perturbation.Type.IMMOBILE, p.getIdBus(), p.getLigne(),
                        "Ligne " + p.getLigne() + " : le bus " + p.getIdBus() + " est à l'arrêt " + lieu
                                + " depuis plus de " + TempsReel.DELAI_IMMOBILE_MS / 1000 + " s.");
                break;
            default:
                pb = new Perturbation(Perturbation.Type.RETABLI, p.getIdBus(), p.getLigne(),
                        "Ligne " + p.getLigne() + " : le bus " + p.getIdBus() + " circule de nouveau normalement.");
        }
        publication.accept(pb);
    }

    private static String arretLePlusProche(Position p) {
        Ligne l = Reseau.getLigne(p.getLigne());
        if (l == null) {
            return "lieu inconnu";
        }
        Arret proche = null;
        double dMin = Double.MAX_VALUE;
        for (Arret a : l.getArrets()) {
            double d = Ligne.distance(a.getX(), a.getY(), p.getX(), p.getY());
            if (d < dMin) {
                dMin = d;
                proche = a;
            }
        }
        return proche == null ? "lieu inconnu" : proche.getNom();
    }

    @Override
    public void close() {
        planificateur.shutdownNow();
    }
}
