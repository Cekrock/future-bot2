import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.AnswerCallbackQuery;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboard;
import org.telegram.telegrambots.meta.api.methods.ParseMode;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class TelegramBotService extends TelegramLongPollingBot {
    private static final Logger logger = LoggerFactory.getLogger(TelegramBotService.class);

    private final String botToken;
    private final String botUsername;
    private final List<Long> chatIds;

    public TelegramBotService(String botToken, String botUsername) {
        this.botToken = botToken;
        this.botUsername = botUsername;
        this.chatIds = new CopyOnWriteArrayList<>();
    }

    @Override
    public String getBotToken() {
        return botToken;
    }

    @Override
    public String getBotUsername() {
        return botUsername;
    }

    @Override
    public void onUpdateReceived(Update update) {
        if (update.hasMessage() && update.getMessage().hasText()) {
            Long chatId = update.getMessage().getChatId();
            String messageText = update.getMessage().getText();

            if ("/start".equals(messageText)) {
                if (!chatIds.contains(chatId)) {
                    chatIds.add(chatId);
                }
                sendWelcomeMessage(chatId);
            } else if ("/status".equals(messageText)) {
                sendStatus(chatId);
            } else if ("/help".equals(messageText)) {
                sendHelpMessage(chatId);
            }
        } else if (update.hasCallbackQuery()) {
            handleCallbackQuery(update.getCallbackQuery());
        }
    }

    private void handleCallbackQuery(CallbackQuery callbackQuery) {
        String callbackData = callbackQuery.getData();
        Long chatId = callbackQuery.getMessage().getChatId();

        if (callbackData.startsWith("copy_")) {
            String symbol = callbackData.substring(5); // Убираем "copy_"

            // Отправляем символ как отдельное сообщение для копирования
            SendMessage message = new SendMessage();
            message.setChatId(chatId.toString());
            message.setText("📋 Символ для копирования:\n" + symbol);
            // Не используем Markdown, чтобы избежать проблем с форматированием

            try {
                execute(message);

                // Подтверждаем callback
                AnswerCallbackQuery answer = new AnswerCallbackQuery();
                answer.setCallbackQueryId(callbackQuery.getId());
                answer.setText("✓ Символ отправлен для копирования");
                execute(answer);

            } catch (TelegramApiException e) {
                logger.error("Error handling callback", e);
            }
        }
    }

    public void sendAlerts(List<String> alerts) {
        for (String alert : alerts) {
            sendAlert(alert);
        }
    }

    public void sendAlert(String message) {
        for (Long chatId : chatIds) {
            sendMessage(chatId, message, true);
        }
    }

    public void sendAlertWithHyperlinkAndButtons(String message, String symbol) {
        for (Long chatId : chatIds) {
            sendMessageWithHyperlinkAndButtons(chatId, message, symbol);
        }
    }

    private void sendMessageWithHyperlinkAndButtons(Long chatId, String text, String symbol) {
        InlineKeyboardMarkup keyboardMarkup = new InlineKeyboardMarkup();
        List<List<InlineKeyboardButton>> keyboard = new ArrayList<>();

        // Первый ряд - разные варианты TradingView
        List<InlineKeyboardButton> row1 = new ArrayList<>();

        InlineKeyboardButton tvWebButton = new InlineKeyboardButton();
        tvWebButton.setText("🌐 TradingView Web");
        tvWebButton.setUrl(createTradingViewLink(symbol));
        row1.add(tvWebButton);

        InlineKeyboardButton tvAppButton = new InlineKeyboardButton();
        tvAppButton.setText("📱 TradingView App");
        tvAppButton.setUrl(createTradingViewAppLink(symbol));
        row1.add(tvAppButton);

        // Второй ряд - Binance и другие опции
        List<InlineKeyboardButton> row2 = new ArrayList<>();

        InlineKeyboardButton binanceButton = new InlineKeyboardButton();
        binanceButton.setText("💻 Binance Futures");
        binanceButton.setUrl("https://www.binance.com/ru/futures/" + symbol);
        row2.add(binanceButton);

        InlineKeyboardButton copyButton = new InlineKeyboardButton();
        copyButton.setText("📋 Скопировать");
        copyButton.setCallbackData("copy_" + symbol);
        row2.add(copyButton);

        keyboard.add(row1);
        keyboard.add(row2);
        keyboardMarkup.setKeyboard(keyboard);

        SendMessage message = new SendMessage();
        message.setChatId(chatId.toString());
        message.setText(text);
        message.setParseMode(ParseMode.HTML); // Установлен HTML парсинг
        message.setReplyMarkup(keyboardMarkup);
        message.disableWebPagePreview(); // Предпросмотр ссылок отключен

        try {
            execute(message);
            logger.debug("✅ Сообщение с гиперссылкой отправлено для {}", symbol);
        } catch (TelegramApiException e) {
            logger.error("Error sending hyperlink message to chat {}", chatId, e);
        }
    }

    private String createTradingViewLink(String symbol) {
        return String.format("https://www.tradingview.com/chart/?symbol=BINANCE:%s.P&interval=5", symbol);
    }

    private String createTradingViewAppLink(String symbol) {
        return String.format("tradingview://chart/?symbol=BINANCE:%s.P", symbol);
    }

    private void sendWelcomeMessage(Long chatId) {
        String welcomeMsg =
                "🤖 <b>Бот мониторинга фьючерсов Binance</b>\n\n" +
                        "Теперь тикеры - кликабельные ссылки на TradingView!\n\n" +
                        "<b>Команды:</b>\n" +
                        "/start - начать работу\n" +
                        "/status - статус мониторинга\n" +
                        "/help - справка\n\n" +
                        "⚙️ Настройки фильтров через консоль бота";

        sendMessage(chatId, welcomeMsg, true);
    }

    private void sendStatus(Long chatId) {
        String statusMsg = "✅ <b>Бот активен и отслеживает изменения цен</b>";
        sendMessage(chatId, statusMsg, true);
    }

    private void sendHelpMessage(Long chatId) {
        String helpMsg =
                "📋 <b>Справка по боту</b>\n\n" +
                        "<b>Кликабельные тикеры:</b>\n" +
                        "• Нажмите на название тикера для открытия в TradingView\n" +
                        "• Используйте кнопки для других вариантов\n\n" +
                        "<b>TradingView ссылки:</b>\n" +
                        "• Web - откроется в браузере\n" +
                        "• App - откроется в приложении (если установлено)\n\n" +
                        "<b>Настройки мониторинга:</b>\n" +
                        "• Минимальный объем\n" +
                        "• Порог изменения цены\n" +
                        "• Интервал проверки\n" +
                        "• Конкретные символы";

        sendMessage(chatId, helpMsg, true);
    }

    private void sendMessage(Long chatId, String text, boolean enableHtml) {
        SendMessage message = new SendMessage();
        message.setChatId(chatId.toString());
        message.setText(text);

        if (enableHtml) {
            message.setParseMode(ParseMode.HTML); // Установлен HTML парсинг
            message.disableWebPagePreview(); // Предпросмотр ссылок отключен
            logger.debug("📤 Отправка HTML сообщения с отключенным предпросмотром");
        }

        try {
            execute(message);
            logger.debug("✅ Сообщение отправлено в чат {}", chatId);
        } catch (TelegramApiException e) {
            logger.error("Error sending message to chat {}", chatId, e);
        }
    }

    // ДОБАВЛЕН ПЕРЕГРУЖЕННЫЙ МЕТОД ДЛЯ ОБРАТНОЙ СОВМЕСТИМОСТИ
    private void sendMessage(Long chatId, String text) {
        sendMessage(chatId, text, false);
    }

    public List<Long> getChatIds() {
        return chatIds;
    }
}