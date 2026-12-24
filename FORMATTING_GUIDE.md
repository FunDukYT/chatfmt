# Полный гайд по форматированию ChatFormatter (Minecraft 1.20.1 / Mohist)

## 1. Базовые принципы

Все настройки хранятся в `plugins/ChatFormatter/config.yml`. Форматирование задаётся **шаблонами**:

- `format.chat` — строка чата;
- `join-quit.join` — сообщение о входе;
- `join-quit.quit` — сообщение о выходе.

В шаблонах можно использовать цветовые коды, HEX-цвета, плейсхолдеры плагина, `meta` LuckPerms и плейсхолдеры PlaceholderAPI.

Итоговая строка собирается так:

1. Из LuckPerms берутся префикс, суффикс, первичная группа и `meta` (с учётом мира/контекста).
2. Применяются переопределения из раздела `groups` (если `use-config-overrides: true`).
3. Подставляются плейсхолдеры, кроме `%message%`.
4. Выполняется PlaceholderAPI (если установлен).
5. Весь результат переводится из `&`/HEX в коды Minecraft `§`.
6. **Последним** подставляется `%message%` — поэтому текст игрока не может подменить плейсхолдеры и не проходит повторный перевод цветов.

---

## 2. Все коды форматирования

### 2.1. Цвета (`&0`–`&9`, `&a`–`&f`)

| Код | Цвет | Код | Цвет |
|-----|------|-----|------|
| `&0` | Чёрный | `&8` | Тёмно-серый |
| `&1` | Тёмно-синий | `&9` | Голубой |
| `&2` | Тёмно-зелёный | `&a` | Зелёный |
| `&3` | Бирюзовый (тёмный) | `&b` | Бирюзовый (светлый) |
| `&4` | Тёмно-красный | `&c` | Красный |
| `&5` | Фиолетовый (тёмный) | `&d` | Розовый |
| `&6` | Золотой / оранжевый | `&e` | Жёлтый |
| `&7` | Серый | `&f` | Белый |

Коды регистронезависимы: `&A` = `&a`, `&F` = `&f`.

### 2.2. Стили

| Код | Действие |
|-----|----------|
| `&k` | Зашифрованный / «пузырящийся» текст (obfuscated) |
| `&l` | Жирный (bold) |
| `&m` | Зачёркнутый (strikethrough) |
| `&n` | Подчёркнутый (underline) |
| `&o` | Курсив (italic) |
| `&r` | Сброс всех цветов и стилей (reset) |

**Важно:** цветовой код сбрасывает ранее включённые стили, а стилевой код — нет. Поэтому сначала пишите цвет, потом стиль:

```yaml
# Правильно: красный жирный текст
'&c&lВНИМАНИЕ&r Обычный текст'
# Неправильно: жирный сбросится при &c
'&l&cВНИМАНИЕ'
```

### 2.3. HEX-цвета (16 млн оттенков, клиент 1.16+)

Поддерживаются три формы записи — все превращаются в `§x§R§R§G§G§B§B`:

| Форма | Пример |
|-------|--------|
| `&#RRGGBB` | `&#FF5555Красный` |
| `#RRGGBB` | `#00FF00Зелёный` |
| `<#RRGGBB>` | `<#55AAFF>Голубой` |

Hex можно сочетать со стилями:

```yaml
'&#FFAA00&lЗолотой заголовок&r &7обычный текст'
```

### 2.4. Экранирование `&`

Если нужно показать буквальный символ `&`, удвойте его: `&&`.

| В конфиге | На экране |
|-----------|-----------|
| `&&c` | `&c` (не красный) |
| `&&&cКрасный` | `&` + красный «Красный» |
| `A && B` | `A & B` |

### 2.5. Примеры сочетаний кодов

| Шаблон | Результат |
|--------|-----------|
| `&c&l[ОШИБКА]&r &7Что-то пошло не так` | Красный жирный тег, серый текст |
| `&8[&#FF55AA★&8] &fСообщение` | Тёмно-серые скобки, розовая звезда, белый текст |
| `&a&nOnline&r: &e%player%` | Зелёный подчёркнутый заголовок, жёлтое имя |
| `&o&7Приватный текст&r` | Серый курсив |
| `&kСекрет&r` | Зашифрованный текст |

---

## 3. Плейсхолдеры

### 3.1. Встроенные

| Плейсхолдер | Что подставляет |
|-------------|-----------------|
| `%prefix%` | Префикс LuckPerms (или `groups.<группа>.prefix`) |
| `%suffix%` | Суффикс LuckPerms (или `groups.<группа>.suffix`) |
| `%group%` | Имя первичной группы LuckPerms (например `admin`) |
| `%group_display%` | Отображаемое имя группы: `groups.<группа>.display-name` → LuckPerms `meta.display-name` → имя с заглавной буквы |
| `%name%` | Ник игрока с цветом ника |
| `%display_name%` | Display name игрока (или ник) с цветом ника; если у имени уже есть свой цвет, он сохраняется |
| `%player%` | Ник без цвета |
| `%world%` | Название мира игрока (`world`, `world_nether`, ...) |
| `%message%` | Текст сообщения (только в `format.chat`; в join/quit пусто) |
| `%lp_meta_<ключ>%` | Произвольная meta из LuckPerms, например `%lp_meta_job%` |

### 3.2. PlaceholderAPI

Если установлен PlaceholderAPI, работают все его плейсхолдеры, например `%server_name%`, `%player_ping%`, `%luckperms_prefix%` и др. Они применяются к шаблону **до** подстановки `%message%`, поэтому игрок не может подставить чужой плейсхолдер текстом сообщения.

### 3.3. Примеры шаблонов

Классический формат со стрелкой (по умолчанию):

```yaml
format:
  chat: '%prefix%&r %display_name%%suffix%&r &8» &r%message%'
```

Формат со скобками и именем группы:

```yaml
format:
  chat: '&7[%group_display%&7] %prefix%%display_name%%suffix%&8: &r%message%'
```

Минималистичный с HEX-разделителем:

```yaml
format:
  chat: '%prefix%%display_name%%suffix% &#666666»&r %message%'
```

С миром и пингом (PlaceholderAPI):

```yaml
format:
  chat: '&7[&b%world%&7] %prefix%%display_name%&7 (пинг %player_ping%)&r &8» &r%message%'
```

---

## 4. Цвет ника и цвет сообщения

### Приоритет цвета ника

1. **Персональный цвет игрока** (`players.yml`, команда `/chatfmt player`)
2. `groups.<первичная_группа>.name-color`
3. LuckPerms: `meta.name-color` (`/lp group admin meta set name-color "&c"`)
4. `format.default-name-color` (по умолчанию `&f`)

Цвет применяется к `%name%` всегда, а к `%display_name%` — только если у display name нет собственного цветового кода.

### Приоритет цвета сообщения

1. **Персональный цвет игрока** (`players.yml`, команда `/chatfmt player`)
2. `groups.<первичная_группа>.message-color`
3. LuckPerms: `meta.message-color`
4. `format.default-message-color` (по умолчанию `&f`)

### Персональные цвета конкретных игроков

Оператор (или консоль) может задать цвет ника и/или цвет сообщений отдельному игроку. Значения хранятся в `plugins/ChatFormatter/players.yml` по UUID и имеют наивысший приоритет:

```text
/chatfmt player FunDuk name-color "&c"
/chatfmt player FunDuk message-color "&#FFAA00"
/chatfmt player FunDuk info
/chatfmt player FunDuk name-color none
/chatfmt player FunDuk reset
```

- Принимаются только корректные коды: `&a`, `&c&l`, `&#FF5555`, `#00FF00`, `<#55AAFF>`; произвольный текст отклоняется.
- Цель задаётся по имени онлайн-игрока, по имени из базы UUID/`players.yml` или по UUID — работает и для офлайн-игроков.
- `none` сбрасывает один цвет, `reset` удаляет все персональные настройки игрока, `info` показывает текущие.
- Права на команду те же, что и на остальное редактирование (`OP_ONLY`: операторы и консоль; `PERMISSION`: `chatfmt.admin` и консоль; `CONFIG_ONLY`: отключено).

Пример `players.yml`:

```yaml
players:
  069a79f4-44e9-4726-a5be-fca90e38aaf5:
    name: FunDuk
    name-color: '&c'
    message-color: '&#FFAA00'
```

### Как обрабатывается текст игрока

| Настройка | Поведение |
|-----------|-----------|
| `allow-colors-in-message: true`, `force-message-color: false` (по умолчанию) | Игрок может писать `&a`, `&#FF0000`; если в сообщении нет кодов, добавляется цвет сообщения по умолчанию |
| `allow-colors-in-message: false` | Все цветовые коды из ввода игрока удаляются, сообщение красится в цвет по умолчанию |
| `force-message-color: true` | То же, даже если `allow-colors-in-message: true` — принудительная перекраска всех сообщений |
| `max-message-length: N` | Сообщение обрезается до N символов (`0` = без лимита) |

---

## 5. Группы LuckPerms и переопределения

По умолчанию префиксы/суффиксы берутся из LuckPerms. Дополнительно можно задать переопределения в `config.yml`:

```yaml
groups:
  use-config-overrides: true
  admin:
    display-name: 'Администратор'
    prefix: '&4[&cАДМИН&4] &r'
    suffix: '&4[&c★&4]&r'
    name-color: '&c'
    message-color: '&f'
  vip:
    display-name: 'VIP'
    prefix: '&6[&eVIP&6] &r'
    name-color: '&e'
```

- Поля, которые **не указаны**, берутся из LuckPerms.
- Пустая строка `prefix: ''` — осознанно скрыть префикс LuckPerms для этой группы.
- `none` в команде удаляет переопределение и возвращает значение LuckPerms.
- `use-config-overrides: false` полностью отключает раздел `groups` (всё только из LuckPerms).

### Настройка через LuckPerms

```text
/lp creategroup admin
/lp group admin meta setprefix 100 "&4[&cАдмин&4] "
/lp group admin meta setsuffix 100 " &4[&c★&4]"
/lp group admin meta set display-name "Администратор"
/lp group admin meta set name-color "&c"
/lp group admin meta set message-color "&f"
/lp user FunDuk parent set admin
```

Число `100` — вес префикса/суффикса; при нескольких префиксах показывается самый тяжёлый.

---

## 6. Сообщения входа и выхода

```yaml
join-quit:
  enabled: true
  join: '&8[&a+&8] %prefix%&r %display_name%%suffix%&r &7вошёл на сервер'
  quit: '&8[&c-&8] %prefix%&r %display_name%%suffix%&r &7вышел с сервера'
```

Поддерживаются все плейсхолдеры из раздела 3, кроме `%message%` (он пустой). Пустая строка `join: ''` отключает сообщение о входе. `enabled: false` отключает оба сообщения (Bukkit-сообщения по умолчанию тоже подавляются).

Примеры:

```text
&8[&a+&8] %prefix%%display_name%%suffix% &7присоединился к &b%world%
&8[&c-&8] %prefix%%display_name%%suffix% &7покинул сервер
&e%player% &7зашёл на сервер
```

---

## 7. Редактирование командами

`/chatfmt`, `/cfmt`, `/chatformat`:

| Команда | Пример |
|---------|--------|
| `help` | `/chatfmt help` |
| `reload` | `/chatfmt reload` |
| `get <путь>` | `/chatfmt get format.chat` |
| `set <путь> <значение>` | `/chatfmt set format.chat "&7%prefix%%display_name%%suffix%&8 » &r%message%"` |
| `reset <путь>` | `/chatfmt reset format.chat` |
| `group <группа> <поле> <значение\|none>` | `/chatfmt group admin prefix "&c[ADMIN] "` |
| `player <Ник\|UUID> <name-color\|message-color\|reset\|info> [цвет]` | `/chatfmt player FunDuk name-color "&c"` |
| `mode <режим>` | `/chatfmt mode PERMISSION` |
| `list` | `/chatfmt list` |
| `preview [текст]` | `/chatfmt preview Привет, мир` |

Поля для `group`: `prefix`, `suffix`, `display-name`, `name-color`, `message-color`.

Обрамляющие кавычки `"` или `'` вокруг значения снимаются автоматически, поэтому примеры с кавычками можно вводить как есть. Tab дополняет пути настроек, группы из LuckPerms, поля и режимы прав.

### Полный список путей для `set` / `get` / `reset`

```text
settings.edit-mode
settings.admin-permission
settings.plugin-prefix
settings.debug
format.chat
format.default-name-color
format.default-message-color
format.allow-colors-in-message
format.force-message-color
format.max-message-length
groups.use-config-overrides
groups.<группа>.display-name
groups.<группа>.prefix
groups.<группа>.suffix
groups.<группа>.name-color
groups.<группа>.message-color
join-quit.enabled
join-quit.join
join-quit.quit
```

Типы значений проверяются: `true/false` для булевых, целое число для `max-message-length`, `OP_ONLY|PERMISSION|CONFIG_ONLY` для `edit-mode`, строка для остальных.

---

## 8. Права на редактирование

| `settings.edit-mode` | Кто может редактировать |
|----------------------|-------------------------|
| `OP_ONLY` (по умолчанию) | Только операторы; `chatfmt.admin` в `plugin.yml` имеет `default: false` и никому не выдаётся |
| `PERMISSION` | Только с явно выданным `chatfmt.admin` (через LuckPerms); оператор без права редактировать не сможет |
| `CONFIG_ONLY` | Только прямое редактирование `config.yml`; команды правки отключены |

Консоль может редактировать в `OP_ONLY` и `PERMISSION`; в `CONFIG_ONLY` консоли доступен только `/chatfmt reload`.

```text
/chatfmt mode PERMISSION
/lp user FunDuk permission set chatfmt.admin true
```

---

## 9. Частые проблемы

**В чате видны буквальные `&r`, `&8`** — шаблон не прошёл перевод кодов (исправлено в версии 1.0.0 после сборки с исправлением `Formatter.java`); обновите JAR и сделайте `/chatfmt reload`.

**HEX не отображается** — нужен клиент 1.16+ и ядро с поддержкой legacy-HEX (`§x§R§R§G§G§B§B`), Mohist 1.20.1 поддерживает; проверьте формат `&#FF5555` без пробела после `&`.

**Префикс из LuckPerms не появился** — проверьте, что LuckPerms установлен и загружен (`/lp user <Ник> meta info`), что у игрока есть первичная группа и что для неё не задано пустое переопределение `groups.<группа>.prefix: ''`.

**Изменения не применяются** — `/chatfmt reload` или перезапуск сервера; при редактировании файла вручную следите за отступами и кавычками YAML (`: ` внутри некавыченной строки ломает YAML).

**Игрок пишет `%prefix%` в сообщении** — подстановка плейсхолдеров происходит только в шаблоне, `%message%` вставляется последним, поэтому подменить плейсхолдер нельзя.
