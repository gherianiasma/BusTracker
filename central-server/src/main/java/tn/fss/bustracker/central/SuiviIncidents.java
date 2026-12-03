package tn.fss.bustracker.central;

import tn.fss.bustracker.common.model.Incident;
import tn.fss.bustracker.common.model.TypeIncident;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Compteurs et historique récent des incidents traités (pour les statistiques).
 * Méthodes synchronisées : écrit par le thread JMS, lu par les threads RMI.
 */
public class SuiviIncidents {

    private static final int TAILLE_HISTORIQUE = 50;

    private final Map<TypeIncident, Integer> parType = new EnumMap<>(TypeIncident.class);
    private final Deque<Incident> recents = new ArrayDeque<>();
    private int signalements;

    public synchronized void ajouter(Incident i) {
        parType.merge(i.getType(), 1, Integer::sum);
        recents.addFirst(i);
        if (recents.size() > TAILLE_HISTORIQUE) {
            recents.removeLast();
        }
    }

    public synchronized void ajouterSignalement() {
        signalements++;
    }

    public synchronized Map<TypeIncident, Integer> parType() {
        return new EnumMap<>(parType);
    }

    public synchronized List<Incident> recents() {
        return new ArrayList<>(recents);
    }

    public synchronized int signalements() {
        return signalements;
    }
}
