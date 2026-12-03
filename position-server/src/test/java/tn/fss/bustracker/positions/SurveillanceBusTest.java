package tn.fss.bustracker.positions;

import org.junit.Test;
import tn.fss.bustracker.common.config.TempsReel;
import tn.fss.bustracker.common.model.Perturbation;
import tn.fss.bustracker.common.model.Position;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class SurveillanceBusTest {

    private static Position pos(double x, double y) {
        return new Position("BUS01", "L1", x, y, 30, 10, 0);
    }

    @Test
    public void busQuiRouleEstNormal() {
        long t0 = 1_000_000;
        SuiviBus s = SuiviBus.premier(pos(0, 0), t0).avecPosition(pos(10, 0), t0 + 2000);
        assertEquals(SuiviBus.Statut.NORMAL, SurveillanceBus.statutAttendu(s, t0 + 3000));
    }

    @Test
    public void busQuiNeBougePlusDevientImmobile() {
        long t0 = 1_000_000;
        SuiviBus s = SuiviBus.premier(pos(5, 5), t0);
        long t = t0;
        while (t < t0 + TempsReel.DELAI_IMMOBILE_MS + 2000) {
            t += 2000;
            s = s.avecPosition(pos(5, 5), t);
        }
        assertEquals(SuiviBus.Statut.IMMOBILE, SurveillanceBus.statutAttendu(s, t));
    }

    @Test
    public void busMuetDevientHorsLigne() {
        long t0 = 1_000_000;
        SuiviBus s = SuiviBus.premier(pos(0, 0), t0);
        assertEquals(SuiviBus.Statut.HORS_LIGNE,
                SurveillanceBus.statutAttendu(s, t0 + TempsReel.DELAI_HORS_LIGNE_MS + 1));
    }

    @Test
    public void busMuetNEstPasSignaleImmobileAvantHorsLigne() {
        long t0 = 1_000_000;
        SuiviBus s = SuiviBus.premier(pos(0, 0), t0);
        assertEquals(SuiviBus.Statut.NORMAL,
                SurveillanceBus.statutAttendu(s, t0 + TempsReel.DELAI_IMMOBILE_MS + 5000));
    }

    @Test
    public void uneSeulePerturbationParChangementDEtat() {
        RegistrePositions registre = new RegistrePositions();
        List<Perturbation> publiees = new ArrayList<>();
        SurveillanceBus surveillance = new SurveillanceBus(registre, publiees::add);
        registre.enregistrer(pos(0, 0));
        // on vieillit artificiellement la dernière réception
        registre.modifier("BUS01", s -> SuiviBus.premier(s.getPosition(),
                System.currentTimeMillis() - TempsReel.DELAI_HORS_LIGNE_MS - 1000));

        surveillance.verifier();
        surveillance.verifier();

        assertEquals(1, publiees.size());
        assertEquals(Perturbation.Type.HORS_LIGNE, publiees.get(0).getType());
        assertTrue(publiees.get(0).getMessage().contains("BUS01"));
        assertEquals(SuiviBus.Statut.HORS_LIGNE, registre.get("BUS01").getStatut());

        // le bus réémet : retour à la normale
        registre.enregistrer(pos(20, 0));
        surveillance.verifier();
        assertEquals(2, publiees.size());
        assertEquals(Perturbation.Type.RETABLI, publiees.get(1).getType());
    }
}
