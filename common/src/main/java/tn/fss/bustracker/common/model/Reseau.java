package tn.fss.bustracker.common.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Réseau de bus de la FSS (données partagées par le simulateur, la carte et l'écran d'arrêt).
 *
 * <p>Les coordonnées sont exprimées en unités de carte (1 unité = 10 m), dans un repère
 * de 900 x 620 unités dont l'origine est en haut à gauche.</p>
 */
public final class Reseau {

    /** Nombre de mètres représentés par une unité de la carte. */
    public static final double METRES_PAR_UNITE = 10.0;
    /** Accélération de la simulation : 1 s réelle = ACCELERATION s simulées. */
    public static final double ACCELERATION = 6.0;
    /** Nombre de places dans un bus (pour le taux d'affluence). */
    public static final int CAPACITE_BUS = 60;

    public static final Arret FSS = new Arret("Faculté des Sciences", 450, 300);
    public static final Arret ROUTE_TUNIS = new Arret("Route de Tunis km 4", 450, 170);
    public static final Arret SAKIET_EZZIT = new Arret("Sakiet Ezzit", 500, 60);
    public static final Arret CITE_UNIVERSITAIRE = new Arret("Cité universitaire", 680, 90);
    public static final Arret ENIS = new Arret("ENIS", 660, 250);
    public static final Arret CENTRE_VILLE = new Arret("Centre-ville (Bab Bhar)", 300, 420);
    public static final Arret GARE = new Arret("Gare de Sfax", 190, 530);
    public static final Arret HOPITAL = new Arret("Hôpital Habib Bourguiba", 100, 380);
    public static final Arret ROUTE_GREMDA = new Arret("Route de Gremda", 230, 230);
    public static final Arret ROUTE_AEROPORT = new Arret("Route de l'Aéroport", 600, 430);
    public static final Arret CITE_EL_HABIB = new Arret("Cité El Habib", 790, 520);
    public static final Arret ROUTE_MAHDIA = new Arret("Route de Mahdia", 820, 340);

    private static final Map<String, Ligne> LIGNES = new LinkedHashMap<>();

    static {
        ajouter(new Ligne("L1", "FSS - Sakiet Ezzit - Cité universitaire", 0x1E88E5,
                Arrays.asList(FSS, ROUTE_TUNIS, SAKIET_EZZIT, CITE_UNIVERSITAIRE, ENIS)));
        ajouter(new Ligne("L2", "FSS - Centre-ville - Gare", 0xE53935,
                Arrays.asList(FSS, CENTRE_VILLE, GARE, HOPITAL, ROUTE_GREMDA)));
        ajouter(new Ligne("L3", "FSS - Aéroport - Cité El Habib", 0x43A047,
                Arrays.asList(FSS, ROUTE_AEROPORT, CITE_EL_HABIB, ROUTE_MAHDIA, ENIS)));
    }

    private Reseau() {
    }

    private static void ajouter(Ligne l) {
        LIGNES.put(l.getCode(), l);
    }

    public static Collection<Ligne> lignes() {
        return Collections.unmodifiableCollection(LIGNES.values());
    }

    public static Set<String> codesLignes() {
        return Collections.unmodifiableSet(LIGNES.keySet());
    }

    /** Renvoie la ligne de code donné (L1, L2, L3). */
    public static Ligne ligne(String code) {
        Ligne l = LIGNES.get(code);
        if (l == null) {
            throw new IllegalArgumentException("Ligne inconnue : " + code);
        }
        return l;
    }

    /** Tous les arrêts du réseau, sans doublon. */
    public static List<Arret> arrets() {
        Set<Arret> tous = new LinkedHashSet<>();
        for (Ligne l : LIGNES.values()) {
            tous.addAll(l.getArrets());
        }
        return new ArrayList<>(tous);
    }

    /** Lignes qui desservent l'arrêt donné. */
    public static List<Ligne> lignesDesservant(String nomArret) {
        List<Ligne> res = new ArrayList<>();
        for (Ligne l : LIGNES.values()) {
            if (l.dessert(nomArret)) {
                res.add(l);
            }
        }
        return res;
    }

    /** Vitesse en unités de carte par seconde réelle, pour une vitesse en km/h. */
    public static double unitesParSeconde(double vitesseKmh) {
        return vitesseKmh / 3.6 / METRES_PAR_UNITE * ACCELERATION;
    }

    /** Taux d'occupation d'un bus (0 à 100). */
    public static int tauxOccupation(int passagers) {
        return Math.min(100, Math.round(passagers * 100f / CAPACITE_BUS));
    }
}
