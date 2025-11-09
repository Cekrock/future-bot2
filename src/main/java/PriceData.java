public class PriceData {
    private String symbol;
    private double currentPrice;
    private double previousPrice;
    private double dailyVolume;
    private long timestamp;
    private double priceChangePercent;

    public PriceData(String symbol, double currentPrice, double previousPrice, double dailyVolume, long timestamp) {
        this.symbol = symbol;
        this.currentPrice = currentPrice;
        this.previousPrice = previousPrice;
        this.dailyVolume = dailyVolume;
        this.timestamp = timestamp;
        this.priceChangePercent = previousPrice != 0 ?
                ((currentPrice - previousPrice) / previousPrice) * 100 : 0;
    }

    // Getters
    public String getSymbol() { return symbol; }
    public double getCurrentPrice() { return currentPrice; }
    public double getPreviousPrice() { return previousPrice; }
    public double getDailyVolume() { return dailyVolume; }
    public long getTimestamp() { return timestamp; }
    public double getPriceChangePercent() { return priceChangePercent; }
}