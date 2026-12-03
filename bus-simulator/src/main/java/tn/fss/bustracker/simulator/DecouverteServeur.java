package tn.fss.bustracker.simulator;

import tn.fss.bustracker.common.config.TempsReel;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Trouve le serveur de positions sur le réseau local par broadcast UDP.
 */
public final class DecouverteServeur {

    private static final int DELAI_REPONSE_MS = 1500;

    private DecouverteServeur() {
    }

    /**
     * Envoie une demande de découverte en broadcast et attend une réponse.
     *
     * @return l'adresse UDP du serveur de positions, ou null si personne n'a répondu
     */
    public static InetSocketAddress chercher() {
        byte[] demande = TempsReel.DECOUVERTE_REQUETE.getBytes(StandardCharsets.UTF_8);
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.setBroadcast(true);
            socket.setSoTimeout(DELAI_REPONSE_MS);
            for (InetAddress cible : adressesDeDiffusion()) {
                try {
                    socket.send(new DatagramPacket(demande, demande.length, cible, TempsReel.UDP_DECOUVERTE));
                } catch (IOException e) {
                    // une interface peut refuser le broadcast : on essaie les autres
                }
            }
            byte[] buffer = new byte[256];
            DatagramPacket reponse = new DatagramPacket(buffer, buffer.length);
            socket.receive(reponse); // bloque au plus DELAI_REPONSE_MS
            String msg = new String(reponse.getData(), 0, reponse.getLength(), StandardCharsets.UTF_8).trim();
            String[] parties = msg.split(";");
            if (parties.length == 2 && TempsReel.DECOUVERTE_REPONSE.equals(parties[0])) {
                return new InetSocketAddress(reponse.getAddress(), Integer.parseInt(parties[1]));
            }
        } catch (SocketTimeoutException e) {
            return null; // aucun serveur n'a répondu à temps
        } catch (IOException | NumberFormatException e) {
            System.err.println("Découverte du serveur impossible : " + e.getMessage());
        }
        return null;
    }

    /** Adresse de broadcast générale, celles de chaque interface réseau, et la boucle locale. */
    private static Set<InetAddress> adressesDeDiffusion() throws IOException {
        Set<InetAddress> res = new LinkedHashSet<>();
        res.add(InetAddress.getByName("255.255.255.255"));
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces != null && interfaces.hasMoreElements()) {
                NetworkInterface ni = interfaces.nextElement();
                if (!ni.isUp() || ni.isLoopback()) {
                    continue;
                }
                for (InterfaceAddress ia : ni.getInterfaceAddresses()) {
                    if (ia.getBroadcast() != null) {
                        res.add(ia.getBroadcast());
                    }
                }
            }
        } catch (SocketException e) {
            // pas d'accès aux interfaces : on garde l'adresse générale
        }
        // sous Windows, un broadcast ne revient pas toujours sur la machine elle-même
        res.add(InetAddress.getLoopbackAddress());
        return res;
    }
}
