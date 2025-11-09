import org.telegram.telegrambots.meta.TelegramBotsApi;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.updatesreceivers.DefaultBotSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Scanner;
import java.util.Properties;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;

import java.util.Map;

public class BinanceFuturesTrackerBot {
    private static final Logger logger = LoggerFactory.getLogger(BinanceFuturesTrackerBot.class);
    private static final String CONFIG_FILE = "bot_config.properties";

    public static void main(String[] args) {
        try {
            // Загрузка конфигурации
            Properties config = loadConfig();

            // Получение токена и username из конфигурации
            String botToken = config.getProperty("bot.token");
            String botUsername = config.getProperty("bot.username");

            // Если конфигурация отсутствует, запрашиваем у пользователя
            if (botToken == null || botToken.equals("YOUR_BOT_TOKEN") ||
                    botUsername == null || botUsername.equals("YOUR_BOT_USERNAME")) {
                System.out.println("=== Настройка Telegram бота ===");
                config = setupBotConfig(config);
                botToken = config.getProperty("bot.token");
                botUsername = config.getProperty("bot.username");
            }

            // Проверка валидности конфигурации
            if (botToken == null || botToken.isEmpty() || botUsername == null || botUsername.isEmpty()) {
                System.err.println("Ошибка: Токен и username бота должны быть настроены!");
                return;
            }

            logger.info("Запуск бота с username: {}", botUsername);

            // Инициализация сервисов
            BinanceService binanceService = new BinanceService();
            TelegramBotService telegramService = new TelegramBotService(botToken, botUsername);
            PriceMonitorService monitorService = new PriceMonitorService(binanceService, telegramService);

            // Регистрация Telegram бота
            TelegramBotsApi botsApi = new TelegramBotsApi(DefaultBotSession.class);
            botsApi.registerBot(telegramService);

            // Запуск мониторинга
            monitorService.startMonitoring();

            logger.info("Binance Futures Tracker Bot успешно запущен!");
            telegramService.sendAlert("🚀 Бот запущен и начал мониторинг фьючерсов Binance!");

            // Консольный интерфейс для управления настройками
            startConsoleInterface(monitorService, config);

        } catch (TelegramApiException e) {
            logger.error("Ошибка при запуске бота", e);
        } catch (Exception e) {
            logger.error("Критическая ошибка", e);
        }
    }

    private static Properties loadConfig() {
        Properties config = new Properties();
        try {
            config.load(new FileInputStream(CONFIG_FILE));
            logger.info("Конфигурация загружена из файла: {}", CONFIG_FILE);
        } catch (IOException e) {
            logger.info("Файл конфигурации не найден, создается новый...");
            // Создаем конфигурацию по умолчанию
            config.setProperty("bot.token", "YOUR_BOT_TOKEN");
            config.setProperty("bot.username", "YOUR_BOT_USERNAME");
            saveConfig(config);
        }
        return config;
    }

    private static void saveConfig(Properties config) {
        try {
            config.store(new FileOutputStream(CONFIG_FILE), "Binance Futures Tracker Bot Configuration");
            logger.info("Конфигурация сохранена в файл: {}", CONFIG_FILE);
        } catch (IOException e) {
            logger.error("Ошибка при сохранении конфигурации", e);
        }
    }

    private static Properties setupBotConfig(Properties config) {
        Scanner scanner = new Scanner(System.in);

        System.out.println("Для работы бота необходимо настроить Telegram бота:");
        System.out.println("1. Откройте Telegram и найдите @BotFather");
        System.out.println("2. Создайте нового бота с помощью команды /newbot");
        System.out.println("3. Скопируйте полученный токен и введите ниже\n");

        System.out.print("Введите токен бота: ");
        String token = scanner.nextLine().trim();

        System.out.print("Введите username бота (без @): ");
        String username = scanner.nextLine().trim();

        config.setProperty("bot.token", token);
        config.setProperty("bot.username", username);
        saveConfig(config);

        System.out.println("Конфигурация сохранена! Бот будет запущен...");
        return config;
    }

    private static void startConsoleInterface(PriceMonitorService monitorService, Properties config) {
        Scanner scanner = new Scanner(System.in);

        while (true) {
            System.out.println("\n=== Binance Futures Tracker ===");
            System.out.println("1. Показать текущие настройки");
            System.out.println("2. Изменить минимальный объем");
            System.out.println("3. Изменить порог изменения цены");
            System.out.println("4. Изменить интервал проверки");
            System.out.println("5. Включить/выключить мониторинг");
            System.out.println("6. Добавить символ для отслеживания");
            System.out.println("7. Перенастроить Telegram бота");
            System.out.println("8. Статус бота");
            System.out.println("9. Тест Binance API");
            System.out.println("10. Тест Telegram");
            System.out.println("11. Выход");
            System.out.print("Выберите опцию: ");

            try {
                int choice = scanner.nextInt();
                scanner.nextLine(); // consume newline

                TrackingConfig trackingConfig = monitorService.getConfig();

                switch (choice) {
                    case 1:
                        displayCurrentSettings(trackingConfig);
                        break;
                    case 2:
                        System.out.print("Введите минимальный объем (USD): ");
                        double volume = scanner.nextDouble();
                        trackingConfig.setMinDailyVolume(volume);
                        monitorService.updateConfig(trackingConfig);
                        System.out.println("Минимальный объем обновлен!");
                        break;
                    case 3:
                        System.out.print("Введите порог изменения цены (%): ");
                        double threshold = scanner.nextDouble();
                        trackingConfig.setPriceChangePercentThreshold(threshold);
                        monitorService.updateConfig(trackingConfig);
                        System.out.println("Порог изменения цены обновлен!");
                        break;
                    case 4:
                        System.out.print("Введите интервал проверки (секунды, 1-300): ");
                        int timeframe = scanner.nextInt();
                        if (timeframe >= 1 && timeframe <= 300) {
                            trackingConfig.setTimeframeSeconds(timeframe);
                            monitorService.updateConfig(trackingConfig);
                            // Перезапускаем мониторинг с новым интервалом
                            monitorService.stopMonitoring();
                            monitorService.startMonitoring();
                            System.out.println("Интервал проверки обновлен!");
                        } else {
                            System.out.println("Интервал должен быть от 1 до 300 секунд!");
                        }
                        break;
                    case 5:
                        trackingConfig.setEnabled(!trackingConfig.isEnabled());
                        monitorService.updateConfig(trackingConfig);
                        System.out.println("Мониторинг " + (trackingConfig.isEnabled() ? "включен" : "выключен"));
                        break;
                    case 6:
                        System.out.print("Введите символ для отслеживания (например: BTCUSDT): ");
                        String symbol = scanner.nextLine().toUpperCase();
                        trackingConfig.getSymbols().add(symbol);
                        monitorService.updateConfig(trackingConfig);
                        System.out.println("Символ " + symbol + " добавлен для отслеживания!");
                        break;
                    case 7:
                        reconfigureBot(config, monitorService);
                        break;
                    case 8:
                        displayBotStatus(monitorService, config);
                        break;
                    case 9:
                        testBinanceAPI(monitorService);
                        break;
                    case 10:
                        testTelegram(monitorService);
                        break;
                    case 11:
                        System.out.println("Завершение работы...");
                        monitorService.stopMonitoring();
                        scanner.close();
                        return;
                    default:
                        System.out.println("Неверный выбор!");
                }
            } catch (Exception e) {
                System.out.println("Ошибка ввода: " + e.getMessage());
                scanner.nextLine(); // clear invalid input
            }
        }
    }

    private static void displayCurrentSettings(TrackingConfig config) {
        System.out.println("\n=== Текущие настройки ===");
        System.out.println("Минимальный объем: " + config.getMinDailyVolume() + " USD");
        System.out.println("Порог изменения цены: " + config.getPriceChangePercentThreshold() + "%");
        System.out.println("Интервал проверки: " + config.getTimeframeSeconds() + " секунд");
        System.out.println("Статус мониторинга: " + (config.isEnabled() ? "ВКЛ" : "ВЫКЛ"));
        System.out.println("Отслеживаемые символы: " +
                (config.getSymbols().isEmpty() ? "ВСЕ" : String.join(", ", config.getSymbols())));
    }

    private static void displayBotStatus(PriceMonitorService monitorService, Properties config) {
        System.out.println("\n=== Статус бота ===");
        System.out.println("Telegram бот: " + config.getProperty("bot.username"));
        System.out.println("Активных чатов: " + monitorService.getTelegramService().getChatIds().size());
        System.out.println("Время работы: " + getUptime());
    }

    private static void reconfigureBot(Properties config, PriceMonitorService monitorService) {
        Scanner scanner = new Scanner(System.in);

        System.out.println("\n=== Перенастройка Telegram бота ===");
        System.out.print("Введите новый токен бота: ");
        String newToken = scanner.nextLine().trim();

        System.out.print("Введите новый username бота: ");
        String newUsername = scanner.nextLine().trim();

        config.setProperty("bot.token", newToken);
        config.setProperty("bot.username", newUsername);
        saveConfig(config);

        System.out.println("Конфигурация обновлена! Перезапустите приложение для применения изменений.");
    }

    private static void testBinanceAPI(PriceMonitorService monitorService) {
        System.out.println("\n=== Тест Binance API ===");
        try {
            Map<String, PriceData> testData = monitorService.getBinanceService().getAllSymbolsData();
            System.out.println("✅ Binance API работает нормально");
            System.out.println("Получено символов: " + testData.size());
            if (!testData.isEmpty()) {
                PriceData sample = testData.values().iterator().next();
                System.out.println("Пример: " + sample.getSymbol() + " - $" + sample.getCurrentPrice());
            }
        } catch (Exception e) {
            System.out.println("❌ Ошибка Binance API: " + e.getMessage());
        }
    }

    private static void testTelegram(PriceMonitorService monitorService) {
        System.out.println("\n=== Тест Telegram ===");
        try {
            monitorService.getTelegramService().sendAlert("🧪 Тестовое сообщение от бота");
            System.out.println("✅ Тестовое сообщение отправлено в Telegram");
        } catch (Exception e) {
            System.out.println("❌ Ошибка Telegram: " + e.getMessage());
        }
    }

    private static String getUptime() {
        return "с момента запуска";
    }
}