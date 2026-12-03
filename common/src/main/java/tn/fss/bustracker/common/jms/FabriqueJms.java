package tn.fss.bustracker.common.jms;

import org.apache.activemq.ActiveMQConnectionFactory;
import tn.fss.bustracker.common.config.Ports;

import java.util.Arrays;

/**
 * Crée la ConnectionFactory ActiveMQ utilisée par les modules temps réel.
 *
 * <p>Depuis ActiveMQ 5.12.2, un ObjectMessage n'est désérialisé que si sa classe
 * appartient à un package déclaré "de confiance" : on autorise ici les modèles du projet.</p>
 */
public final class FabriqueJms {

    private FabriqueJms() {
    }

    public static ActiveMQConnectionFactory connectionFactory() {
        ActiveMQConnectionFactory f = new ActiveMQConnectionFactory(Ports.brokerUrl());
        f.setTrustedPackages(Arrays.asList(
                "tn.fss.bustracker.common.model", "java.lang", "java.util", "java.time"));
        return f;
    }
}
