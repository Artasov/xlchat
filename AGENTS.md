# xlchat · клиент

Если чат открыт отдельно, прочти `F:\dev\xlmine\AGENTS.md`. На сервер не устанавливай. Проверка — `.\gradlew.bat build`.

В [com/xlchat](src/main/java/com/xlchat/) `ChatFilterMod` фильтрует входящие сообщения по `config/xlchat.txt`. Перечитывание — `/xlchat reload`. `ChatPlayerMenu` обрабатывает нажатие на ник. Серверную команду `/xlplayer` ищи в `xlmine-plugin`, класс `PlayerChatMenu`.
