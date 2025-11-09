import java.util.HashSet;
import java.util.Set;

public class TrackingConfig {
    private double minDailyVolume;
    private double priceChangePercentThreshold;
    private int timeframeSeconds;
    private boolean enabled;
    private Set<String> symbols;

    public TrackingConfig() {
        this.minDailyVolume = 1000000;
        this.priceChangePercentThreshold = 0.5;
        this.timeframeSeconds = 10;
        this.enabled = true;
        this.symbols = new HashSet<>();
    }

    // Getters and setters
    public double getMinDailyVolume() { return minDailyVolume; }
    public void setMinDailyVolume(double minDailyVolume) { this.minDailyVolume = minDailyVolume; }

    public double getPriceChangePercentThreshold() { return priceChangePercentThreshold; }
    public void setPriceChangePercentThreshold(double priceChangePercentThreshold) { this.priceChangePercentThreshold = priceChangePercentThreshold; }

    public int getTimeframeSeconds() { return timeframeSeconds; }
    public void setTimeframeSeconds(int timeframeSeconds) { this.timeframeSeconds = timeframeSeconds; }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }

    public Set<String> getSymbols() { return symbols; }
    public void setSymbols(Set<String> symbols) { this.symbols = symbols; }
}