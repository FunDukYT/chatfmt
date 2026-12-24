# ChatFormatter

Плагин гибкого форматирования чата для **Minecraft 1.20.1** на ядре **Mohist** (совместим с Bukkit/Spigot-API).

## Возможности

- **LuckPerms**: чтение префиксов, суффиксов, первичной группы, `display-name` и произвольных `meta` (с учётом контекстов/миров) через LuckPerms API.
- **Настройка форматирования**: единый шаблон чата, цвет ника, цвет сообщения, цвета по группе, разрешение/запрет цветных кодов от игроков, принудительная перекраска сообщений, ограничение длины.
- **Цвета**: legacy-коды `&a`, `&c`, `&l` и HEX (`&#FF5555`, `#FF5555`, `<#FF5555>`), включая экранирование `&&`.
- **Вход/выход**: отдельные настраиваемые шаблоны сообщений о входе и выходе с теми же плейсхолдерами.
- **Персональные цвета игроков**: оператор или консоль может установить отдельному игроку цвет ника и цвет сообщений командой (`players.yml`), с приоритетом выше групп и LuckPerms.
- **Конфиг + редактирование в игре**: всё хранится в `plugins/ChatFormatter/config.yml`; изменять параметры можно командами с автодополнением (Tab).
- **Гибкие права**: по умолчанию редактирование только у операторов; можно переключить на выдачу явного разрешения или полностью отключить правку командами.
- **PlaceholderAPI** (необязательно): поддержка плейсхолдеров `%...%` в шаблонах.

## Установка

1. Установите **LuckPerms** (рекомендуется 5.4.x для 1.20.1) и, при желании, PlaceholderAPI.
2. Скопируйте `target/ChatFormatter-1.0.0.jar` в папку `plugins/` сервера Mohist 1.20.1.
3. Запустите сервер — появится `plugins/ChatFormatter/config.yml`.
4. Настройте файл и выполните `/chatfmt reload` (или перезапустите сервер).

Требования: **Java 17**, ядро с Bukkit-API 1.20.1 (Mohist 1.20.1).

### Сборка из исходников

Нужны JDK 17 и Maven:

```bash
mvn clean package
```

Готовый файл: `target/ChatFormatter-1.0.0.jar`. На Windows можно запустить `build.bat`.

## Права на редактирование (`settings.edit-mode`)

| Режим | Кто может редактировать командами |
|-------|-----------------------------------|
| `OP_ONLY` **(по умолчанию)** | Только операторы (`player.isOp()`). Разрешение `chatfmt.admin` по умолчанию **ни кому не выдаётся** (`default: false`) и в этом режиме не используется. |
| `PERMISSION` | Только игроки, которым вручную выдано `chatfmt.admin` через LuckPerms (операторы без этого права тоже не смогут редактировать). |
| `CONFIG_ONLY` | Никто в игре; настройка только путём прямого редактирования `config.yml`. |

- Консоль может редактировать в режимах `OP_ONLY` и `PERMISSION`; в `CONFIG_ONLY` консоли доступен только `/chatfmt reload` для применения правок файла.
- Справку `/chatfmt help` может посмотреть любой игрок, но список команд редактирования показывается только тем, кому это разрешено.
- Пример выдачи права для режима `PERMISSION`: `/lp user <Ник> permission set chatfmt.admin true`.

## Команды

Основная команда: `/chatfmt` (алиасы: `/cfmt`, `/chatformat`).

| Команда | Описание |
|---------|----------|
| `/chatfmt help` | Справка и текущий режим прав |
| `/chatfmt reload` | Перезагрузить `config.yml` |
| `/chatfmt get <путь>` | Показать значение параметра |
| `/chatfmt set <путь> <значение>` | Изменить параметр (можно с пробелами, цветовые коды `&` работают) |
| `/chatfmt reset <путь>` | Сбросить параметр к значению по умолчанию |
| `/chatfmt group <группа> <поле> <значение\|none>` | Переопределить `prefix`, `suffix`, `display-name`, `name-color`, `message-color` для группы LuckPerms; `none` удаляет переопределение |
| `/chatfmt player <Ник\|UUID> <name-color\|message-color\|reset\|info> [цвет]` | Установить/сбросить персональный цвет ника или сообщений конкретному игроку (сохраняется в `players.yml`) |
| `/chatfmt mode <OP_ONLY\|PERMISSION\|CONFIG_ONLY>` | Быстрая смена режима прав |
| `/chatfmt list` | Сводка текущих настроек |
| `/chatfmt preview [сообщение]` | Предпросмотр отформатированной строки чата |

Tab-автодополнение подсказывает пути настроек, названия групп из LuckPerms, поля групп и режимы прав.

### Примеры

```text
/chatfmt set format.chat "%prefix%&r %display_name%%suffix%&r &8» &r%message%"
/chatfmt set format.default-name-color "&e"
/chatfmt set format.allow-colors-in-message false
/chatfmt set join-quit.join "&8[&a+&8] %prefix%&r %display_name% &7присоединился к серверу"
/chatfmt group admin prefix "&4[&cАДМИН&4] &r"
/chatfmt group admin name-color "&c"
/chatfmt group admin suffix none
/chatfmt player Steve name-color "&c"
/chatfmt player Steve message-color "&#FFAA00"
/chatfmt player Steve info
/chatfmt player Steve reset
/chatfmt mode PERMISSION
/chatfmt reload
```

## Плейсхолдеры

| Плейсхолдер | Значение |
|-------------|----------|
| `%prefix%` | Префикс из LuckPerms (или переопределение `groups.<группа>.prefix`) |
| `%suffix%` | Суффикс из LuckPerms (или переопределение `groups.<группа>.suffix`) |
| `%group%` | Имя первичной группы LuckPerms |
| `%group_display%` | Отображаемое имя группы (`groups.<группа>.display-name` → meta `display-name` → имя группы) |
| `%name%` | Ник игрока с цветом ника |
| `%display_name%` | Display name игрока (или ник) с цветом ника |
| `%player%` | Чистый ник без цвета |
| `%world%` | Мир, в котором находится игрок |
| `%message%` | Текст сообщения (только в `format.chat`) |
| `%lp_meta_<ключ>%` | Произвольная meta из LuckPerms, например `%lp_meta_job%` |
| `%...%` | Плейсхолдеры PlaceholderAPI, если плагин установлен |

Приоритет цвета ника: персональный цвет (`players.yml`) → `groups.<группа>.name-color` → LuckPerms `meta.name-color` → `format.default-name-color`.
Приоритет цвета сообщения: персональный цвет (`players.yml`) → `groups.<группа>.message-color` → LuckPerms `meta.message-color` → `format.default-message-color`.

Персональные цвета задаются командой `/chatfmt player <Ник> name-color|message-color <цвет>` оператором или с консоли; они хранятся в `plugins/ChatFormatter/players.yml` по UUID и действуют даже на офлайн-игроков (по имени из базы UUID или по UUID). `none` сбрасывает отдельный цвет, `reset` — все персональные цвета игрока.

Если `groups.use-config-overrides: false`, переопределения из раздела `groups` игнорируются и все данные берутся только из LuckPerms.

### Пример настройки LuckPerms

```text
/lp creategroup admin
/lp group admin permission set chatfmt.admin true
/lp group admin meta setprefix 100 "&4[&cАдмин&4] "
/lp group admin meta setsuffix 100 " &4[&c★&4]"
/lp group admin meta set display-name "Администратор"
/lp user <Ник> parent set admin
```

## Замечания по Mohist

- Плагин использует стандартное событие Bukkit `AsyncPlayerChatEvent`, поэтому работает на Mohist 1.20.1 без дополнительных модов на стороне сервера.
- Все обращения к LuckPerms идут по in-memory кэшу и безопасны из асинхронного обработчика чата.
- текст `%message%` подставляется последним, поэтому игрок не может подменить плейсхолдеры сообщением.
