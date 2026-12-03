package tn.fss.bustracker.chat;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** Test de bout en bout : vrai serveur TCP (port libre) et vrais clients. */
public class ServeurChatTest {

    /** Écouteur qui transforme chaque événement en une ligne de texte. */
    private static final class Enregistreur implements ClientChat.Ecouteur {
        final BlockingQueue<String> evenements = new LinkedBlockingQueue<>();

        public void bienvenue(String p) { evenements.add("BIENVENUE " + p); }
        public void salonRejoint(String s) { evenements.add("SALON " + s); }
        public void message(String s, String h, String p, String t) { evenements.add("MSG " + s + " " + p + ": " + t); }
        public void systeme(String s, String h, String t) { evenements.add("SYS " + s + " " + t); }
        public void membres(String s, String[] p) { evenements.add("MEMBRES " + s + " " + String.join(",", p)); }
        public void erreur(String t) { evenements.add("ERREUR " + t); }
        public void deconnecte() { evenements.add("DECONNECTE"); }

        /** Attend un événement qui commence par le préfixe donné (les autres sont ignorés). */
        String attendre(String prefixe) throws InterruptedException {
            long fin = System.currentTimeMillis() + 3000;
            while (System.currentTimeMillis() < fin) {
                String e = evenements.poll(100, TimeUnit.MILLISECONDS);
                if (e != null && e.startsWith(prefixe)) {
                    return e;
                }
            }
            return null;
        }
    }

    private ServeurChat serveur;

    @Before
    public void demarrer() throws Exception {
        serveur = new ServeurChat(0);
        serveur.demarrer();
    }

    @After
    public void arreter() {
        serveur.close();
    }

    private ClientChat connecter(String pseudo, Enregistreur e) throws Exception {
        ClientChat c = new ClientChat("localhost", serveur.getPort(), e);
        c.choisirPseudo(pseudo);
        assertEquals("BIENVENUE " + pseudo, e.attendre("BIENVENUE"));
        return c;
    }

    @Test
    public void messageDiffuseAuxMembresDuSalonSeulement() throws Exception {
        Enregistreur ea = new Enregistreur();
        Enregistreur eb = new Enregistreur();
        Enregistreur ec = new Enregistreur();
        try (ClientChat a = connecter("amine", ea); ClientChat b = connecter("sarra", eb);
             ClientChat c = connecter("yassine", ec)) {
            a.rejoindre("L1");
            assertNotNull(ea.attendre("SALON L1"));
            b.rejoindre("L1");
            assertEquals("MEMBRES L1 amine,sarra", eb.attendre("MEMBRES L1"));
            c.rejoindre("L2");
            assertNotNull(ec.attendre("SALON L2"));

            b.envoyer("Le bus L1 est bondé à Gare Sfax");
            assertEquals("MSG L1 sarra: Le bus L1 est bondé à Gare Sfax", ea.attendre("MSG"));
            assertEquals("MSG L1 sarra: Le bus L1 est bondé à Gare Sfax", eb.attendre("MSG"));
            assertNull("yassine est dans L2", ec.attendre("MSG"));
        }
    }

    @Test
    public void pseudoUniqueEtCommandesProtegees() throws Exception {
        Enregistreur ea = new Enregistreur();
        Enregistreur eb = new Enregistreur();
        try (ClientChat a = connecter("amine", ea);
             ClientChat b = new ClientChat("localhost", serveur.getPort(), eb)) {
            b.envoyer("bonjour");
            assertTrue(eb.attendre("ERREUR").contains("pseudo"));
            b.choisirPseudo("AMINE");
            assertTrue(eb.attendre("ERREUR").contains("déjà utilisé"));
            b.rejoindre("L9");
            assertNotNull(eb.attendre("ERREUR"));
        }
    }

    @Test
    public void historiqueEnvoyeALArriveeEtDepartAnnonce() throws Exception {
        Enregistreur ea = new Enregistreur();
        try (ClientChat a = connecter("amine", ea)) {
            a.rejoindre("général");
            ea.attendre("SALON");
            a.envoyer("premier message");
            assertNotNull(ea.attendre("MSG"));

            Enregistreur eb = new Enregistreur();
            try (ClientChat b = connecter("sarra", eb)) {
                b.rejoindre("général");
                assertEquals("MSG général amine: premier message", eb.attendre("MSG"));
            }
            assertEquals("SYS général sarra a quitté le salon", ea.attendre("SYS général sarra a quitté"));
            assertEquals("MEMBRES général amine", ea.attendre("MEMBRES"));
        }
    }

    @Test
    public void messageSystemeDansLeSalonDUneLigne() throws Exception {
        Enregistreur ea = new Enregistreur();
        try (ClientChat a = connecter("amine", ea)) {
            a.rejoindre("L3");
            ea.attendre("SALON");
            serveur.diffuserSysteme("L3", "⚠ Ligne L3 : le bus BUS05 est immobile");
            assertEquals("SYS L3 ⚠ Ligne L3 : le bus BUS05 est immobile", ea.attendre("SYS L3 ⚠"));
            List<String> salons = Protocole.SALONS;
            assertTrue(salons.contains("L3"));
        }
    }

    @Test
    public void lectureDuProtocole() {
        Protocole.Commande c = Protocole.lire("msg  bonjour | à tous ");
        assertEquals("MSG", c.nom);
        assertEquals("bonjour | à tous", c.argument);
        assertEquals(3, Protocole.champs("L1|10:00|texte avec | dedans", 3).length);
        assertEquals("a b", Protocole.nettoyer("a\nb"));
        assertTrue(Protocole.pseudoValide("Asma_G"));
        assertTrue(!Protocole.pseudoValide("a|b"));
    }
}
