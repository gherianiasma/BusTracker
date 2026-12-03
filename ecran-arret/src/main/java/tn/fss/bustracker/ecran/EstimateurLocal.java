package tn.fss.bustracker.ecran;

import tn.fss.bustracker.common.config.TempsReel;
import tn.fss.bustracker.common.model.Ligne;
import tn.fss.bustracker.common.model.Passage;
import tn.fss.bustracker.common.model.Position;
import tn.fss.bustracker.common.model.Reseau;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Estimation des prochains passages à partir des positions reçues sur les topics JMS.
 * Sert de secours quand le serveur central (RMI) est injoignable.
 *
 * <p>Même principe que le serveur central : distance restante le long de la ligne,
 * divisée par la vitesse du bus (avec une vitesse plancher), plus un temps fixe par
 * arrêt intermédiaire.</p>
 *
 * <p>Thread-safe : les positions arrivent dans les threads JMS, le calcul est fait
 * par le rafraîchissement de l'écran.</p>
 */
public class EstimateurLocal {

    private static final double VITESSE_MIN_KMH = 15;
    private static final double MINUTES_PAR_ARRET = 0.5;
    /** un bus qui vient de passer l'arrêt (moins de 50 m) est encore « à l'arrêt » */
    private static final double TOLERANCE_UNITES = 5;

    /** dernière position reçue et instant de réception, par bus */
    private final Map<String, Object[]> positions = new ConcurrentHashMap<>();

    public void majPosition(Position p) {
        positions.put(p.getIdBus(), new Object[]{p, System.currentTimeMillis()});
    }

    /** Prochains passages à l'arrêt, triés par temps d'attente. */
    public List<Passage> prochainsPassages(String arret, long maintenant) {
        List<Passage> res = new ArrayList<>();
        for (Object[] e : positions.values()) {
            Position p = (Position) e[0];
            if (maintenant - (Long) e[1] > TempsReel.TTL_POSITION_MS) {
                continue; // position périmée
            }
            Ligne l = Reseau.getLigne(p.getLigne());
            if (l == null || l.indexOf(arret) < 0) {
                continue;
            }
            int minutes = minutesAvantArrivee(l, p, l.indexOf(arret));
            if (minutes >= 0) {
                res.add(new Passage(l.getCode(), p.getIdBus(), l.getArrets().get(l.indexOf(arret)).getNom(),
                        minutes, Reseau.tauxOccupation(p.getPassagers())));
            }
        }
        Collections.sort(res);
        return res;
    }

    /** Minutes avant l'arrivée à l'arrêt d'indice i, -1 si le bus l'a déjà dépassé. */
    static int minutesAvantArrivee(Ligne l, Position p, int i) {
        double sBus = l.abscisse(p.getX(), p.getY());
        double restant = l.abscisseArret(i) - sBus;
        if (restant < -TOLERANCE_UNITES) {
            return -1;
        }
        restant = Math.max(0, restant);
        double vitesseMs = Math.max(p.getVitesse(), VITESSE_MIN_KMH) / 3.6;
        double minutes = restant * Reseau.METRES_PAR_UNITE / vitesseMs / 60;
        for (int k = 0; k < i; k++) {
            if (l.abscisseArret(k) > sBus + TOLERANCE_UNITES) {
                minutes += MINUTES_PAR_ARRET;
            }
        }
        return (int) Math.round(minutes);
    }
}
