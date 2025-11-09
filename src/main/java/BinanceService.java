import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class BinanceService {
    private static final Logger logger = LoggerFactory.getLogger(BinanceService.class);

    private static final String BASE_URL = "https://fapi.binance.com";
    private static final String TICKER_URL = BASE_URL + "/fapi/v1/ticker/24hr";

    private final OkHttpClient httpClient;
    private final Map<String, PriceData> previousPrices;

    public BinanceService() {
        this.httpClient = new OkHttpClient();
        this.previousPrices = new ConcurrentHashMap<>();
    }

    public Map<String, PriceData> getAllSymbolsData() {
        Map<String, PriceData> result = new HashMap<>();

        try {
            logger.debug("Fetching data from Binance...");
            Request request = new Request.Builder()
                    .url(TICKER_URL)
                    .build();

            try (Response response = httpClient.newCall(request).execute()) {
                if (response.isSuccessful() && response.body() != null) {
                    String responseBody = response.body().string();
                    logger.debug("Received response from Binance, length: {}", responseBody.length());
                    parseTickerData(responseBody, result);
                    logger.info("Successfully parsed {} symbols", result.size());
                } else {
                    logger.error("Binance API error: {}", response.code());
                }
            }
        } catch (Exception e) {
            logger.error("Error fetching data from Binance", e);
        }

        return result;
    }

    private void parseTickerData(String json, Map<String, PriceData> result) {
        // Простой парсинг JSON массива
        String[] items = json.split("\\},\\{");
        logger.debug("Found {} items in response", items.length);

        int parsedCount = 0;
        for (String item : items) {
            try {
                // Очищаем строку от лишних символов
                item = item.replace("[{", "").replace("}]", "").replace("{", "").replace("}", "");

                String symbol = extractValue(item, "symbol");
                if (symbol == null) continue;

                String lastPriceStr = extractValue(item, "lastPrice");
                String volumeStr = extractValue(item, "volume");

                if (lastPriceStr == null || volumeStr == null) continue;

                double currentPrice = Double.parseDouble(lastPriceStr);
                double volume = Double.parseDouble(volumeStr);

                PriceData previousData = previousPrices.get(symbol);
                double previousPrice = previousData != null ? previousData.getCurrentPrice() : currentPrice;

                PriceData priceData = new PriceData(symbol, currentPrice, previousPrice, volume, System.currentTimeMillis());
                result.put(symbol, priceData);

                previousPrices.put(symbol, new PriceData(symbol, currentPrice, currentPrice, volume, System.currentTimeMillis()));
                parsedCount++;

            } catch (Exception e) {
                logger.warn("Error parsing ticker data for item: {}", item.substring(0, Math.min(50, item.length())));
            }
        }
        logger.debug("Successfully parsed {} items", parsedCount);
    }

    private String extractValue(String json, String key) {
        Pattern pattern = Pattern.compile("\"" + key + "\":\"?([^\",}]+)\"?,?");
        Matcher matcher = pattern.matcher(json);
        if (matcher.find()) {
            return matcher.group(1).replace("\"", "");
        }
        return null;
    }
}