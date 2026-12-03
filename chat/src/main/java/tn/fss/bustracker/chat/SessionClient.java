package tn.fss.bustracker.chat;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * Dialogue avec un client connecté, exécuté dans un thread du pool du serveur.
 *
 * <p>La lecture n'est faite que par ce thread ; l'écriture peut venir de n'importe quel
 * thread (diffusion d'un message par un autre client) : {@link #envoyer} est synchronisée
 * pour que deux lignes ne se mélangent pas.</p>
 */
class SessionClient implements Runnable {

    private final Socket socket;
    private final ServeurChat serveur;
    private PrintWriter sortie;
    private volatile String pseudo;
    private volatile String salon;

    SessionClient(Socket socket, ServeurChat serveur) {
        this.socket = socket;
        this.serveur = serveur;
    }

    @Override
    public void run() {
        try (Socket s = socket;
             BufferedReader entree = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8))) {
            synchronized (this) {
                sortie = new PrintWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8), true);
            }
            String ligne;
            while ((ligne = entree.readLine()) != null) {
                if (!traiter(Protocole.lire(ligne))) {
                    break;
                }
            }
        } catch (IOException e) {
            // client parti brutalement : rien à faire de plus que le nettoyage ci-dessous
        } finally {
            serveur.deconnecter(this);
        }
    }

    /** @return false si le client demande à quitter */
    private boolean traiter(Protocole.Commande c) {
        switch (c.nom) {
            case Protocole.PSEUDO:
                choisirPseudo(c.argument);
                return true;
            case Protocole.REJOINDRE:
                if (exigerPseudo()) {
                    rejoindre(c.argument);
                }
                return true;
            case Protocole.MSG:
                if (exigerPseudo()) {
                    String texte = Protocole.nettoyer(c.argument);
                    if (salon == null) {
                        envoyer(Protocole.ERREUR + " rejoignez d'abord un salon");
                    } else if (!texte.isEmpty()) {
                        serveur.diffuserMessage(salon, pseudo, texte);
                    }
                }
                return true;
            case Protocole.QUITTER:
                return false;
            default:
                envoyer(Protocole.ERREUR + " commande inconnue : " + c.nom);
                return true;
        }
    }

    private void choisirPseudo(String demande) {
        if (pseudo != null) {
            envoyer(Protocole.ERREUR + " pseudo déjà choisi : " + pseudo);
        } else if (!Protocole.pseudoValide(demande)) {
            envoyer(Protocole.ERREUR + " pseudo invalide (2 à 20 lettres, chiffres, . _ -)");
        } else if (!serveur.reserverPseudo(demande, this)) {
            envoyer(Protocole.ERREUR + " pseudo déjà utilisé : " + demande);
        } else {
            pseudo = demande;
            envoyer(Protocole.BIENVENUE + " " + pseudo);
        }
    }

    private void rejoindre(String nouveau) {
        if (!Protocole.SALONS.contains(nouveau)) {
            envoyer(Protocole.ERREUR + " salon inconnu : " + nouveau);
            return;
        }
        if (nouveau.equals(salon)) {
            return;
        }
        serveur.sortir(salon, this);
        salon = nouveau;
        envoyer(Protocole.SALON + " " + nouveau);
        serveur.entrer(nouveau, this);
    }

    private boolean exigerPseudo() {
        if (pseudo == null) {
            envoyer(Protocole.ERREUR + " choisissez d'abord un pseudo (PSEUDO nom)");
            return false;
        }
        return true;
    }

    synchronized void envoyer(String ligne) {
        if (sortie != null) {
            sortie.println(ligne);
        }
    }

    void fermer() {
        try {
            socket.close();
        } catch (IOException ignore) {
            // déjà fermée
        }
    }

    String getPseudo() { return pseudo; }
    String getSalon() { return salon; }
}
