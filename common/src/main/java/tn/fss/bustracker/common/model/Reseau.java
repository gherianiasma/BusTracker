package tn.fss.bustracker.common.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Description statique du réseau de bus (lignes et arrêts), partagée par
 * le simulateur, le serveur central et les clients.
 * Coordonnées sur une carte 800x600, 1 unité = 10 mètres.
 * Correspondances : Rond-point Picville (L1/L3), Route Soukra km2 (L1/L2), Cité El Habib (L2/L3).
 */
public final class Reseau {

    public static final String FSS = "Faculté des Sciences";

    /** Nombre de mètres représentés par une unité de la carte. */
    public static final double METRES_PAR_UNITE = 10.0;
    /** Nombre de places dans un bus (pour le taux d'affluence). */
    public static final int CAPACITE_BUS = 60;

    private static final List<Ligne> LIGNES = Collections.unmodifiableList(Arrays.asList(
            new Ligne("L1", "Bab Bhar ↔ Faculté des Sciences", "#E53935", Arrays.asList(
                    new Arret("Bab Bhar", 100, 300),
                    new Arret("Gare Sfax", 180, 320),
                    new Arret("Rond-point Picville", 260, 330),
                    new Arret("Route Soukra km2", 360, 340),
                    new Arret("Cité Universitaire", 460, 350),
                    new Arret(FSS, 560, 360))),
            new Ligne("L2", "Sakiet Ezzit ↔ Faculté des Sciences", "#1E88E5", Arrays.asList(
                    new Arret("Sakiet Ezzit", 140, 80),
                    new Arret("Route de Tunis km4", 220, 150),
                    new Arret("Cité El Habib", 320, 230),
                    new Arret("Route Soukra km2", 360, 340),
                    new Arret("Cité Universitaire", 460, 350),
                    new Arret(FSS, 560, 360))),
            new Ligne("L3", "Route Gremda ↔ Aéroport", "#43A047", Arrays.asList(
                    new Arret("Route Gremda km3", 420, 90),
                    new Arret("Cité El Habib", 320, 230),
                    new Arret("Rond-point Picville", 260, 330),
                    new Arret("Route de l'Aéroport", 280, 450),
                    new Arret("Aéroport Sfax-Thyna", 300, 550)))
    ));

    private Reseau() {
    }

    public static List<Ligne> getLignes() {
        return LIGNES;
    }

    public static Ligne getLigne(String code) {
        for (Ligne l : LIGNES) {
            if (l.getCode().equalsIgnoreCase(code)) {
                return l;
            }
        }
        return null;
    }

    /** Tous les arrêts du réseau, sans doublon, dans l'ordre des lignes. */
    public static List<String> getNomsArrets() {
        Set<String> noms = new LinkedHashSet<>();
        for (Ligne l : LIGNES) {
            for (Arret a : l.getArrets()) {
                noms.add(a.getNom());
            }
        }
        return new ArrayList<>(noms);
    }

    /** Vitesse en unités de carte par seconde, pour une vitesse en km/h. */
    public static double unitesParSeconde(double vitesseKmh) {
        return vitesseKmh / 3.6 / METRES_PAR_UNITE;
    }

    /** Taux d'occupation d'un bus (0 à 100 %). */
    public static int tauxOccupation(int passagers) {
        return Math.min(100, Math.round(passagers * 100f / CAPACITE_BUS));
    }

    /** Lignes qui desservent un arrêt. */
    public static List<Ligne> lignesDesservant(String nomArret) {
        List<Ligne> res = new ArrayList<>();
        for (Ligne l : LIGNES) {
            if (l.dessert(nomArret)) {
                res.add(l);
            }
        }
        return res;
    }
}
