package tn.fss.bustracker.app;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

/**
 * Un serveur du système lancé dans son propre processus Java (même classpath que l'application).
 * Chaque serveur garde ainsi son isolation (ports, ORB, broker...) comme en production,
 * tout en étant piloté depuis l'interface unique.
 */
public class ServiceProcessus {

    public enum Etat { ARRETE, DEMARRAGE, ACTIF, ERREUR }

    private static final String[] OUVERTURES = {
            "java.io", "java.lang", "java.lang.reflect", "java.util", "sun.nio.ch"
    };

    private final String nom;
    private final String description;
    private final String classePrincipale;
    private final List<String> arguments;
    /** port TCP qui prouve que le service est prêt (-1 : pas de port à tester) */
    private final int portPret;

    /** texte du journal qui prouve que le service est prêt (pour un service sans port fixe) */
    private volatile String textePret;
    private volatile boolean textePretVu;
    private volatile Process processus;
    private volatile boolean arretDemande;
    private final StringBuilder journal = new StringBuilder();
    private Consumer<String> ecouteurJournal = l -> { };

    public ServiceProcessus(String nom, String description, String classePrincipale, int portPret, String... arguments) {
        this.nom = nom;
        this.description = description;
        this.classePrincipale = classePrincipale;
        this.portPret = portPret;
        this.arguments = Arrays.asList(arguments);
    }

    public String getNom() { return nom; }
    public String getDescription() { return description; }
    public int getPortPret() { return portPret; }

    public ServiceProcessus pretQuandJournalContient(String texte) {
        this.textePret = texte;
        return this;
    }

    public void setEcouteurJournal(Consumer<String> ecouteur) {
        this.ecouteurJournal = ecouteur;
    }

    public synchronized String getJournal() {
        return journal.toString();
    }

    public synchronized void demarrer() throws IOException {
        if (estVivant()) {
            return;
        }
        arretDemande = false;
        textePretVu = false;
        String java = executableJava();
        List<String> cmd = new ArrayList<>();
        cmd.add(java);
        cmd.add("-Dfile.encoding=UTF-8");
        // l'ORB GlassFish utilise la réflexion sur java.base : nécessaire depuis le JDK 17
        for (String paquet : OUVERTURES) {
            cmd.add("--add-opens");
            cmd.add("java.base/" + paquet + "=ALL-UNNAMED");
        }
        cmd.add("-cp");
        cmd.add(System.getProperty("java.class.path"));
        cmd.add(classePrincipale);
        cmd.addAll(arguments);
        ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
        processus = pb.start();
        ajouterLigne("▶ démarrage de " + nom);
        Thread lecteur = new Thread(this::lireSortie, "journal-" + nom);
        lecteur.setDaemon(true);
        lecteur.start();
    }

    private void lireSortie() {
        Process p = processus;
        try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
            String ligne;
            while ((ligne = r.readLine()) != null) {
                // les journaux INFO d'ActiveMQ sont très bavards : on ne garde que l'essentiel
                if (!ligne.contains(" INFO org.apache") && !ligne.startsWith("SLF4J")) {
                    ajouterLigne(ligne);
                }
            }
        } catch (IOException ignored) {
            // processus terminé
        }
        if (!arretDemande) {
            ajouterLigne("■ " + nom + " s'est arrêté (code " + codeSortie(p) + ")");
        }
    }

    private static String codeSortie(Process p) {
        try {
            return String.valueOf(p.waitFor());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "?";
        }
    }

    private void ajouterLigne(String ligne) {
        if (textePret != null && ligne.contains(textePret)) {
            textePretVu = true;
        }
        synchronized (this) {
            journal.append(ligne).append('\n');
            if (journal.length() > 200_000) {
                journal.delete(0, journal.length() - 150_000);
            }
        }
        ecouteurJournal.accept(ligne);
    }

    public void arreter() {
        Process p = processus;
        if (p == null) {
            return;
        }
        arretDemande = true;
        p.descendants().forEach(ProcessHandle::destroy);
        p.destroy();
        ajouterLigne("■ " + nom + " arrêté");
    }

    public boolean estVivant() {
        Process p = processus;
        return p != null && p.isAlive();
    }

    /** Le service est prêt si son processus vit et, le cas échéant, si son port répond. */
    public boolean estPret() {
        if (!estVivant()) {
            return false;
        }
        if (portPret >= 0) {
            return portOuvert(portPret);
        }
        return textePret == null || textePretVu;
    }

    public Etat getEtat() {
        if (processus == null || (!estVivant() && arretDemande)) {
            return Etat.ARRETE;
        }
        if (!estVivant()) {
            return Etat.ERREUR;
        }
        return estPret() ? Etat.ACTIF : Etat.DEMARRAGE;
    }

    private static volatile String executable;

    /**
     * Java utilisé pour les serveurs. L'ORB GlassFish ne fonctionne plus à partir du JDK 22 :
     * si l'application tourne sur un JDK trop récent, on cherche un JDK 17 installé
     * (variable JAVA17_HOME, puis les dossiers d'installation habituels).
     */
    static String executableJava() {
        if (executable == null) {
            executable = chercherJava();
        }
        return executable;
    }

    /** Java de remplacement utilisé pour les serveurs, ou null si c'est celui de l'application. */
    static String javaDeRemplacement() {
        String exe = executableJava();
        String courant = binJava(new File(System.getProperty("java.home")));
        return exe.equals(courant) ? null : exe;
    }

    private static String chercherJava() {
        File courant = new File(System.getProperty("java.home"));
        if (Runtime.version().feature() < 22) {
            return binJava(courant);
        }
        List<File> candidats = new ArrayList<>();
        String env = System.getenv("JAVA17_HOME");
        if (env != null) {
            candidats.add(new File(env));
        }
        String home = System.getProperty("user.home");
        for (String racine : new String[] {
                "C:\\Program Files\\Eclipse Adoptium", "C:\\Program Files\\Java", "C:\\Program Files\\Microsoft",
                "C:\\Program Files\\Zulu", "C:\\Program Files\\Amazon Corretto", home + File.separator + ".jdks",
                "/usr/lib/jvm", "/Library/Java/JavaVirtualMachines"}) {
            File[] dossiers = new File(racine).listFiles(File::isDirectory);
            if (dossiers == null) {
                continue;
            }
            Arrays.sort(dossiers);
            for (File d : dossiers) {
                String n = d.getName().toLowerCase();
                if (n.matches(".*\\D17([.\\-_+].*)?")) { // jdk-17.0.x, temurin-17, zulu17...
                    candidats.add(d);
                    candidats.add(new File(d, "Contents/Home")); // macOS
                }
            }
        }
        for (File d : candidats) {
            File exe = new File(binJava(d) + (File.separatorChar == '\\' ? ".exe" : ""));
            if (exe.isFile()) {
                return binJava(d);
            }
        }
        return binJava(courant); // pas de JDK 17 trouvé : le planning CORBA échouera (alerte affichée)
    }

    private static String binJava(File home) {
        return home.getPath() + File.separator + "bin" + File.separator + "java";
    }

    public static boolean portOuvert(int port) {
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress("localhost", port), 300);
            return true;
        } catch (IOException e) {
            return false;
        }
    }
}
