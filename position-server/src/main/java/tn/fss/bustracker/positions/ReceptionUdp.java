package tn.fss.bustracker.positions;

import tn.fss.bustracker.common.config.TempsReel;
import tn.fss.bustracker.common.model.Position;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Thread qui reçoit les datagrammes UDP des bus, les décode en {@link Position},
 * les enregistre puis les transmet aux abonnés (publication JMS...).
 */
public class ReceptionUdp extends Thread {

    private final int port;
    private final RegistrePositions registre;
    private final List<Consumer<Position>> suites = new CopyOnWriteArrayList<>();
    private final AtomicLong recus = new AtomicLong();
    private final AtomicLong invalides = new AtomicLong();
    private volatile DatagramSocket socket;

    public ReceptionUdp(int port, RegistrePositions registre) {
        super("reception-udp-" + port);
        this.port = port;
        this.registre = registre;
    }

    /** Ajoute un traitement appliqué à chaque position valide reçue. */
    public void ajouterSuite(Consumer<Position> suite) {
        suites.add(suite);
    }

    /** Ouvre la socket UDP (appelé avant start() pour signaler tout de suite un port déjà pris). */
    public void ouvrir() throws SocketException {
        socket = new DatagramSocket(port);
        Journal.info("Réception des positions en UDP sur le port " + port);
    }

    @Override
    public void run() {
        byte[] buffer = new byte[TempsReel.TAILLE_DATAGRAMME];
        while (!isInterrupted() && socket != null && !socket.isClosed()) {
            DatagramPacket paquet = new DatagramPacket(buffer, buffer.length);
            try {
                socket.receive(paquet); // bloquant jusqu'à l'arrivée d'un datagramme
            } catch (IOException e) {
                if (!socket.isClosed()) {
                    Journal.erreur("réception UDP", e);
                }
                continue;
            }
            String donnees = new String(paquet.getData(), 0, paquet.getLength(), StandardCharsets.UTF_8);
            traiter(donnees, paquet);
        }
    }

    private void traiter(String donnees, DatagramPacket paquet) {
        Position p;
        try {
            p = Position.fromDatagram(donnees);
        } catch (IllegalArgumentException e) {
            invalides.incrementAndGet();
            Journal.info("Datagramme ignoré (format invalide) de "
                    + paquet.getAddress().getHostAddress() + " : " + donnees);
            return;
        }
        recus.incrementAndGet();
        SuiviBus etat = registre.enregistrer(p);
        if (etat.getNbPositions() == 1) {
            Journal.info("Nouveau bus détecté : " + p.getIdBus() + " (ligne " + p.getLigne()
                    + ") depuis " + paquet.getAddress().getHostAddress());
        }
        for (Consumer<Position> suite : suites) {
            try {
                suite.accept(p);
            } catch (RuntimeException e) {
                Journal.erreur("traitement de la position de " + p.getIdBus(), e);
            }
        }
    }

    public long getRecus() { return recus.get(); }
    public long getInvalides() { return invalides.get(); }

    /** Ferme la socket, ce qui débloque receive() et termine le thread. */
    public void arreter() {
        interrupt();
        DatagramSocket s = socket;
        if (s != null) {
            s.close();
        }
    }
}
