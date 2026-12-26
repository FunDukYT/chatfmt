# ChatFormatter

Плагин гибкого форматирования чата для **Minecraft 1.20.1** на ядре **Bukkit** (Bukkit API 1.20).

## Возможности

- **LuckPerms**: чтение префиксов, суффиксов, первичной группы, `display-name` и произвольных `meta` (с учётом контекстов/миров) через LuckPerms API.
- **Настройка форматирования**: единый шаблон чата, цвет ника, цвет сообщения, цвета по группе, разрешение/запрет цветных кодов от игроков, принудительная перекраска сообщений, ограничение длины.
- **Цвета**: legacy-коды `&a`, `&c`, `&l`, HEX (`&#FF5555`, `#FF5555`, `<#FF5555>`), **названия** (`red`, `green`, `dark_red bold`, `gold + underline`) и экранирование `&&`.
- **Вход/выход**: отдельные настраиваемые шаблоны сообщений о входе и выходе с теми же плейсхолдерами.
- **Персональные настройки игроков**: оператор или консоль может установить отдельному игроку префикс, суффикс, цвет ника и цвет сообщений командой (`players.yml`), с приоритетом выше групп и LuckPerms.
- **Управление группами LuckPerms из плагина**: создание групп, префикс и цвет ника группы, добавление/исключение игроков (включая офлайн по UUID) без ручного ввода команд LuckPerms.
- **Интеграция с TAB**: автоматическая передача цвета ников, префиксов и суффиксов в tablist + плейсхолдеры `%chatfmt_*%`.
- **Конфиг + редактирование в игре**: всё хранится в `plugins/ChatFormatter/config.yml`; изменять параметры можно командами с автодополнением (Tab).
- **Гибкие права**: по умолчанию редактирование только у операторов; можно переключить на выдачу явного разрешения или полностью отключить правку командами.
- **PlaceholderAPI** (необязательно): поддержка плейсхолдеров `%...%` в шаблонах.

## Установка

1. Установите **LuckPerms** (рекомендуется 5.4.x для 1.20.1), при желании **TAB** (5.5+ / 6.x) и **PlaceholderAPI**.
2. Скопируйте `target/ChatFormatter-1.2.0.jar` в папку `plugins/` сервера.
3. Запустите сервер — появятся `plugins/ChatFormatter/config.yml` и `players.yml`.
4. Настройте файл и выполните `/chatfmt reload` (или перезапустите сервер).

Требования: **Java 17**, сервер с **Bukkit API 1.20.1**.
`softdepend`: `LuckPerms`, `PlaceholderAPI`, `TAB` — все три необязательны.

### Сборка из исходников

Нужны JDK 17 и Maven:

```bash
mvn clean package
```

Готовый файл: `target/ChatFormatter-1.2.0.jar`. На Windows можно запустить `build.bat`.

## Права на редактирование (`settings.edit-mode`)

| Режим | Кто может редактировать командами |
|-------|-----------------------------------|
| `OP_ONLY` **(по умолчанию)** | Только операторы (`player.isOp()`). Разрешение `chatfmt.admin` по умолчанию **ни кому не выдаётся** (`default: false`) и в этом режиме не используется. |
| `PERMISSION` | Только игроки, которым вручную выдано `chatfmt.admin` через LuckPerms (операторы без этого права тоже не смогут редактировать). |
| `CONFIG_ONLY` | Никто в игре; настройка только путём прямого редактирования `config.yml`. |

- Консоль может редактировать в режимах `OP_ONLY` и `PERMISSION`; в `CONFIG_ONLY` консоли доступен только `/chatfmt reload`.
- Справку `/chatfmt help` может посмотреть любой игрок, но список команд редактирования показывается только тем, кому это разрешено.
- Пример выдачи права для режима `PERMISSION`: `/lp user <Ник> permission set chatfmt.admin true`.

## Команды

Основная команда: `/chatfmt` (алиасы: `/cfmt`, `/chatformat`). Все команды работают и из консоли (без `/`).

| Команда | Описание |
|---------|----------|
| `/chatfmt help` | Справка и текущий режим прав |
| `/chatfmt reload` | Перезагрузить `config.yml` и обновить TAB |
| `/chatfmt tabinfo` | Диагностика интеграции с TAB (состояние API и текущие значения) |
| `/chatfmt get <путь>` | Показать значение параметра |
| `/chatfmt set <путь> <значение>` | Изменить параметр (поддерживаются цвета по названию) |
| `/chatfmt reset <путь>` | Сбросить параметр к значению по умолчанию |
| `/chatfmt group <группа> <поле> <значение\|none>` | Переопределить `prefix`, `suffix`, `display-name`, `name-color`, `message-color` для группы LuckPerms |
| `/chatfmt player <Ник\|UUID> <prefix\|suffix\|name-color\|message-color\|reset\|info>` | Персональные префикс, суффикс и цвета игрока (`players.yml`) |
| `/chatfmt lp <...>` | Управление группами напрямую в LuckPerms (см. ниже) |
| `/chatfmt mode <OP_ONLY\|PERMISSION\|CONFIG_ONLY>` | Смена режима прав |
| `/chatfmt list` | Сводка настроек |
| `/chatfmt preview [сообщение]` | Предпросмотр отформатированной строки чата |

### Названия цветов

Вместо `&c` / `&#FF5555` можно писать названия (в командах `player`, `group`, `set` для полей цвета, а также в `config.yml` и LuckPerms `meta.name-color`):

`black`, `dark_blue`/`navy`, `dark_green`, `dark_aqua`/`dark_teal`, `dark_red`, `dark_purple`, `gold`/`orange`, `gray`/`grey`, `dark_gray`/`dark_grey`, `blue`, `green`, `aqua`/`cyan`, `red`, `light_purple`/`purple`/`magenta`, `yellow`, `white`

Стили: `bold`, `italic`, `underline`, `strikethrough`, `obfuscated`/`magic`, `reset`.

Можно комбинировать: `red bold` → `&c&l`, `dark_red+bold` → `&4&l`, `green + underline` → `&a&n`.

### Примеры персональных настроек

```text
/chatfmt player Steve prefix "&c[Игрок] "
/chatfmt player Steve suffix "&e★"
/chatfmt player Steve name-color red
/chatfmt player Steve name-color "dark_red bold"
/chatfmt player Steve message-color "#FFAA00"
/chatfmt player Steve info
/chatfmt player Steve prefix none
/chatfmt player Steve reset
```

Приоритет: **персональные настройки → переопределения `groups` → LuckPerms → значения по умолчанию**.
Записи хранятся по UUID в `players.yml`, поэтому работают и для офлайн-игроков (по имени из базы UUID или по UUID).

### Управление группами LuckPerms (`/chatfmt lp`)

```text
/chatfmt lp creategroup <группа> ["префикс"] [цвет ника]
/chatfmt lp setprefix <группа> <префикс|none> [вес=100]
/chatfmt lp setnamecolor <группа> <цвет|none>
/chatfmt lp join <Ник|UUID> <группа> [primary]
/chatfmt lp leave <Ник|UUID> <группа>
/chatfmt lp groups
```

Примеры:

```text
/chatfmt lp creategroup vip "&6[VIP] " gold
/chatfmt lp setprefix admin "&4[&cАДМИН&4] " 100
/chatfmt lp setnamecolor admin red
/chatfmt lp join Steve vip primary
/chatfmt lp leave Steve vip
```

Операции выполняются асинхронно через LuckPerms API; `join`/`leave` загружают профиль игрока по UUID, даже если LuckPerms ещё не видел этого игрока онлайн.

### Интеграция с TAB

При установленном TAB (5.5+ / 6.x) и `settings.tab-integration: true` плагин автоматически:
- передаёт в tablist цвет ника, префикс и суффикс через `TabListFormatManager` (применяется при входе, перезагрузке TAB и при смене настроек);
- регистрирует плейсхолдеры TAB: `%chatfmt_name%`, `%chatfmt_namecolor%`, `%chatfmt_prefix%`, `%chatfmt_suffix%`, `%chatfmt_group%`;
- при наличии PlaceholderAPI регистрирует расширение с теми же плейсхолдерами (`%chatfmt_...%`).

**PlaceholderAPI для интеграции с TAB не нужен** — плагин работает напрямую через TAB API и сам регистрирует `%chatfmt_*%` в менеджере плейсхолдеров TAB.

Если цвета в табе не появились:
1. Проверьте `/chatfmt tabinfo` — покажет, подключён ли `TabAPI`, включён ли `tablist-name-formatting`, загружен ли `TabPlayer` и какие значения передаются.
2. В `plugins/TAB/config.yml` должно быть `tablist-name-formatting.enabled: true` (иначе `TabListFormatManager` возвращает `null`; в логах будет предупреждение `[ChatFormatter]`).
3. Убедитесь, что версия TAB 5.5+ / 6.x и `settings.tab-integration: true` в `config.yml` ChatFormatter. Порядок загрузки плагинов значения не имеет: `softdepend` + отложенная инициализация подключают TAB, даже если он включается позже.
4. При желании задайте формат вручную в `TAB/groups.yml` (см. ниже) — сработает даже при выключенной прямой интеграции.

Если хотите управлять форматом в `groups.yml` TAB вручную, отключите `settings.tab-integration: false` и используйте, например:

```yaml
_DEFAULT_:
  tabprefix: "%chatfmt_prefix%"
  customtabname: "%chatfmt_name%"
  tabsuffix: "%chatfmt_suffix%"
```

## Плейсхолдеры чата

| Плейсхолдер | Значение |
|-------------|----------|
| `%prefix%` | Персональный префикс → `groups.<группа>.prefix` → LuckPerms |
| `%suffix%` | Персональный суффикс → `groups.<группа>.suffix` → LuckPerms |
| `%group%` | Имя первичной группы LuckPerms |
| `%group_display%` | Отображаемое имя группы |
| `%name%` | Ник игрока с цветом ника |
| `%display_name%` | Display name игрока (или ник) с цветом ника |
| `%player%` | Чистый ник без цвета |
| `%world%` | Мир, в котором находится игрок |
| `%message%` | Текст сообщения (только в `format.chat`) |
| `%lp_meta_<ключ>%` | Произвольная meta из LuckPerms |
| `%...%` | Плейсхолдеры PlaceholderAPI, если плагин установлен |

Если `groups.use-config-overrides: false`, переопределения из раздела `groups` игнорируются (персональные настройки игроков при этом продолжают действовать).

## Замечания по совместимости

- Плагин использует стандартное событие Bukkit `AsyncPlayerChatEvent` и работает на серверах с Bukkit API 1.20.1.
- Для отображения цветов в tablist через TAB API нужен включённый `tablist-name-formatting` в конфиге TAB; при ошибке проверяйте `/chatfmt tabinfo` и логи сервера.
- Все чтения LuckPerms идут по in-memory кэшу и безопасны из асинхронного обработчика чата.
- `%message%` подставляется последним, поэтому игрок не может подменить плейсхолдеры сообщением.
