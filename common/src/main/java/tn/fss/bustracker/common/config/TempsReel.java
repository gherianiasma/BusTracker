package tn.fss.bustracker.common.config;

/**
 * Paramètres de la partie temps réel (UDP, positions, détection des bus en anomalie).
 * Les ports principaux sont dans {@link Ports}.
 */
public final class TempsReel {

    /** Port UDP sur lequel le serveur de positions répond aux demandes de découverte (broadcast). */
    public static final int UDP_DECOUVERTE = 5001;
    /** Message envoyé en broadcast par un bus qui cherche le serveur. */
    public static final String DECOUVERTE_REQUETE = "BUSTRACKER_DISCOVER";
    /** Préfixe de la réponse du serveur : BUSTRACKER_SERVER;5000 */
    public static final String DECOUVERTE_REPONSE = "BUSTRACKER_SERVER";

    /** Période d'envoi des positions par chaque bus. */
    public static final long INTERVALLE_POSITION_MS = 2000;
    /** Durée de vie d'une position dans le broker : périmée, elle ne sert plus à rien. */
    public static final long TTL_POSITION_MS = 10_000;
    /** Un bus qui n'envoie plus rien depuis ce délai est considéré hors ligne. */
    public static final long DELAI_HORS_LIGNE_MS = 30_000;
    /** Un bus qui ne bouge plus depuis ce délai est signalé immobile. */
    public static final long DELAI_IMMOBILE_MS = 20_000;
    /** Taille maximale d'un datagramme de position. */
    public static final int TAILLE_DATAGRAMME = 512;

    private TempsReel() {
    }
}
