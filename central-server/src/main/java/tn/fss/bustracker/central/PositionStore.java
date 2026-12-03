package tn.fss.bustracker.central;

import tn.fss.bustracker.common.model.Position;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Dernière position connue de chaque bus.
 * Thread-safe : alimenté par le flux JMS (ou le générateur de démo)
 * et lu en parallèle par les appels RMI.
 */
public class PositionStore {

    /** Un bus est considéré hors ligne s'il n'a rien envoyé depuis 30 s. */
    public static final long DELAI_HORS_LIGNE_S = 30;

    private final Map<String, Position> positions = new ConcurrentHashMap<>();

    public void mettreAJour(Position p) {
        positions.merge(p.getIdBus(), p,
                (ancienne, nouvelle) -> nouvelle.getTimestamp() >= ancienne.getTimestamp() ? nouvelle : ancienne);
    }

    public Position get(String idBus) {
        return positions.get(idBus);
    }

    public Collection<Position> toutes() {
        return positions.values();
    }

    /** Positions d'une ligne ("*" ou null = toutes), triées par identifiant de bus. */
    public List<Position> parLigne(String ligne) {
        List<Position> res = new ArrayList<>();
        for (Position p : positions.values()) {
            if (ligne == null || "*".equals(ligne) || p.getLigne().equalsIgnoreCase(ligne)) {
                res.add(p);
            }
        }
        res.sort(Comparator.comparing(Position::getIdBus));
        return res;
    }

    public boolean estHorsLigne(Position p) {
        return System.currentTimeMillis() / 1000 - p.getTimestamp() > DELAI_HORS_LIGNE_S;
    }

    /** Positions récentes uniquement (bus en service). */
    public List<Position> actives(String ligne) {
        List<Position> res = parLigne(ligne);
        res.removeIf(this::estHorsLigne);
        return res;
    }
}
