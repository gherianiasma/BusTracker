package tn.fss.bustracker.chat;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.JTextPane;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.text.BadLocationException;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * Fenêtre du client de chat : salons à gauche, conversation au centre, membres à droite.
 * Les événements réseau arrivent dans le thread de lecture et sont repassés à l'EDT.
 */
public class ChatFrame extends JFrame implements ClientChat.Ecouteur {

    private final String hote;
    private final int port;
    private ClientChat client;
    private String pseudo;

    private final JList<String> listeSalons = new JList<>(Protocole.SALONS.toArray(new String[0]));
    private final DefaultListModel<String> membres = new DefaultListModel<>();
    private final Map<String, StyledDocument> conversations = new HashMap<>();
    private final JTextPane zone = new JTextPane();
    private final JTextField saisie = new JTextField();
    private final JLabel statut = new JLabel(" ");
    private String salonCourant;

    public ChatFrame(String hote, int port) {
        super("BusTracker FSS - Chat");
        this.hote = hote;
        this.port = port;

        listeSalons.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        listeSalons.setFont(listeSalons.getFont().deriveFont(Font.BOLD, 14f));
        listeSalons.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && client != null && listeSalons.getSelectedValue() != null) {
                client.rejoindre(listeSalons.getSelectedValue());
            }
        });
        JScrollPane gauche = new JScrollPane(listeSalons);
        gauche.setBorder(BorderFactory.createTitledBorder("Salons"));
        gauche.setPreferredSize(new Dimension(140, 100));

        zone.setEditable(false);
        JScrollPane centre = new JScrollPane(zone);

        JList<String> listeMembres = new JList<>(membres);
        JScrollPane droite = new JScrollPane(listeMembres);
        droite.setBorder(BorderFactory.createTitledBorder("Connectés"));
        droite.setPreferredSize(new Dimension(150, 100));

        JButton envoyer = new JButton("Envoyer");
        envoyer.addActionListener(e -> envoyer());
        saisie.addActionListener(e -> envoyer());
        JPanel bas = new JPanel(new BorderLayout(6, 0));
        bas.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        bas.add(saisie, BorderLayout.CENTER);
        bas.add(envoyer, BorderLayout.EAST);
        JPanel sud = new JPanel(new GridLayout(2, 1));
        sud.add(bas);
        statut.setBorder(BorderFactory.createEmptyBorder(0, 8, 4, 8));
        sud.add(statut);

        JPanel racine = new JPanel(new BorderLayout());
        racine.add(gauche, BorderLayout.WEST);
        racine.add(centre, BorderLayout.CENTER);
        racine.add(droite, BorderLayout.EAST);
        racine.add(sud, BorderLayout.SOUTH);
        setContentPane(racine);
        setSize(860, 560);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (client != null) {
                    client.close();
                }
            }
        });
        activerSaisie(false);
    }

    /** Connexion au serveur puis demande du pseudo. */
    public void connecter() {
        try {
            client = new ClientChat(hote, port, this);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "Serveur de chat injoignable (" + hote + ":" + port + ")\n"
                    + e.getMessage(), "Connexion impossible", JOptionPane.ERROR_MESSAGE);
            statut.setText("Non connecté");
            return;
        }
        statut.setText("Connecté à " + hote + ":" + port);
        demanderPseudo(null);
    }

    private void demanderPseudo(String probleme) {
        String message = (probleme != null ? probleme + "\n" : "") + "Votre pseudo :";
        String p = JOptionPane.showInputDialog(this, message, System.getProperty("user.name"));
        if (p == null) {
            client.close();
            if (!isVisible()) {
                // fenêtre intégrée dans l'application unique : on ne ferme pas toute l'application
                statut.setText("Non connecté");
                return;
            }
            dispose();
            System.exit(0);
        }
        client.choisirPseudo(p.trim());
    }

    private void envoyer() {
        String t = saisie.getText().trim();
        if (!t.isEmpty() && client != null) {
            client.envoyer(t);
            saisie.setText("");
        }
    }

    private void activerSaisie(boolean actif) {
        saisie.setEnabled(actif);
        listeSalons.setEnabled(pseudo != null);
        if (actif) {
            saisie.requestFocusInWindow();
        }
    }

    // ------------------------------------------------------------- événements réseau

    @Override
    public void bienvenue(String p) {
        SwingUtilities.invokeLater(() -> {
            pseudo = p;
            setTitle("BusTracker FSS - Chat (" + p + ")");
            listeSalons.setEnabled(true);
            listeSalons.setSelectedValue(Protocole.SALON_PAR_DEFAUT, true); // déclenche REJOINDRE
        });
    }

    @Override
    public void salonRejoint(String salon) {
        SwingUtilities.invokeLater(() -> {
            salonCourant = salon;
            StyledDocument doc = conversations.computeIfAbsent(salon, s -> {
                JTextPane neuf = new JTextPane();
                return neuf.getStyledDocument();
            });
            try {
                doc.remove(0, doc.getLength()); // le serveur renvoie l'historique du salon
            } catch (BadLocationException ignore) {
                // document vide
            }
            zone.setStyledDocument(doc);
            membres.clear();
            statut.setText("Salon « " + salon + " » — " + hote + ":" + port);
            activerSaisie(true);
        });
    }

    @Override
    public void message(String salon, String heure, String auteur, String texte) {
        SwingUtilities.invokeLater(() -> {
            boolean moi = auteur.equalsIgnoreCase(pseudo);
            ajouter(salon, heure + "  ", Color.GRAY, false);
            ajouter(salon, auteur + " : ", moi ? new Color(0x1565C0) : new Color(0x2E7D32), true);
            ajouter(salon, texte + "\n", Color.BLACK, false);
        });
    }

    @Override
    public void systeme(String salon, String heure, String texte) {
        SwingUtilities.invokeLater(() -> ajouter(salon, heure + "  " + texte + "\n",
                texte.startsWith("⚠") ? new Color(0xC62828) : Color.GRAY, texte.startsWith("⚠")));
    }

    @Override
    public void membres(String salon, String[] pseudos) {
        SwingUtilities.invokeLater(() -> {
            if (salon.equals(salonCourant)) {
                membres.clear();
                for (String p : pseudos) {
                    membres.addElement(p);
                }
            }
        });
    }

    @Override
    public void erreur(String texte) {
        SwingUtilities.invokeLater(() -> {
            if (pseudo == null) {
                demanderPseudo(texte); // pseudo refusé : on redemande
            } else {
                statut.setText("Erreur : " + texte);
            }
        });
    }

    @Override
    public void deconnecte() {
        SwingUtilities.invokeLater(() -> {
            activerSaisie(false);
            listeSalons.setEnabled(false);
            statut.setText("Déconnecté du serveur");
        });
    }

    private void ajouter(String salon, String texte, Color couleur, boolean gras) {
        StyledDocument doc = conversations.get(salon);
        if (doc == null) {
            return;
        }
        SimpleAttributeSet a = new SimpleAttributeSet();
        StyleConstants.setForeground(a, couleur);
        StyleConstants.setBold(a, gras);
        try {
            doc.insertString(doc.getLength(), texte, a);
        } catch (BadLocationException ignore) {
            // position toujours valide (fin du document)
        }
        if (salon.equals(salonCourant)) {
            zone.setCaretPosition(doc.getLength());
        }
    }
}
