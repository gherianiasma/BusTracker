package tn.fss.bustracker.common.model;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class ReseauTest {

    private static final double EPS = 1e-6;

    @Test
    public void correspondancesDuReseau() {
        assertEquals(3, Reseau.getLignes().size());
        assertEquals(2, Reseau.lignesDesservant(Reseau.FSS).size());
        assertEquals(2, Reseau.lignesDesservant("Cité El Habib").size());
        assertEquals(2, Reseau.lignesDesservant("Rond-point Picville").size());
        assertNull(Reseau.getLigne("L9"));
    }

    @Test
    public void pointEtAbscisseSontReciproques() {
        for (Ligne l : Reseau.getLignes()) {
            for (double s = 0; s < l.getLongueur(); s += 17.5) {
                double[] p = l.point(s);
                assertEquals(l.getCode() + " s=" + s, s, l.abscisse(p[0], p[1]), 1e-3);
            }
        }
    }

    @Test
    public void lesExtremitesSontLesTerminus() {
        Ligne l1 = Reseau.getLigne("L1");
        assertEquals(0, l1.abscisseArret(0), EPS);
        double[] fin = l1.point(l1.getLongueur() + 100); // borné au terminus
        assertEquals(560, fin[0], EPS);
        assertEquals(360, fin[1], EPS);
        assertEquals(l1.getLongueur(), l1.abscisseArret(l1.getArrets().size() - 1), EPS);
    }

    @Test
    public void arretsDesservis() {
        Ligne l3 = Reseau.getLigne("L3");
        assertTrue(l3.dessert("Cité El Habib"));
        assertFalse(l3.dessert(Reseau.FSS));
        assertEquals(1, l3.indexOf("cité el habib"));
    }

    @Test
    public void datagrammeAllerRetour() {
        Position p = Position.fromDatagram("L1;BUS03;245;310;32;18;1733241600");
        assertEquals("BUS03", p.getIdBus());
        assertEquals("L1", p.getLigne());
        assertEquals("L1;BUS03;245;310;32;18;1733241600", p.toDatagram());
    }

    @Test(expected = IllegalArgumentException.class)
    public void datagrammeInvalideRefuse() {
        Position.fromDatagram("L1;BUS03;245");
    }

    @Test
    public void tauxOccupationBorne() {
        assertEquals(50, Reseau.tauxOccupation(30));
        assertEquals(100, Reseau.tauxOccupation(90));
    }
}
