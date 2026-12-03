package tn.fss.bustracker.client.alertes;

import tn.fss.bustracker.common.model.Passage;
import tn.fss.bustracker.common.rmi.AlerteCallback;

import javax.swing.SwingUtilities;
import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;

/**
 * Objet distant exporté par le client : le serveur central l'appelle (callback).
 * Les appels arrivent dans un thread RMI : on repasse dans le thread Swing (EDT)
 * avant de toucher à l'interface.
 */
public class AlerteCallbackImpl extends UnicastRemoteObject implements AlerteCallback {

    private static final long serialVersionUID = 1L;

    /** Réaction de l'interface aux rappels du serveur. */
    public interface Ecouteur {
        void busBientotLa(Passage passage);

        void perturbation(String ligne, String message);
    }

    private final transient Ecouteur ecouteur;

    public AlerteCallbackImpl(Ecouteur ecouteur) throws RemoteException {
        super();
        this.ecouteur = ecouteur;
    }

    @Override
    public void busBientotLa(Passage passage) {
        SwingUtilities.invokeLater(() -> ecouteur.busBientotLa(passage));
    }

    @Override
    public void perturbation(String ligne, String message) {
        SwingUtilities.invokeLater(() -> ecouteur.perturbation(ligne, message));
    }
}
