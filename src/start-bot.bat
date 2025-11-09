@echo off
title Crypto Futures Bot
echo Starting Crypto Futures Bot...

set TELEGRAM_BOT_TOKEN=your_bot_token_here

if "%TELEGRAM_BOT_TOKEN%"=="your_bot_token_here" (
    echo ERROR: Please set your Telegram Bot Token in this script
    echo Edit start-bot.bat and replace "your_bot_token_here" with your actual token
    pause
    exit /b 1
)

java -jar target/crypto-futures-bot-1.0-SNAPSHOT.jar

pause