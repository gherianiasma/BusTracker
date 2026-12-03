package tn.fss.bustracker.central;

import tn.fss.bustracker.common.model.Arret;
import tn.fss.bustracker.common.model.Ligne;
import tn.fss.bustracker.common.model.Reseau;
import tn.fss.bustracker.common.model.Trajet;
import tn.fss.bustracker.planning.GrilleHoraire;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Planificateur de trajet : cherche le trajet le plus court entre deux arrêts,
 * en direct ou avec une correspondance (les lignes vont du premier au dernier arrêt).
 */
public final class PlanificateurTrajet {

    /** Temps moyen perdu à une correspondance (marche + attente). */
    static final int MINUTES_CORRESPONDANCE = 5;

    private PlanificateurTrajet() {
    }

    /** @return le meilleur trajet, ou null si aucun trajet n'existe */
    public static Trajet chercher(String depart, String arrivee) {
        Trajet meilleur = null;

        // 1. trajets directs
        for (Ligne l : Reseau.getLignes()) {
            int i = l.indexOf(depart);
            int j = l.indexOf(arrivee);
            if (i >= 0 && j > i) {
                int duree = GrilleHoraire.minutesEntre(l, i, j);
                Trajet t = new Trajet(nom(l, i), nom(l, j),
                        Arrays.asList(monter(l, i), descendre(l, i, j, duree)),
                        List.of(l.getCode()), duree, 0);
                meilleur = plusCourt(meilleur, t);
            }
        }

        // 2. une correspondance à un arrêt commun
        for (Ligne l1 : Reseau.getLignes()) {
            int i = l1.indexOf(depart);
            if (i < 0) {
                continue;
            }
            for (int k = i + 1; k < l1.getArrets().size(); k++) {
                String correspondance = nom(l1, k);
                for (Ligne l2 : Reseau.getLignes()) {
                    if (l2 == l1) {
                        continue;
                    }
                    int c = l2.indexOf(correspondance);
                    int j = l2.indexOf(arrivee);
                    if (c >= 0 && j > c) {
                        int d1 = GrilleHoraire.minutesEntre(l1, i, k);
                        int d2 = GrilleHoraire.minutesEntre(l2, c, j);
                        List<String> etapes = new ArrayList<>();
                        etapes.add(monter(l1, i));
                        etapes.add(descendre(l1, i, k, d1));
                        etapes.add("Correspondance à « " + correspondance + " » (~" + MINUTES_CORRESPONDANCE + " min)");
                        etapes.add(monter(l2, c));
                        etapes.add(descendre(l2, c, j, d2));
                        Trajet t = new Trajet(nom(l1, i), nom(l2, j), etapes,
                                Arrays.asList(l1.getCode(), l2.getCode()),
                                d1 + MINUTES_CORRESPONDANCE + d2, 1);
                        meilleur = plusCourt(meilleur, t);
                    }
                }
            }
        }
        return meilleur;
    }

    private static Trajet plusCourt(Trajet a, Trajet b) {
        if (a == null) {
            return b;
        }
        // à durée égale, on préfère le trajet sans correspondance
        if (b.getDureeMinutes() < a.getDureeMinutes()
                || (b.getDureeMinutes() == a.getDureeMinutes() && b.getCorrespondances() < a.getCorrespondances())) {
            return b;
        }
        return a;
    }

    private static String nom(Ligne l, int i) {
        return l.getArrets().get(i).getNom();
    }

    private static String monter(Ligne l, int i) {
        List<Arret> a = l.getArrets();
        return "Monter dans le " + l.getCode() + " à « " + a.get(i).getNom() + " » (direction "
                + a.get(a.size() - 1).getNom() + ")";
    }

    private static String descendre(Ligne l, int de, int a, int duree) {
        int n = a - de;
        return "Descendre à « " + nom(l, a) + " » après " + n + " arrêt" + (n > 1 ? "s" : "") + " (~" + duree + " min)";
    }
}
