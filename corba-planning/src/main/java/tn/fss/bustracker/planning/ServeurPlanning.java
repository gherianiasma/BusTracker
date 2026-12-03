package tn.fss.bustracker.planning;

import org.omg.CORBA.ORB;
import org.omg.CosNaming.NameComponent;
import org.omg.CosNaming.NamingContextExt;
import org.omg.PortableServer.POA;
import org.omg.PortableServer.POAHelper;
import tn.fss.bustracker.common.config.Ports;
import tn.fss.bustracker.corba.planning.ServicePlanning;
import tn.fss.bustracker.corba.planning.ServicePlanningHelper;

/**
 * Serveur CORBA du planning :
 * ORB → RootPOA → activation du servant → enregistrement dans le Naming Service.
 * Prérequis : ServeurNoms lancé (port 1050).
 */
public final class ServeurPlanning {

    private ServeurPlanning() {
    }

    public static void main(String[] args) throws Exception {
        ORB orb = OrbUtil.initOrb(args);

        POA rootPoa = POAHelper.narrow(orb.resolve_initial_references("RootPOA"));
        rootPoa.the_POAManager().activate();

        ServicePlanningImpl servant = new ServicePlanningImpl(new GrilleHoraire());
        org.omg.CORBA.Object ref = rootPoa.servant_to_reference(servant);
        ServicePlanning planning = ServicePlanningHelper.narrow(ref);

        NamingContextExt naming = OrbUtil.namingContext(orb);
        NameComponent[] nom = naming.to_name(Ports.CORBA_PLANNING_NAME);
        naming.rebind(nom, planning);

        System.out.println("Service CORBA « " + Ports.CORBA_PLANNING_NAME + " » enregistré (Naming port "
                + Ports.ORB_NAMING + "). En attente de requêtes...");
        orb.run();
    }
}
