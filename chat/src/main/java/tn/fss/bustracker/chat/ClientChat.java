package tn.fss.bustracker.chat;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * Partie réseau du client de chat : une socket TCP, un thread de lecture qui transmet
 * chaque ligne reçue à l'{@link Ecouteur}, et des méthodes d'envoi.
 */
public class ClientChat implements AutoCloseable {

    /** Événements reçus du serveur (appelés dans le thread de lecture). */
    public interface Ecouteur {
        void bienvenue(String pseudo);

        void salonRejoint(String salon);

        void message(String salon, String heure, String pseudo, String texte);

        void systeme(String salon, String heure, String texte);

        void membres(String salon, String[] pseudos);

        void erreur(String texte);

        void deconnecte();
    }

    private static final int DELAI_CONNEXION_MS = 3000;

    private final Socket socket = new Socket();
    private final PrintWriter sortie;
    private final BufferedReader entree;
    private final Ecouteur ecouteur;

    public ClientChat(String hote, int port, Ecouteur ecouteur) throws IOException {
        this.ecouteur = ecouteur;
        socket.connect(new InetSocketAddress(hote, port), DELAI_CONNEXION_MS);
        sortie = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
        entree = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        Thread lecteur = new Thread(this::lire, "chat-lecture");
        lecteur.setDaemon(true);
        lecteur.start();
    }

    private void lire() {
        try {
            String ligne;
            while ((ligne = entree.readLine()) != null) {
                distribuer(Protocole.lire(ligne));
            }
        } catch (IOException e) {
            // connexion coupée
        } finally {
            ecouteur.deconnecte();
        }
    }

    private void distribuer(Protocole.Commande c) {
        String[] f;
        switch (c.nom) {
            case Protocole.BIENVENUE:
                ecouteur.bienvenue(c.argument);
                break;
            case Protocole.SALON:
                ecouteur.salonRejoint(c.argument);
                break;
            case Protocole.MSG:
                f = Protocole.champs(c.argument, 4);
                if (f.length == 4) {
                    ecouteur.message(f[0], f[1], f[2], f[3]);
                }
                break;
            case Protocole.SYSTEME:
                f = Protocole.champs(c.argument, 3);
                if (f.length == 3) {
                    ecouteur.systeme(f[0], f[1], f[2]);
                }
                break;
            case Protocole.MEMBRES:
                f = Protocole.champs(c.argument, 2);
                ecouteur.membres(f[0], f.length < 2 || f[1].isEmpty() ? new String[0] : f[1].split(","));
                break;
            case Protocole.ERREUR:
                ecouteur.erreur(c.argument);
                break;
            default:
                // commande inconnue : ignorée (compatibilité avec une version plus récente du serveur)
        }
    }

    public void choisirPseudo(String pseudo) {
        sortie.println(Protocole.PSEUDO + " " + pseudo);
    }

    public void rejoindre(String salon) {
        sortie.println(Protocole.REJOINDRE + " " + salon);
    }

    public void envoyer(String texte) {
        sortie.println(Protocole.MSG + " " + Protocole.nettoyer(texte));
    }

    @Override
    public void close() {
        sortie.println(Protocole.QUITTER);
        try {
            socket.close();
        } catch (IOException ignore) {
            // déjà fermée
        }
    }
}
