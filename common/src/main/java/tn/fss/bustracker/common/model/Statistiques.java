package tn.fss.bustracker.common.model;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Instantané des statistiques du réseau, pour le tableau de bord admin.
 */
public class Statistiques implements Serializable {

    private static final long serialVersionUID = 1L;

    private final LocalDateTime date = LocalDateTime.now();
    private int busActifs;
    private int busHorsLigne;
    private int passagersTotal;
    private int alertesActives;
    private int signalements;
    private final Map<String, Integer> busParLigne = new LinkedHashMap<>();
    private final Map<TypeIncident, Integer> incidentsParType = new EnumMap<>(TypeIncident.class);

    public LocalDateTime getDate() { return date; }
    public int getBusActifs() { return busActifs; }
    public void setBusActifs(int busActifs) { this.busActifs = busActifs; }
    public int getBusHorsLigne() { return busHorsLigne; }
    public void setBusHorsLigne(int busHorsLigne) { this.busHorsLigne = busHorsLigne; }
    public int getPassagersTotal() { return passagersTotal; }
    public void setPassagersTotal(int passagersTotal) { this.passagersTotal = passagersTotal; }
    public int getAlertesActives() { return alertesActives; }
    public void setAlertesActives(int alertesActives) { this.alertesActives = alertesActives; }
    public int getSignalements() { return signalements; }
    public void setSignalements(int signalements) { this.signalements = signalements; }
    public Map<String, Integer> getBusParLigne() { return busParLigne; }
    public Map<TypeIncident, Integer> getIncidentsParType() { return incidentsParType; }

    public int getTotalIncidents() {
        return incidentsParType.values().stream().mapToInt(Integer::intValue).sum();
    }

    @Override
    public String toString() {
        return "Stats[bus=" + busActifs + ", horsLigne=" + busHorsLigne + ", passagers=" + passagersTotal
                + ", incidents=" + getTotalIncidents() + ", signalements=" + signalements + "]";
    }
}
