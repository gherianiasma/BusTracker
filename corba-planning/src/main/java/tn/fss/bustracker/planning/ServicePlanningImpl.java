package tn.fss.bustracker.planning;

import tn.fss.bustracker.corba.planning.Horaire;
import tn.fss.bustracker.corba.planning.HoraireInconnu;
import tn.fss.bustracker.corba.planning.ServicePlanningPOA;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * Servant CORBA : implémente les opérations décrites dans Planning.idl
 * en héritant du skeleton ServicePlanningPOA généré par idlj.
 */
public class ServicePlanningImpl extends ServicePlanningPOA {

    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    private final GrilleHoraire grille;

    public ServicePlanningImpl(GrilleHoraire grille) {
        this.grille = grille;
    }

    @Override
    public Horaire[] horairesArret(String ligne, String arret) {
        List<LocalTime> h = grille.horaires(ligne, arret);
        Horaire[] res = new Horaire[h.size()];
        for (int i = 0; i < res.length; i++) {
            res[i] = new Horaire(ligne, arret, h.get(i).format(HH_MM));
        }
        log("horairesArret(" + ligne + ", " + arret + ") -> " + res.length + " horaires");
        return res;
    }

    @Override
    public String prochainDepart(String ligne, String arret, String apresHeure) throws HoraireInconnu {
        LocalTime apres = parse(apresHeure);
        for (LocalTime t : horairesOuErreur(ligne, arret)) {
            if (!t.isBefore(apres)) {
                log("prochainDepart(" + ligne + ", " + arret + ", " + apresHeure + ") -> " + t.format(HH_MM));
                return t.format(HH_MM);
            }
        }
        throw new HoraireInconnu("Plus de départ après " + apresHeure + " sur la ligne " + ligne);
    }

    @Override
    public String dernierDepartPour(String ligne, String arret, String arriveeAvant, int dureeTrajetMin)
            throws HoraireInconnu {
        LocalTime limite = parse(arriveeAvant).minusMinutes(dureeTrajetMin);
        LocalTime meilleur = null;
        for (LocalTime t : horairesOuErreur(ligne, arret)) {
            if (!t.isAfter(limite)) {
                meilleur = t;
            }
        }
        if (meilleur == null) {
            throw new HoraireInconnu("Aucun bus " + ligne + " ne permet d'arriver avant " + arriveeAvant);
        }
        log("dernierDepartPour(" + ligne + ", " + arret + ", " + arriveeAvant + ") -> " + meilleur.format(HH_MM));
        return meilleur.format(HH_MM);
    }

    @Override
    public int nombreDeparts(String ligne) {
        return grille.nombreDeparts(ligne);
    }

    private List<LocalTime> horairesOuErreur(String ligne, String arret) throws HoraireInconnu {
        List<LocalTime> h = grille.horaires(ligne, arret);
        if (h.isEmpty()) {
            throw new HoraireInconnu("Pas d'horaire pour " + ligne + " à l'arrêt " + arret);
        }
        return h;
    }

    private static LocalTime parse(String heure) throws HoraireInconnu {
        try {
            return LocalTime.parse(heure.length() == 4 ? "0" + heure : heure, HH_MM);
        } catch (DateTimeParseException e) {
            throw new HoraireInconnu("Heure invalide (format HH:mm attendu) : " + heure);
        }
    }

    private static void log(String msg) {
        System.out.println("[planning] " + msg);
    }
}
