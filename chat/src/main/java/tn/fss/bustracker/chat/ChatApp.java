package tn.fss.bustracker.chat;

import tn.fss.bustracker.common.config.Ports;

import javax.jms.JMSException;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.io.IOException;

/**
 * Point d'entrée du chat.
 *
 * <pre>
 * java -jar chat.jar serveur [--port 6000] [--sans-jms]    serveur de chat
 * java -jar chat.jar [hote] [--port 6000]                  client (par défaut localhost)
 * </pre>
 */
public final class ChatApp {

    private ChatApp() {
    }

    public static void main(String[] args) throws IOException {
        boolean serveur = false;
        boolean jms = true;
        int port = Ports.TCP_CHAT;
        String hote = "localhost";
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "serveur":
                    serveur = true;
                    break;
                case "--sans-jms":
                    jms = false;
                    break;
                case "--port":
                    port = Integer.parseInt(args[++i]);
                    break;
                default:
                    hote = args[i];
            }
        }
        if (serveur) {
            lancerServeur(port, jms);
        } else {
            lancerClient(hote, port);
        }
    }

    private static void lancerServeur(int port, boolean jms) throws IOException {
        ServeurChat s = new ServeurChat(port);
        PontPerturbations pont = null;
        if (jms) {
            try {
                pont = new PontPerturbations(s);
                System.out.println("Perturbations JMS relayées dans les salons des lignes");
            } catch (JMSException e) {
                System.out.println("Broker JMS injoignable : chat sans les perturbations (" + e.getMessage() + ")");
            }
        }
        final PontPerturbations p = pont;
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            if (p != null) {
                p.close();
            }
            s.close();
        }));
        s.servir();
    }

    private static void lancerClient(String hote, int port) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
                // look & feel par défaut
            }
            ChatFrame f = new ChatFrame(hote, port);
            f.setVisible(true);
            f.connecter();
        });
    }
}
