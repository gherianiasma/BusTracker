package tn.fss.bustracker.app;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Font;
import java.awt.GridBagLayout;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * Page de l'application qui accueille une interface existante (client étudiant, chauffeur, admin...).
 * L'interface n'est créée qu'à la première ouverture, une fois les serveurs démarrés,
 * pour qu'elle se connecte directement au lieu d'afficher des erreurs.
 */
public class PageIntegree extends JPanel {

    private final String titre;
    private final Supplier<JComponent> fabrique;
    private final BooleanSupplier systemePret;
    private final Runnable demarrerSysteme;
    private JComponent contenu;

    public PageIntegree(String titre, String explication, Supplier<JComponent> fabrique,
                        BooleanSupplier systemePret, Runnable demarrerSysteme) {
        super(new BorderLayout());
        this.titre = titre;
        this.fabrique = fabrique;
        this.systemePret = systemePret;
        this.demarrerSysteme = demarrerSysteme;
        add(attente(explication), BorderLayout.CENTER);
    }

    /** Appelé quand l'utilisateur ouvre la page. */
    public void afficher() {
        if (contenu == null && systemePret.getAsBoolean()) {
            construire();
        }
    }

    /** Oublie l'interface (après un arrêt du système) : elle sera recréée à la prochaine ouverture. */
    public void reinitialiser(String explication) {
        contenu = null;
        removeAll();
        add(attente(explication), BorderLayout.CENTER);
        revalidate();
        repaint();
    }

    private void construire() {
        removeAll();
        try {
            contenu = fabrique.get();
            add(contenu, BorderLayout.CENTER);
        } catch (RuntimeException e) {
            add(attente("Impossible d'ouvrir « " + titre + " » : " + e.getMessage()), BorderLayout.CENTER);
        }
        revalidate();
        repaint();
    }

    private JPanel attente(String explication) {
        JPanel centre = new JPanel(new GridBagLayout());
        JPanel boite = new JPanel();
        boite.setLayout(new BoxLayout(boite, BoxLayout.Y_AXIS));
        boite.setOpaque(false);

        JLabel t = new JLabel(titre, SwingConstants.CENTER);
        t.setFont(t.getFont().deriveFont(Font.BOLD, 22f));
        t.setAlignmentX(Component.CENTER_ALIGNMENT);
        JLabel e = new JLabel("<html><div style='text-align:center;width:420px'>" + explication + "</div></html>");
        e.setForeground(new Color(0x5F6B7A));
        e.setAlignmentX(Component.CENTER_ALIGNMENT);
        e.setBorder(BorderFactory.createEmptyBorder(10, 0, 18, 0));

        JButton demarrer = new JButton("▶  Démarrer le système");
        demarrer.putClientProperty("JButton.buttonType", "roundRect");
        demarrer.setAlignmentX(Component.CENTER_ALIGNMENT);
        demarrer.addActionListener(ev -> demarrerSysteme.run());
        JButton ouvrir = new JButton("Ouvrir quand même");
        ouvrir.setAlignmentX(Component.CENTER_ALIGNMENT);
        ouvrir.addActionListener(ev -> construire());

        boite.add(t);
        boite.add(e);
        boite.add(demarrer);
        boite.add(Box.createVerticalStrut(8));
        boite.add(ouvrir);
        centre.add(boite);
        return centre;
    }

    /**
     * Récupère le contenu d'une fenêtre existante pour l'afficher dans une page.
     * La fenêtre d'origine n'est jamais affichée ; ses écouteurs et sa logique restent actifs.
     */
    public static JComponent contenuDe(JFrame fenetre) {
        Container c = fenetre.getContentPane();
        fenetre.setContentPane(new JPanel());
        return (JComponent) c;
    }
}
