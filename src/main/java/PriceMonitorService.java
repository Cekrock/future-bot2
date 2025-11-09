import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class PriceMonitorService {
    private static final Logger logger = LoggerFactory.getLogger(PriceMonitorService.class);

    private final BinanceService binanceService;
    private final TelegramBotService telegramService;
    private ScheduledExecutorService scheduler;
    private TrackingConfig config;
    private final Map<String, Long> lastAlertTime;
    private static final long ALERT_COOLDOWN_MS = 60000; // 1 минута между алертами для одного символа

    public PriceMonitorService(BinanceService binanceService, TelegramBotService telegramService) {
        this.binanceService = binanceService;
        this.telegramService = telegramService;
        this.config = new TrackingConfig();
        this.lastAlertTime = new HashMap<>();
        this.scheduler = Executors.newSingleThreadScheduledExecutor();
    }

    public void startMonitoring() {
        // Если scheduler уже завершен, создаем новый
        if (scheduler.isShutdown()) {
            this.scheduler = Executors.newSingleThreadScheduledExecutor();
            logger.info("🔄 Создан новый планировщик для мониторинга");
        }

        logger.info("🚀 Starting price monitoring with timeframe: {} seconds", config.getTimeframeSeconds());
        logger.info("📊 Config - Min volume: ${}, Threshold: {}%, Timeframe: {}s",
                config.getMinDailyVolume(), config.getPriceChangePercentThreshold(),
                config.getTimeframeSeconds());

        scheduler.scheduleAtFixedRate(this::checkPriceChanges, 0, config.getTimeframeSeconds(), TimeUnit.SECONDS);
    }

    public void stopMonitoring() {
        logger.info("🛑 Stopping monitoring...");
        if (scheduler != null && !scheduler.isShutdown()) {
            scheduler.shutdown();
            try {
                if (!scheduler.awaitTermination(3, TimeUnit.SECONDS)) {
                    scheduler.shutdownNow();
                }
            } catch (InterruptedException e) {
                scheduler.shutdownNow();
                Thread.currentThread().interrupt();
            }
            logger.info("✅ Monitoring stopped successfully");
        }
    }

    public void restartMonitoring() {
        logger.info("🔄 Restarting monitoring...");
        stopMonitoring();
        startMonitoring();
    }

    private void checkPriceChanges() {
        if (!config.isEnabled()) {
            logger.debug("Monitoring is disabled, skipping check");
            return;
        }

        try {
            logger.debug("🔍 Checking for price changes...");
            Map<String, PriceData> allData = binanceService.getAllSymbolsData();

            if (allData.isEmpty()) {
                logger.warn("⚠️ No data received from Binance");
                return;
            }

            logger.debug("📈 Processed {} symbols", allData.size());
            List<String> alerts = new ArrayList<>();
            int meetsCriteriaCount = 0;

            for (Map.Entry<String, PriceData> entry : allData.entrySet()) {
                PriceData data = entry.getValue();

                // Проверяем фильтры
                if (meetsCriteria(data)) {
                    meetsCriteriaCount++;
                    String alert = generateAlert(data);
                    alerts.add(alert);

                    // Обновляем время последнего алерта
                    lastAlertTime.put(data.getSymbol(), System.currentTimeMillis());
                }
            }

            logger.debug("✅ {} symbols meet criteria, {} alerts generated", meetsCriteriaCount, alerts.size());

            // Отправляем алерты
            if (!alerts.isEmpty()) {
                logger.info("📤 Sending {} alerts to Telegram", alerts.size());
                telegramService.sendAlerts(alerts);
            }

        } catch (Exception e) {
            logger.error("❌ Error during price monitoring", e);
            telegramService.sendAlert("❌ Ошибка при мониторинге цен: " + e.getMessage());
        }
    }

    private boolean meetsCriteria(PriceData data) {
        // Проверка объема
        if (data.getDailyVolume() < config.getMinDailyVolume()) {
            return false;
        }

        // Проверка символа (если заданы конкретные символы)
        if (!config.getSymbols().isEmpty() && !config.getSymbols().contains(data.getSymbol())) {
            return false;
        }

        // Проверка изменения цены
        double absChange = Math.abs(data.getPriceChangePercent());
        if (absChange < config.getPriceChangePercentThreshold()) {
            return false;
        }

        // Проверка кулдауна алертов
        Long lastAlert = lastAlertTime.get(data.getSymbol());
        if (lastAlert != null && (System.currentTimeMillis() - lastAlert) < ALERT_COOLDOWN_MS) {
            return false;
        }

        return true;
    }

    private String generateAlert(PriceData data) {
        String direction = data.getPriceChangePercent() >= 0 ? "🟢 РОСТ" : "🔴 ПАДЕНИЕ";
        String emoji = data.getPriceChangePercent() >= 0 ? "📈" : "📉";

        // Округляем объем до целых миллионов
        double volumeInMillions = data.getDailyVolume() / 1_000_000;
        String volumeText;

        if (volumeInMillions >= 1000) {
            // Если объем больше 1000 миллионов, показываем в миллиардах
            double volumeInBillions = volumeInMillions / 1000;
            volumeText = String.format("%.1fB", volumeInBillions);
        } else {
            volumeText = String.format("%.0fM", volumeInMillions);
        }
        String symbol = data.getSymbol();


        // Создаем ссылки для TradingView
        String tradingViewLink = createTradingViewLink(symbol);
        String binanceLink = String.format("https://www.binance.com/ru/futures/%s", symbol);

        return String.format(
                "%s %s\n" +
                        "💠 <b>Символ:</b> <a href=\"%s\">%s</a>\n" +
                        "Изменение: %.2f%%\n" +
                        "Цена: $%.4f\n" +
                        "Объем 24h: $%s\n" +
                        "Время: %s",
                emoji, direction,
                tradingViewLink, symbol,  // Вставляем ссылку и символ
                data.getPriceChangePercent(),
                data.getCurrentPrice(),
                volumeText,
                new Date(data.getTimestamp())
        );




    }



    // Добавленные методы для доступа к конфигурации
    public TrackingConfig getConfig() {
        return config;
    }

    public void updateConfig(TrackingConfig newConfig) {
        this.config = newConfig;
        logger.info("⚙️ Config updated: volume=${}, threshold={}%, timeframe={}s",
                newConfig.getMinDailyVolume(), newConfig.getPriceChangePercentThreshold(),
                newConfig.getTimeframeSeconds());
    }

    public TelegramBotService getTelegramService() {
        return telegramService;
    }

    public BinanceService getBinanceService() {
        return binanceService;
    }


    private String createTradingViewLink(String symbol) {
        // Для фьючерсов Binance используем суффикс .P
        return String.format("https://www.tradingview.com/chart/?symbol=BINANCE:%s.P", symbol);


}}