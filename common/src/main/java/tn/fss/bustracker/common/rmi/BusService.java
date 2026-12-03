package tn.fss.bustracker.common.rmi;

import tn.fss.bustracker.common.model.Ligne;
import tn.fss.bustracker.common.model.Passage;
import tn.fss.bustracker.common.model.Position;
import tn.fss.bustracker.common.model.Statistiques;
import tn.fss.bustracker.common.model.Trajet;

import java.rmi.Remote;
import java.rmi.RemoteException;
import java.util.List;

/**
 * Service distant du serveur central, publié dans l'annuaire JNDI
 * sous le nom rmi://host:1099/BusService.
 */
public interface BusService extends Remote {

    /** Toutes les lignes du réseau avec leurs arrêts. */
    List<Ligne> getLignes() throws RemoteException;

    /** Prochains passages, toutes lignes confondues, à un arrêt. */
    List<Passage> prochainsPassages(String arret) throws RemoteException;

    /** Prochains passages d'une ligne à un arrêt. */
    List<Passage> prochainsPassages(String ligne, String arret) throws RemoteException;

    /** Dernières positions connues des bus d'une ligne ("*" = toutes les lignes). */
    List<Position> getPositions(String ligne) throws RemoteException;

    /**
     * « Préviens-moi » : le serveur rappellera le client quand un bus de la ligne
     * sera à moins de minutesAvant minutes de l'arrêt.
     * @return identifiant de l'alerte
     */
    long enregistrerAlerte(String ligne, String arret, int minutesAvant, AlerteCallback callback)
            throws RemoteException;

    boolean annulerAlerte(long idAlerte) throws RemoteException;

    /** Horaires théoriques d'une ligne à un arrêt (fournis par le service CORBA planning). */
    List<String> horairesPrevus(String ligne, String arret) throws RemoteException;

    /**
     * Conseil lié à l'emploi du temps : quel bus prendre pour être à la faculté
     * avant heureCours (format HH:mm). Exemple : « Prends le L1 de 07:52 ».
     */
    String conseilDepart(String ligne, String arret, String heureCours) throws RemoteException;

    /** Planificateur de trajet entre deux arrêts (avec au plus une correspondance). */
    Trajet chercherTrajet(String depart, String arrivee) throws RemoteException;

    /** Statistiques instantanées pour la supervision. */
    Statistiques getStatistiques() throws RemoteException;
}
