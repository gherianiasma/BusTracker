package tn.fss.bustracker.common.rmi;

import tn.fss.bustracker.common.model.Passage;

import java.rmi.Remote;
import java.rmi.RemoteException;

/**
 * Interface de rappel (callback) RMI implémentée côté client.
 * Le serveur central appelle ces méthodes pour prévenir l'étudiant,
 * sans que le client ait à interroger le serveur en boucle.
 */
public interface AlerteCallback extends Remote {

    /** Le bus attendu arrive bientôt à l'arrêt demandé. */
    void busBientotLa(Passage passage) throws RemoteException;

    /** Une perturbation concerne la ligne suivie (retard, panne...). */
    void perturbation(String ligne, String message) throws RemoteException;
}
