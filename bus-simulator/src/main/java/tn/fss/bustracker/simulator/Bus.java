package tn.fss.bustracker.simulator;

import tn.fss.bustracker.common.config.TempsReel;
import tn.fss.bustracker.common.model.Ligne;
import tn.fss.bustracker.common.model.Position;
import tn.fss.bustracker.common.model.Reseau;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.util.Random;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Un bus simulé : il suit sa ligne arrêt après arrêt, du premier au dernier (terminus), puis repart du début, et envoie sa position en UDP
 * toutes les {@link TempsReel#INTERVALLE_POSITION_MS} ms.
 *
 * <p>Chaque bus est exécuté par son propre thread. Son état est lu par l'interface
 * graphique (autre thread) : les accès sont donc synchronisés.</p>
 */
public class Bus implements Runnable {

    /** États pilotables depuis l'interface du simulateur (pour tester les pannes). */
    public enum Etat {
        EN_SERVICE("En service"),
        IMMOBILISE("Immobilisé"),
        COUPE("Coupé (n'émet plus)");

        private final String libelle;

        Etat(String libelle) {
            this.libelle = libelle;
        }

        @Override
        public String toString() { return libelle; }
    }

    private static final int TICKS_A_L_ARRET = 2;
    private static final double VITESSE_MIN = 25;
    private static final double VITESSE_MAX = 45;

    private final String id;
    private final Ligne ligne;
    /** adresse du serveur de positions, partagée par tous les bus (mise à jour par la découverte) */
    private final AtomicReference<InetSocketAddress> serveur;
    private final Random random;

    private volatile boolean actif = true;
    private volatile Etat etat = Etat.EN_SERVICE;

    // --- état de la simulation, protégé par "this" ---
    private double s;
    private double vitesse;
    private int passagers;
    private int prochainArret;
    private int ticksRestantsALArret;
    private long datagrammesEnvoyes;

    public Bus(String id, Ligne ligne, double abscisseDepart, AtomicReference<InetSocketAddress> serveur, long graine) {
        this.id = id;
        this.ligne = ligne;
        this.serveur = serveur;
        this.random = new Random(graine);
        // la ligne est parcourue du premier au dernier arrêt : 0 <= s < longueur
        this.s = Math.max(0, Math.min(ligne.getLongueur() - 1e-6, abscisseDepart));
        this.prochainArret = ligne.segment(s) + 1;
        this.vitesse = VITESSE_MIN + random.nextDouble() * (VITESSE_MAX - VITESSE_MIN);
        this.passagers = 5 + random.nextInt(25);
    }

    @Override
    public void run() {
        double dt = TempsReel.INTERVALLE_POSITION_MS / 1000.0;
        try (DatagramSocket socket = new DatagramSocket()) {
            while (actif) {
                avancer(dt);
                if (etat != Etat.COUPE) {
                    envoyer(socket);
                }
                Thread.sleep(TempsReel.INTERVALLE_POSITION_MS);
            }
        } catch (SocketException e) {
            System.err.println("[" + id + "] impossible de créer la socket UDP : " + e.getMessage());
        } catch (InterruptedException e) {
            // arrêt demandé : on rétablit le drapeau d'interruption et on sort
            Thread.currentThread().interrupt();
        }
    }

    /** Fait avancer le bus de dt secondes le long de sa ligne. */
    synchronized void avancer(double dt) {
        if (etat == Etat.IMMOBILISE) {
            vitesse = 0;
            return;
        }
        if (ticksRestantsALArret > 0) {
            ticksRestantsALArret--;
            vitesse = 0;
            return;
        }
        // la vitesse varie un peu à chaque pas, comme dans la circulation
        if (vitesse < VITESSE_MIN) {
            vitesse = VITESSE_MIN;
        }
        vitesse = Math.max(VITESSE_MIN, Math.min(VITESSE_MAX, vitesse + (random.nextDouble() - 0.5) * 8));

        if (prochainArret == 0) {
            // après l'arrêt au terminus, le bus repart du premier arrêt de la ligne
            s = 0;
            arriverALArret();
            return;
        }
        double pas = Reseau.unitesParSeconde(vitesse) * dt;
        double cible = ligne.abscisseArret(prochainArret);
        if (cible - s <= pas) {
            s = cible;
            arriverALArret();
        } else {
            s += pas;
        }
    }

    /** Le bus s'arrête : des passagers descendent et montent. */
    private void arriverALArret() {
        boolean depart = prochainArret == 0;
        boolean terminus = prochainArret == ligne.getArrets().size() - 1;
        // au terminus tout le monde descend ; au départ, beaucoup de montées
        int descentes = terminus ? passagers : passagers == 0 ? 0 : random.nextInt(passagers / 2 + 1);
        int montees = terminus ? 0 : random.nextInt(depart ? 30 : 15);
        passagers = Math.min(Reseau.CAPACITE_BUS, Math.max(0, passagers - descentes + montees));
        ticksRestantsALArret = TICKS_A_L_ARRET;
        vitesse = 0;
        prochainArret = (prochainArret + 1) % ligne.getArrets().size();
    }

    private void envoyer(DatagramSocket socket) {
        InetSocketAddress dest = serveur.get();
        if (dest == null) {
            return; // serveur pas encore découvert
        }
        byte[] data = position().toDatagram().getBytes(StandardCharsets.UTF_8);
        try {
            socket.send(new DatagramPacket(data, data.length, dest));
            synchronized (this) {
                datagrammesEnvoyes++;
            }
        } catch (IOException e) {
            // UDP : pas de connexion, on retente simplement au prochain tick
            System.err.println("[" + id + "] envoi UDP impossible : " + e.getMessage());
        }
    }

    /** Position actuelle du bus (photo cohérente de son état). */
    public synchronized Position position() {
        double[] p = ligne.point(s);
        return new Position(id, ligne.getCode(), p[0], p[1], vitesse, passagers,
                System.currentTimeMillis() / 1000);
    }

    public synchronized String getProchainArret() {
        return ligne.getArrets().get(prochainArret).getNom();
    }

    public synchronized long getDatagrammesEnvoyes() {
        return datagrammesEnvoyes;
    }

    public String getId() { return id; }
    public Ligne getLigne() { return ligne; }
    public Etat getEtat() { return etat; }

    public void setEtat(Etat etat) {
        this.etat = etat;
    }

    /** Demande l'arrêt du thread du bus. */
    public void arreter() {
        actif = false;
    }
}
