package tn.fss.bustracker.positions;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Journal des événements du serveur, affiché dans la console et dans l'interface.
 */
public final class Journal {

    private static final DateTimeFormatter HEURE = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final List<Consumer<String>> ABONNES = new CopyOnWriteArrayList<>();

    private Journal() {
    }

    public static void abonner(Consumer<String> abonne) {
        ABONNES.add(abonne);
    }

    public static void info(String message) {
        String ligne = LocalTime.now().format(HEURE) + "  " + message;
        System.out.println(ligne);
        for (Consumer<String> a : ABONNES) {
            a.accept(ligne);
        }
    }

    public static void erreur(String message, Throwable t) {
        info("ERREUR " + message + (t == null ? "" : " : " + t.getMessage()));
    }
}
