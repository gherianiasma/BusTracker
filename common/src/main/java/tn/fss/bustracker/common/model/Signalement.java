package tn.fss.bustracker.common.model;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Signalement d'un étudiant, envoyé sur queue.signalements.
 */
public class Signalement implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String id;
    private final String auteur;
    private final String ligne;
    private final String arret;
    private final TypeSignalement type;
    private final String message;
    private final LocalDateTime date;

    public Signalement(String auteur, String ligne, String arret, TypeSignalement type, String message) {
        this.id = UUID.randomUUID().toString().substring(0, 8);
        this.auteur = (auteur == null || auteur.isBlank()) ? "anonyme" : auteur;
        this.ligne = ligne;
        this.arret = arret;
        this.type = type;
        this.message = message == null ? "" : message;
        this.date = LocalDateTime.now();
    }

    public String getId() { return id; }
    public String getAuteur() { return auteur; }
    public String getLigne() { return ligne; }
    public String getArret() { return arret; }
    public TypeSignalement getType() { return type; }
    public String getMessage() { return message; }
    public LocalDateTime getDate() { return date; }

    @Override
    public String toString() {
        return "[" + type + "] " + ligne + " / " + arret + " par " + auteur
                + (message.isEmpty() ? "" : " : " + message);
    }
}
