package tn.fss.bustracker.positions;

import tn.fss.bustracker.common.config.Ports;
import tn.fss.bustracker.common.config.TempsReel;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;

/**
 * Répond aux demandes de découverte envoyées en broadcast UDP par les bus.
 *
 * <p>Un bus qui ne connaît pas l'adresse du serveur envoie « BUSTRACKER_DISCOVER » à
 * tout le réseau local ; le serveur lui répond directement « BUSTRACKER_SERVER;5000 ».
 * Le bus déduit l'adresse du serveur de l'expéditeur de la réponse.</p>
 */
public class ReponseDecouverte extends Thread {

    private volatile DatagramSocket socket;

    public ReponseDecouverte() {
        super("reponse-decouverte");
        setDaemon(true);
    }

    public void ouvrir() throws SocketException {
        socket = new DatagramSocket(TempsReel.UDP_DECOUVERTE);
        Journal.info("Découverte : écoute des broadcasts UDP sur le port " + TempsReel.UDP_DECOUVERTE);
    }

    @Override
    public void run() {
        byte[] buffer = new byte[256];
        byte[] reponse = (TempsReel.DECOUVERTE_REPONSE + ";" + Ports.UDP_POSITIONS)
                .getBytes(StandardCharsets.UTF_8);
        while (socket != null && !socket.isClosed()) {
            DatagramPacket demande = new DatagramPacket(buffer, buffer.length);
            try {
                socket.receive(demande);
                String msg = new String(demande.getData(), 0, demande.getLength(), StandardCharsets.UTF_8).trim();
                if (TempsReel.DECOUVERTE_REQUETE.equals(msg)) {
                    // réponse envoyée à l'adresse et au port d'où vient la demande
                    socket.send(new DatagramPacket(reponse, reponse.length,
                            demande.getAddress(), demande.getPort()));
                    Journal.info("Découverte : réponse envoyée à " + demande.getAddress().getHostAddress());
                }
            } catch (IOException e) {
                if (!socket.isClosed()) {
                    Journal.erreur("découverte UDP", e);
                }
            }
        }
    }

    public void arreter() {
        DatagramSocket s = socket;
        if (s != null) {
            s.close();
        }
    }
}
