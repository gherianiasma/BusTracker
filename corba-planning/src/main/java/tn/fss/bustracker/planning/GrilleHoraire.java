package tn.fss.bustracker.planning;

import tn.fss.bustracker.common.model.Arret;
import tn.fss.bustracker.common.model.Ligne;
import tn.fss.bustracker.common.model.Reseau;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Grille horaire théorique : départs du terminus à intervalle fixe,
 * puis heure de passage à chaque arrêt selon la distance parcourue.
 */
public class GrilleHoraire {

    /** Vitesse commerciale moyenne utilisée pour les horaires théoriques. */
    public static final double VITESSE_MOYENNE_KMH = 25.0;

    private static final LocalTime PREMIER_DEPART = LocalTime.of(6, 30);
    private static final LocalTime DERNIER_DEPART = LocalTime.of(19, 30);

    /** clé = "ligne|arret" (minuscules) */
    private final Map<String, List<LocalTime>> horaires = new HashMap<>();
    private final Map<String, Integer> departsParLigne = new HashMap<>();

    public GrilleHoraire() {
        for (Ligne l : Reseau.getLignes()) {
            int intervalle = "L3".equals(l.getCode()) ? 20 : 15;
            List<LocalTime> departs = new ArrayList<>();
            for (LocalTime t = PREMIER_DEPART; !t.isAfter(DERNIER_DEPART); t = t.plusMinutes(intervalle)) {
                departs.add(t);
            }
            departsParLigne.put(l.getCode(), departs.size());
            List<Arret> arrets = l.getArrets();
            for (int i = 0; i < arrets.size(); i++) {
                int decalage = minutesDepuisTerminus(l, i);
                List<LocalTime> passages = new ArrayList<>();
                for (LocalTime d : departs) {
                    passages.add(d.plusMinutes(decalage));
                }
                horaires.put(cle(l.getCode(), arrets.get(i).getNom()), passages);
            }
        }
    }

    /** Durée théorique (minutes) entre le terminus et l'arrêt d'indice i. */
    public static int minutesDepuisTerminus(Ligne l, int i) {
        return minutesEntre(l, 0, i);
    }

    /** Durée théorique (minutes) entre deux arrêts d'une même ligne. */
    public static int minutesEntre(Ligne l, int de, int a) {
        double unites = 0;
        List<Arret> arrets = l.getArrets();
        for (int k = de; k < a; k++) {
            unites += Math.hypot(arrets.get(k + 1).getX() - arrets.get(k).getX(),
                    arrets.get(k + 1).getY() - arrets.get(k).getY());
        }
        double metres = unites * 10;
        return (int) Math.round(metres / (VITESSE_MOYENNE_KMH / 3.6) / 60.0);
    }

    public List<LocalTime> horaires(String ligne, String arret) {
        List<LocalTime> h = horaires.get(cle(ligne, arret));
        return h == null ? Collections.emptyList() : Collections.unmodifiableList(h);
    }

    public int nombreDeparts(String ligne) {
        return departsParLigne.getOrDefault(ligne, 0);
    }

    private static String cle(String ligne, String arret) {
        return (ligne + "|" + arret).toLowerCase();
    }
}
