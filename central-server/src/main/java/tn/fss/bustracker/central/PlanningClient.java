package tn.fss.bustracker.central;

import org.omg.CORBA.ORB;
import org.omg.CORBA.SystemException;
import tn.fss.bustracker.common.config.Ports;
import tn.fss.bustracker.corba.planning.Horaire;
import tn.fss.bustracker.corba.planning.HoraireInconnu;
import tn.fss.bustracker.corba.planning.ServicePlanning;
import tn.fss.bustracker.corba.planning.ServicePlanningHelper;
import tn.fss.bustracker.planning.OrbUtil;

import java.rmi.RemoteException;
import java.util.ArrayList;
import java.util.List;

/**
 * Client CORBA du service planning, utilisé par le serveur central (pont RMI → CORBA).
 * La référence est résolue dans le Naming Service à la première utilisation,
 * puis réinitialisée si le serveur planning devient injoignable.
 */
public class PlanningClient {

    private ORB orb;
    private ServicePlanning planning;

    private synchronized ServicePlanning planning() throws RemoteException {
        if (planning == null) {
            try {
                if (orb == null) {
                    orb = OrbUtil.initOrb(new String[0]);
                }
                planning = ServicePlanningHelper.narrow(
                        OrbUtil.namingContext(orb).resolve_str(Ports.CORBA_PLANNING_NAME));
            } catch (Exception e) {
                throw new RemoteException("Service planning CORBA injoignable (Naming port "
                        + Ports.ORB_NAMING + ") : " + e.getMessage());
            }
        }
        return planning;
    }

    private synchronized void oublier() {
        planning = null;
    }

    public List<String> horaires(String ligne, String arret) throws RemoteException {
        try {
            List<String> res = new ArrayList<>();
            for (Horaire h : planning().horairesArret(ligne, arret)) {
                res.add(h.heure);
            }
            return res;
        } catch (SystemException e) {
            oublier();
            throw new RemoteException("Erreur CORBA : " + e);
        }
    }

    /** @return l'heure du dernier départ permettant d'arriver avant arriveeAvant */
    public String dernierDepartPour(String ligne, String arret, String arriveeAvant, int duree)
            throws RemoteException {
        try {
            return planning().dernierDepartPour(ligne, arret, arriveeAvant, duree);
        } catch (HoraireInconnu e) {
            throw new RemoteException(e.raison);
        } catch (SystemException e) {
            oublier();
            throw new RemoteException("Erreur CORBA : " + e);
        }
    }
}
