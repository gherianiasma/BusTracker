package tn.fss.bustracker.positions;

import tn.fss.bustracker.common.model.Position;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;

/**
 * Dernière position connue de chaque bus.
 *
 * <p>Écrit par le thread de réception UDP, lu par l'interface et par la surveillance :
 * on utilise une ConcurrentHashMap et des mises à jour atomiques (compute).</p>
 */
public class RegistrePositions {

    private final ConcurrentHashMap<String, SuiviBus> bus = new ConcurrentHashMap<>();

    /** Enregistre une position reçue et renvoie le nouvel état du bus. */
    public SuiviBus enregistrer(Position p) {
        long maintenant = System.currentTimeMillis();
        return bus.compute(p.getIdBus(), (id, ancien) ->
                ancien == null ? SuiviBus.premier(p, maintenant) : ancien.avecPosition(p, maintenant));
    }

    /** Applique une modification atomique à l'état d'un bus (ex. : changement de statut). */
    public SuiviBus modifier(String idBus, UnaryOperator<SuiviBus> modification) {
        return bus.computeIfPresent(idBus, (id, ancien) -> modification.apply(ancien));
    }

    public SuiviBus get(String idBus) {
        return bus.get(idBus);
    }

    /** Photo de tous les bus, triée par identifiant. */
    public List<SuiviBus> instantane() {
        List<SuiviBus> res = new ArrayList<>(bus.values());
        res.sort(Comparator.comparing(SuiviBus::getIdBus));
        return res;
    }

    public int taille() {
        return bus.size();
    }
}
