package tn.fss.bustracker.central;

import tn.fss.bustracker.common.model.Ligne;
import tn.fss.bustracker.common.model.Passage;
import tn.fss.bustracker.common.model.Position;
import tn.fss.bustracker.common.model.Reseau;
import tn.fss.bustracker.common.model.Statistiques;
import tn.fss.bustracker.common.model.Trajet;
import tn.fss.bustracker.common.rmi.AlerteCallback;
import tn.fss.bustracker.common.rmi.BusService;

import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Implémentation du service distant. Chaque appel RMI s'exécute dans un thread
 * du runtime RMI : les structures partagées (PositionStore...) sont thread-safe.
 */
public class BusServiceImpl extends UnicastRemoteObject implements BusService {

    private static final long serialVersionUID = 1L;

    private final transient PositionStore store;
    private final transient AlerteManager alertes;
    private final transient SuiviIncidents suivi = new SuiviIncidents();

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
        throw new RemoteException("Service planning pas encore disponible");
    }

    @Override
    public String conseilDepart(String ligne, String arret, String heureCours) throws RemoteException {
        throw new RemoteException("Service planning pas encore disponible");
    }

    @Override
    public Trajet chercherTrajet(String depart, String arrivee) throws RemoteException {
        throw new RemoteException("Planificateur de trajet pas encore disponible");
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
