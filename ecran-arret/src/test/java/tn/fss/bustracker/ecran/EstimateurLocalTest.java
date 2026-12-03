package tn.fss.bustracker.ecran;

import org.junit.Test;
import tn.fss.bustracker.common.model.Ligne;
import tn.fss.bustracker.common.model.Passage;
import tn.fss.bustracker.common.model.Position;
import tn.fss.bustracker.common.model.Reseau;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class EstimateurLocalTest {

    private static Position surLigne(String id, Ligne l, double s, double vitesse) {
        double[] p = l.point(s);
        return new Position(id, l.getCode(), p[0], p[1], vitesse, 30, 0);
    }

    @Test
    public void tempsDAttenteCalculeLeLongDeLaLigne() {
        Ligne l1 = Reseau.getLigne("L1");
        int iFss = l1.indexOf(Reseau.FSS);
        // 360 km/h = 100 m/s = 10 unités/s : à 300 unités du terminus -> 30 s = 0,5 min
        double s = l1.getLongueur() - 300;
        Position p = surLigne("B1", l1, s, 360);
        // il reste à desservir « Route Soukra km2 » et « Cité Universitaire » : 2 x 0,5 min
        assertTrue(l1.abscisseArret(3) > s && l1.abscisseArret(2) < s);
        assertEquals(Math.round(0.5 + 2 * 0.5), EstimateurLocal.minutesAvantArrivee(l1, p, iFss));
    }

    @Test
    public void busDejaPasseEstIgnore() {
        Ligne l1 = Reseau.getLigne("L1");
        Position p = surLigne("B1", l1, l1.abscisseArret(3) + 20, 30);
        assertEquals(-1, EstimateurLocal.minutesAvantArrivee(l1, p, 2));
        assertEquals(0, EstimateurLocal.minutesAvantArrivee(l1, surLigne("B2", l1, l1.abscisseArret(2), 0), 2));
    }

    @Test
    public void passagesTriesEtFiltresParArret() {
        EstimateurLocal e = new EstimateurLocal();
        Ligne l1 = Reseau.getLigne("L1");
        Ligne l2 = Reseau.getLigne("L2");
        Ligne l3 = Reseau.getLigne("L3");
        e.majPosition(surLigne("LOIN", l1, 0, 30));
        e.majPosition(surLigne("PRES", l2, l2.getLongueur() - 30, 30));
        e.majPosition(surLigne("AUTRE", l3, 0, 30)); // L3 ne dessert pas la FSS
        List<Passage> p = e.prochainsPassages(Reseau.FSS, System.currentTimeMillis());
        assertEquals(2, p.size());
        assertEquals("PRES", p.get(0).getIdBus());
        assertEquals("LOIN", p.get(1).getIdBus());
        assertTrue(p.get(0).getMinutes() <= p.get(1).getMinutes());
    }

    @Test
    public void positionsPerimeesIgnorees() {
        EstimateurLocal e = new EstimateurLocal();
        e.majPosition(surLigne("B1", Reseau.getLigne("L1"), 0, 30));
        assertTrue(e.prochainsPassages(Reseau.FSS, System.currentTimeMillis() + 60_000).isEmpty());
    }
}
