package tn.fss.bustracker.common.model;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ReseauTest {

    private static final double EPS = 1e-6;

    @Test
    public void troisLignesPassentParLaFss() {
        assertEquals(3, Reseau.lignes().size());
        assertEquals(3, Reseau.lignesDesservant(Reseau.FSS.getNom()).size());
        assertEquals(2, Reseau.lignesDesservant(Reseau.ENIS.getNom()).size());
    }

    @Test
    public void pointEtAbscisseSontReciproques() {
        Ligne l1 = Reseau.ligne("L1");
        for (double s = 0; s < l1.getLongueur(); s += 37.5) {
            double[] p = l1.point(s);
            assertEquals(s, l1.abscisse(p[0], p[1]), 1e-3);
        }
    }

    @Test
    public void laLigneEstCirculaire() {
        Ligne l2 = Reseau.ligne("L2");
        double[] debut = l2.point(0);
        double[] tour = l2.point(l2.getLongueur());
        assertEquals(debut[0], tour[0], EPS);
        assertEquals(debut[1], tour[1], EPS);
        assertEquals(10, l2.distanceDevant(l2.getLongueur() - 5, 5), EPS);
    }

    @Test
    public void lePremierArretEstALAbscisseZero() {
        Ligne l3 = Reseau.ligne("L3");
        assertEquals(0, l3.abscisseArret(0), EPS);
        assertTrue(l3.dessert("ENIS"));
        assertFalse(l3.dessert("Gare de Sfax"));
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
