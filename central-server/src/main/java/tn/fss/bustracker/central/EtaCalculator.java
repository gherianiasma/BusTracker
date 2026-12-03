package tn.fss.bustracker.central;

import tn.fss.bustracker.common.model.Arret;
import tn.fss.bustracker.common.model.Ligne;
import tn.fss.bustracker.common.model.Position;

import java.util.List;

/**
 * Estimation du temps d'arrivée (ETA) d'un bus à un arrêt.
 *
 * 1. on projette la position du bus sur la polyligne des arrêts → distance parcourue ;
 * 2. distance restante = abscisse de l'arrêt − abscisse du bus ;
 * 3. temps = distance / vitesse (vitesse plancher pour un bus à l'arrêt) + temps d'arrêt intermédiaire.
 */
public final class EtaCalculator {

    /** 1 unité de carte = 10 m */
    private static final double METRES_PAR_UNITE = 10.0;
    /** vitesse plancher : un bus arrêté à un feu repartira */
    private static final double VITESSE_MIN_KMH = 15.0;
    /** temps perdu à chaque arrêt intermédiaire */
    private static final double MINUTES_PAR_ARRET = 0.5;
    /** tolérance : le bus est « à l'arrêt » s'il l'a dépassé de moins de 50 m */
    private static final double TOLERANCE_UNITES = 5.0;

    private EtaCalculator() {
    }

    /**
     * @return minutes avant l'arrivée du bus à l'arrêt d'indice indexArret,
     *         ou -1 si le bus a déjà dépassé cet arrêt.
     */
    public static int minutesAvantArrivee(Ligne ligne, Position bus, int indexArret) {
        double[] cumul = abscisses(ligne);
        double abscisseBus = projeter(ligne, cumul, bus.getX(), bus.getY());
        double restant = cumul[indexArret] - abscisseBus;
        if (restant < -TOLERANCE_UNITES) {
            return -1;
        }
        restant = Math.max(0, restant);

        double vitesseMs = Math.max(bus.getVitesse(), VITESSE_MIN_KMH) / 3.6;
        double minutes = restant * METRES_PAR_UNITE / vitesseMs / 60.0;

        int arretsIntermediaires = 0;
        for (int i = 0; i < indexArret; i++) {
            if (cumul[i] > abscisseBus) {
                arretsIntermediaires++;
            }
        }
        minutes += arretsIntermediaires * MINUTES_PAR_ARRET;
        return (int) Math.round(minutes);
    }

    /** Abscisse curviligne (distance cumulée depuis le terminus) de chaque arrêt. */
    static double[] abscisses(Ligne ligne) {
        List<Arret> a = ligne.getArrets();
        double[] cumul = new double[a.size()];
        for (int i = 1; i < a.size(); i++) {
            cumul[i] = cumul[i - 1] + Math.hypot(a.get(i).getX() - a.get(i - 1).getX(),
                    a.get(i).getY() - a.get(i - 1).getY());
        }
        return cumul;
    }

    /** Projette (x, y) sur le segment le plus proche et renvoie l'abscisse correspondante. */
    static double projeter(Ligne ligne, double[] cumul, double x, double y) {
        List<Arret> a = ligne.getArrets();
        double meilleureDistance = Double.MAX_VALUE;
        double meilleureAbscisse = 0;
        for (int i = 0; i < a.size() - 1; i++) {
            double ax = a.get(i).getX();
            double ay = a.get(i).getY();
            double dx = a.get(i + 1).getX() - ax;
            double dy = a.get(i + 1).getY() - ay;
            double len2 = dx * dx + dy * dy;
            double t = len2 == 0 ? 0 : ((x - ax) * dx + (y - ay) * dy) / len2;
            t = Math.max(0, Math.min(1, t));
            double px = ax + t * dx;
            double py = ay + t * dy;
            double d = Math.hypot(x - px, y - py);
            if (d < meilleureDistance) {
                meilleureDistance = d;
                meilleureAbscisse = cumul[i] + t * Math.sqrt(len2);
            }
        }
        return meilleureAbscisse;
    }
}
