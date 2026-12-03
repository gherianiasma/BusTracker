package tn.fss.bustracker.positions;

import tn.fss.bustracker.common.model.Ligne;
import tn.fss.bustracker.common.model.Position;

/**
 * Ce que le serveur sait d'un bus : sa dernière position et son état de santé.
 * Objet immuable : chaque mise à jour crée un nouvel objet, ce qui permet de le lire
 * depuis plusieurs threads sans synchronisation.
 */
public final class SuiviBus {

    /** Statut d'un bus vu par le serveur. */
    public enum Statut {
        NORMAL("Normal"),
        IMMOBILE("Immobile"),
        HORS_LIGNE("Hors ligne");

        private final String libelle;

        Statut(String libelle) {
            this.libelle = libelle;
        }

        @Override
        public String toString() { return libelle; }
    }

    /** En dessous de ce déplacement (unités de carte), on considère que le bus n'a pas bougé. */
    private static final double SEUIL_MOUVEMENT = 1.0;

    private final Position position;
    private final long derniereReception;
    private final long dernierMouvement;
    private final Statut statut;
    private final long nbPositions;

    private SuiviBus(Position position, long derniereReception, long dernierMouvement,
                     Statut statut, long nbPositions) {
        this.position = position;
        this.derniereReception = derniereReception;
        this.dernierMouvement = dernierMouvement;
        this.statut = statut;
        this.nbPositions = nbPositions;
    }

    /** Premier message reçu d'un bus. */
    public static SuiviBus premier(Position p, long maintenant) {
        return new SuiviBus(p, maintenant, maintenant, Statut.NORMAL, 1);
    }

    /** Nouvelle position reçue pour ce bus. */
    public SuiviBus avecPosition(Position p, long maintenant) {
        double d = Ligne.distance(position.getX(), position.getY(), p.getX(), p.getY());
        long mouvement = d > SEUIL_MOUVEMENT ? maintenant : dernierMouvement;
        return new SuiviBus(p, maintenant, mouvement, statut, nbPositions + 1);
    }

    public SuiviBus avecStatut(Statut nouveau) {
        return new SuiviBus(position, derniereReception, dernierMouvement, nouveau, nbPositions);
    }

    public Position getPosition() { return position; }
    public long getDerniereReception() { return derniereReception; }
    public long getDernierMouvement() { return dernierMouvement; }
    public Statut getStatut() { return statut; }
    public long getNbPositions() { return nbPositions; }
    public String getIdBus() { return position.getIdBus(); }
}
