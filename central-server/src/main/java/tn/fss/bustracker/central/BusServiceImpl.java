package tn.fss.bustracker.central;

import tn.fss.bustracker.common.model.Incident;
import tn.fss.bustracker.common.model.Ligne;
import tn.fss.bustracker.common.model.Passage;
import tn.fss.bustracker.common.model.Position;
import tn.fss.bustracker.common.model.Reseau;
import tn.fss.bustracker.common.model.Statistiques;
import tn.fss.bustracker.common.model.Trajet;
import tn.fss.bustracker.common.model.TypeIncident;
import tn.fss.bustracker.common.rmi.AlerteCallback;
import tn.fss.bustracker.common.rmi.BusService;
import tn.fss.bustracker.planning.GrilleHoraire;

import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Implémentation du service distant. Chaque appel RMI s'exécute dans un thread
 * du runtime RMI : les structures partagées (PositionStore...) sont thread-safe.
 */
public class BusServiceImpl extends UnicastRemoteObject implements BusService {

    private static final long serialVersionUID = 1L;
    /** arriver à la faculté au moins 5 minutes avant le cours */
    private static final int MARGE_AVANT_COURS_MIN = 5;

    private final transient PositionStore store;
    private final transient AlerteManager alertes;
    private final transient SuiviIncidents suivi = new SuiviIncidents();
    private final transient PlanningClient planning = new PlanningClient();

    public BusServiceImpl(PositionStore store) throws RemoteException {
        super();
        this.store = store;
        this.alertes = new AlerteManager(this::prochainsPassages);
        this.alertes.demarrer();
    }

    public AlerteManager getAlertes() {
        return alertes;
    }

    public SuiviIncidents getSuivi() {
        return suivi;
    }

    @Override
    public List<Ligne> getLignes() {
        return new ArrayList<>(Reseau.getLignes());
    }

    @Override
    public List<Passage> prochainsPassages(String arret) throws RemoteException {
        List<Passage> res = new ArrayList<>();
        for (Ligne l : Reseau.lignesDesservant(arret)) {
            res.addAll(prochainsPassages(l.getCode(), arret));
        }
        Collections.sort(res);
        return res;
    }

    @Override
    public List<Passage> prochainsPassages(String ligne, String arret) throws RemoteException {
        Ligne l = verifierLigneArret(ligne, arret);
        List<Passage> res = new ArrayList<>();
        int rang = l.indexOf(arret);
        for (Position p : store.actives(ligne)) {
            int minutes = EtaCalculator.minutesAvantArrivee(l, p, rang);
            if (minutes >= 0) {
                res.add(new Passage(l.getCode(), p.getIdBus(), l.getArrets().get(rang).getNom(),
                        minutes, occupation(p)));
            }
        }
        Collections.sort(res);
        return res;
    }

    @Override
    public List<Position> getPositions(String ligne) {
        return store.parLigne(ligne);
    }

    @Override
    public long enregistrerAlerte(String ligne, String arret, int minutesAvant, AlerteCallback callback)
            throws RemoteException {
        verifierLigneArret(ligne, arret);
        if (callback == null) {
            throw new RemoteException("Callback obligatoire");
        }
        if (minutesAvant < 1 || minutesAvant > 60) {
            throw new RemoteException("Le délai doit être compris entre 1 et 60 minutes");
        }
        return alertes.enregistrer(ligne, arret, minutesAvant, callback);
    }

    @Override
    public boolean annulerAlerte(long idAlerte) {
        return alertes.annuler(idAlerte);
    }

    @Override
    public List<String> horairesPrevus(String ligne, String arret) throws RemoteException {
        Ligne l = verifierLigneArret(ligne, arret);
        return planning.horaires(l.getCode(), l.getArrets().get(l.indexOf(arret)).getNom());
    }

    /**
     * Pont RMI → CORBA : calcule la durée du trajet jusqu'à la faculté puis
     * demande au service planning le dernier départ compatible avec l'heure du cours.
     */
    @Override
    public String conseilDepart(String ligne, String arret, String heureCours) throws RemoteException {
        Ligne l = verifierLigneArret(ligne, arret);
        int iDepart = l.indexOf(arret);
        int iFss = l.indexOf(Reseau.FSS);
        if (iFss < 0) {
            throw new RemoteException("La ligne " + ligne + " ne dessert pas la " + Reseau.FSS);
        }
        if (iDepart > iFss) {
            throw new RemoteException("L'arrêt " + arret + " est après la faculté sur la ligne " + ligne);
        }
        LocalTime cours;
        try {
            cours = LocalTime.parse(heureCours.length() == 4 ? "0" + heureCours : heureCours);
        } catch (DateTimeParseException e) {
            throw new RemoteException("Heure de cours invalide (format HH:mm) : " + heureCours);
        }
        int duree = GrilleHoraire.minutesEntre(l, iDepart, iFss);
        LocalTime arriveeAvant = cours.minusMinutes(MARGE_AVANT_COURS_MIN);
        String nomArret = l.getArrets().get(iDepart).getNom();
        String depart = planning.dernierDepartPour(l.getCode(), nomArret, arriveeAvant.toString(), duree);
        LocalTime arrivee = LocalTime.parse(depart).plusMinutes(duree);

        StringBuilder conseil = new StringBuilder()
                .append("Prends le ").append(l.getCode()).append(" de ").append(depart)
                .append(" à « ").append(nomArret).append(" » : arrivée à la faculté vers ").append(arrivee)
                .append(" (").append(duree).append(" min de trajet) pour ton cours de ").append(cours).append('.');
        String alerte = perturbationRecente(l.getCode());
        if (alerte != null) {
            conseil.append("\n⚠ ").append(alerte).append(" Pense à partir plus tôt.");
        }
        return conseil.toString();
    }

    /** Retard ou panne signalé sur la ligne dans les 30 dernières minutes. */
    private String perturbationRecente(String ligne) {
        LocalDateTime limite = LocalDateTime.now().minusMinutes(30);
        for (Incident i : suivi.recents()) {
            if (i.getLigne().equalsIgnoreCase(ligne) && i.getDate().isAfter(limite)
                    && (i.getType() == TypeIncident.RETARD || i.getType() == TypeIncident.PANNE
                    || i.getType() == TypeIncident.ACCIDENT)) {
                return i.toMessagePerturbation();
            }
        }
        return null;
    }

    @Override
    public Trajet chercherTrajet(String depart, String arrivee) throws RemoteException {
        if (Reseau.lignesDesservant(depart).isEmpty() || Reseau.lignesDesservant(arrivee).isEmpty()) {
            throw new RemoteException("Arrêt inconnu : " + (Reseau.lignesDesservant(depart).isEmpty() ? depart : arrivee));
        }
        if (depart.equalsIgnoreCase(arrivee)) {
            throw new RemoteException("Le départ et l'arrivée sont identiques");
        }
        Trajet t = PlanificateurTrajet.chercher(depart, arrivee);
        if (t == null) {
            throw new RemoteException("Aucun trajet de " + depart + " vers " + arrivee
                    + " avec au plus une correspondance");
        }
        // temps réel : quand passe le prochain bus de la première ligne ?
        String premiereLigne = t.getLignes().get(0);
        List<Passage> prochains = prochainsPassages(premiereLigne, t.getDepart());
        if (prochains.isEmpty()) {
            return t;
        }
        List<String> etapes = new ArrayList<>();
        etapes.add("Prochain " + premiereLigne + " à « " + t.getDepart() + " » : " + prochains.get(0).getMinutes()
                + " min (" + prochains.get(0).getIdBus() + ")");
        etapes.addAll(t.getEtapes());
        return new Trajet(t.getDepart(), t.getArrivee(), etapes, t.getLignes(),
                t.getDureeMinutes() + prochains.get(0).getMinutes(), t.getCorrespondances());
    }

    @Override
    public Statistiques getStatistiques() {
        Statistiques s = new Statistiques();
        int actifs = 0;
        int horsLigne = 0;
        int passagers = 0;
        for (Position p : store.toutes()) {
            if (store.estHorsLigne(p)) {
                horsLigne++;
            } else {
                actifs++;
                passagers += p.getPassagers();
                s.getBusParLigne().merge(p.getLigne(), 1, Integer::sum);
            }
        }
        s.setBusActifs(actifs);
        s.setBusHorsLigne(horsLigne);
        s.setPassagersTotal(passagers);
        s.setAlertesActives(alertes.nombreActives());
        s.getIncidentsParType().putAll(suivi.parType());
        s.setSignalements(suivi.signalements());
        return s;
    }

    // ------------------------------------------------------------------ utilitaires

    protected PositionStore getStore() {
        return store;
    }

    /** Taux d'occupation en % pour un bus de 60 places. */
    static int occupation(Position p) {
        return Math.min(100, p.getPassagers() * 100 / 60);
    }

    static Ligne verifierLigneArret(String ligne, String arret) throws RemoteException {
        Ligne l = Reseau.getLigne(ligne);
        if (l == null) {
            throw new RemoteException("Ligne inconnue : " + ligne);
        }
        if (!l.dessert(arret)) {
            throw new RemoteException("La ligne " + ligne + " ne dessert pas l'arrêt " + arret);
        }
        return l;
    }
}
