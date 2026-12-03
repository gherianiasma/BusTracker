package tn.fss.bustracker.simulator;

import org.junit.Test;
import tn.fss.bustracker.common.model.Arret;
import tn.fss.bustracker.common.model.Ligne;
import tn.fss.bustracker.common.model.Position;
import tn.fss.bustracker.common.model.Reseau;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class BusTest {

    @Test
    public void leBusVaJusquAuTerminusPuisRepartDuDebut() {
        Ligne l1 = Reseau.getLigne("L1");
        Bus bus = new Bus("T1", l1, l1.getLongueur() - 1, new AtomicReference<>(), 42);
        assertEquals(Reseau.FSS, bus.getProchainArret());

        Arret depart = l1.getArrets().get(0);
        boolean auTerminus = false;
        boolean revenuAuDepart = false;
        for (int i = 0; i < 10 && !revenuAuDepart; i++) {
            bus.avancer(2);
            Position p = bus.position();
            if (p.getX() == 560 && p.getY() == 360) {
                auTerminus = true;
                assertEquals("tout le monde descend au terminus", 0, p.getPassagers());
            }
            revenuAuDepart = p.getX() == depart.getX() && p.getY() == depart.getY();
        }
        assertTrue(auTerminus);
        assertTrue(revenuAuDepart);
        assertEquals("Gare Sfax", bus.getProchainArret());
    }

    @Test
    public void unBusImmobiliseNeBougePas() {
        Ligne l2 = Reseau.getLigne("L2");
        Bus bus = new Bus("T2", l2, 50, new AtomicReference<>(), 7);
        bus.setEtat(Bus.Etat.IMMOBILISE);
        Position avant = bus.position();
        bus.avancer(2);
        Position apres = bus.position();
        assertEquals(avant.getX(), apres.getX(), 0);
        assertEquals(avant.getY(), apres.getY(), 0);
        assertEquals(0, apres.getVitesse(), 0);
    }
}
