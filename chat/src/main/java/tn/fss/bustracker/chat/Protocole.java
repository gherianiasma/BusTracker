package tn.fss.bustracker.chat;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Protocole texte du chat : une commande par ligne (UTF-8), de la forme "COMMANDE argument".
 *
 * <pre>
 * client -&gt; serveur              serveur -&gt; client
 *   PSEUDO nom                     BIENVENUE nom
 *   REJOINDRE salon                SALON salon                      (salon rejoint)
 *   MSG texte                      MSG salon|HH:mm|pseudo|texte
 *   QUITTER                        SYSTEME salon|HH:mm|texte        (arrivées, perturbations...)
 *                                  MEMBRES salon|nom1,nom2,...
 *                                  ERREUR texte
 * </pre>
 *
 * Les champs sont séparés par « | » ; un « | » dans un pseudo est interdit, dans un texte
 * il n'y a pas d'ambiguïté car le texte est toujours le dernier champ.
 */
public final class Protocole {

    public static final String PSEUDO = "PSEUDO";
    public static final String REJOINDRE = "REJOINDRE";
    public static final String MSG = "MSG";
    public static final String QUITTER = "QUITTER";

    public static final String BIENVENUE = "BIENVENUE";
    public static final String SALON = "SALON";
    public static final String SYSTEME = "SYSTEME";
    public static final String MEMBRES = "MEMBRES";
    public static final String ERREUR = "ERREUR";

    /** Salons disponibles : un général et un par ligne de bus. */
    public static final List<String> SALONS = Collections.unmodifiableList(
            Arrays.asList("général", "L1", "L2", "L3"));
    public static final String SALON_PAR_DEFAUT = "général";

    public static final int LONGUEUR_MAX_MESSAGE = 500;
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    private Protocole() {
    }

    /** Commande et argument d'une ligne reçue. */
    public static final class Commande {
        public final String nom;
        public final String argument;

        Commande(String nom, String argument) {
            this.nom = nom;
            this.argument = argument;
        }
    }

    public static Commande lire(String ligne) {
        String l = ligne.trim();
        int esp = l.indexOf(' ');
        if (esp < 0) {
            return new Commande(l.toUpperCase(), "");
        }
        return new Commande(l.substring(0, esp).toUpperCase(), l.substring(esp + 1).trim());
    }

    /** Découpe les champs d'un argument (le dernier champ peut contenir des « | »). */
    public static String[] champs(String argument, int nombre) {
        return argument.split(java.util.regex.Pattern.quote("|"), nombre);
    }

    public static boolean pseudoValide(String pseudo) {
        if (pseudo.length() < 2 || pseudo.length() > 20) {
            return false;
        }
        for (char c : pseudo.toCharArray()) {
            if (!Character.isLetterOrDigit(c) && c != '_' && c != '.' && c != '-') {
                return false;
            }
        }
        return true;
    }

    public static String heure() {
        return LocalTime.now().format(HH_MM);
    }

    /** Retire les retours à la ligne (une commande = une ligne) et limite la longueur. */
    public static String nettoyer(String texte) {
        String t = texte.replace('\r', ' ').replace('\n', ' ').trim();
        return t.length() > LONGUEUR_MAX_MESSAGE ? t.substring(0, LONGUEUR_MAX_MESSAGE) : t;
    }
}
