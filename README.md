# Полный гайд по форматированию ChatFormatter

## 1. Как собирается строка

Настройки лежат в `plugins/ChatFormatter/config.yml`. Шаблоны: `format.chat`, `join-quit.join`, `join-quit.quit`.

Порядок сборки:
1. Из LuckPerms читаются префикс, суффикс, первичная группа и `meta` (с учётом контекста/мира).
2. Применяются переопределения из `groups` (если `use-config-overrides: true`).
3. Подставляются все плейсхолдеры **кроме** `%message%`.
4. Отрабатывает PlaceholderAPI (если установлен).
5. Весь шаблон единообразно переводится из `&`/HEX в `§`.
6. **Последним** подставляется `%message%` — текст игрока не может подменить плейсхолдеры и не переводится повторно.

---

## 2. Все коды форматирования

### 2.1. Цвета

| Код | Цвет | Код | Цвет |
|-----|------|-----|------|
| `&0` | Чёрный | `&8` | Тёмно-серый |
| `&1` | Тёмно-синий | `&9` | Голубой |
| `&2` | Тёмно-зелёный | `&a` | Зелёный |
| `&3` | Бирюзовый тёмный | `&b` | Бирюзовый светлый |
| `&4` | Тёмно-красный | `&c` | Красный |
| `&5` | Фиолетовый тёмный | `&d` | Розовый |
| `&6` | Золотой / оранжевый | `&e` | Жёлтый |
| `&7` | Серый | `&f` | Белый |

Регистр не важен: `&A` = `&a`.

### 2.2. Стили

| Код | Действие |
|-----|----------|
| `&k` | Зашифрованный текст |
| `&l` | Жирный |
| `&m` | Зачёркнутый |
| `&n` | Подчёркнутый |
| `&o` | Курсив |
| `&r` | Сброс цвета и всех стилей |

**Порядок важен:** цветовой код сбрасывает стили, стилевой — нет. Пишите сначала цвет, потом стиль:

```yaml
'&c&lВНИМАНИЕ&r &7обычный текст'   # красный жирный тег + серый текст
'&l&cВНИМАНИЕ'                    # жирность сбросится на &c
```

### 2.3. HEX-цвета (1.16+)

Все три формы дают `§x§R§R§G§G§B§B`:

| Форма | Пример |
|-------|--------|
| `&#RRGGBB` | `&#FF5555Красный` |
| `#RRGGBB` | `#00FF00Зелёный` |
| `<#RRGGBB>` | `<#55AAFF>Голубой` |

Со стилями: `'&#FFAA00&lЗолотой заголовок&r &7текст'`.

### 2.4. Экранирование `&`

`&&` → буквальный `&`:

| В конфиге | На экране |
|-----------|-----------|
| `&&c` | `&c` (обычный текст, не красный) |
| `&&&cКрасный` | `&` + красное слово «Красный» |
| `A && B` | `A & B` |

### 2.5. Примеры сочетаний

| Шаблон | Вид |
|--------|-----|
| `&c&l[ОШИБКА]&r &7Что-то пошло не так` | Красный жирный тег, серый текст |
| `&8[&#FF55AA★&8] &fСообщение` | Тёмно-серые скобки, розовая звезда, белый текст |
| `&a&nOnline&r: &e%player%` | Зелёный подчёркнутый заголовок, жёлтое имя |
| `&o&7Шёпот&r` | Серый курсив |
| `&kСекрет&r` | Зашифрованный текст |

---

## 3. Плейсхолдеры

| Плейсхолдер | Значение |
|-------------|----------|
| `%prefix%` | Префикс LuckPerms (или `groups.<группа>.prefix`) |
| `%suffix%` | Суффикс LuckPerms (или `groups.<группа>.suffix`) |
| `%group%` | Имя первичной группы (`admin`, `vip`, `default`) |
| `%group_display%` | `groups.<группа>.display-name` → LuckPerms `meta.display-name` → имя группы с заглавной |
| `%name%` | Ник с цветом ника |
| `%display_name%` | Display name (или ник) с цветом ника; свой цвет имени сохраняется |
| `%player%` | Чистый ник |
| `%world%` | Название мира |
| `%message%` | Текст сообщения (только в `format.chat`) |
| `%lp_meta_<ключ>%` | Произвольная meta LuckPerms, например `%lp_meta_job%` |
| `%...%` | Все плейсхолдеры PlaceholderAPI при наличии плагина |

### Готовые шаблоны чата

По умолчанию:

```yaml
format:
  chat: '%prefix%&r %display_name%%suffix%&r &8» &r%message%'
```

С тегом группы:

```yaml
format:
  chat: '&7[%group_display%&7] %prefix%%display_name%%suffix%&8: &r%message%'
```

С HEX-разделителем:

```yaml
format:
  chat: '%prefix%%display_name%%suffix% &#666666»&r %message%'
```

С миром и пингом (PlaceholderAPI):

```yaml
format:
  chat: '&7[&b%world%&7] %prefix%%display_name%&7 (%player_ping% мс)&r &8» &r%message%'
```

---

## 4. Цвет ника и сообщения

**Приоритет цвета ника:** `groups.<группа>.name-color` → LuckPerms `meta.name-color` → `format.default-name-color` (`&f`).

**Приоритет цвета сообщения:** `groups.<группа>.message-color` → LuckPerms `meta.message-color` → `format.default-message-color` (`&f`).

**Обработка ввода игрока:**

| Настройка | Эффект |
|-----------|--------|
| `allow-colors-in-message: true`, `force-message-color: false` | Игрок сам может ставить `&a`, `&#FF0000`; без кодов добавляется цвет по умолчанию |
| `allow-colors-in-message: false` | Коды из сообщения вырезаются, красится в цвет по умолчанию |
| `force-message-color: true` | Всегда принудительно красит в цвет по умолчанию |
| `max-message-length: 100` | Обрезка до 100 символов (`0` = без лимита) |

---

## 5. Группы LuckPerms и переопределения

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

- Неуказанные поля берутся из LuckPerms.
- `prefix: ''` — специально скрыть префикс LuckPerms.
- `/chatfmt group admin prefix none` — удалить переопределение, вернуть LuckPerms.
- `use-config-overrides: false` — игнорировать весь раздел `groups`, брать только LuckPerms.

Настройка на стороне LuckPerms:

```text
/lp creategroup admin
/lp group admin meta setprefix 100 "&4[&cАдмин&4] "
/lp group admin meta setsuffix 100 " &4[&c★&4]"
/lp group admin meta set display-name "Администратор"
/lp group admin meta set name-color "&c"
/lp user FunDuk parent set admin
```

`100` — вес: если префиксов несколько, показывается самый тяжёлый.

---

## 6. Вход и выход

```yaml
join-quit:
  enabled: true
  join: '&8[&a+&8] %prefix%&r %display_name%%suffix%&r &7вошёл на сервер'
  quit: '&8[&c-&8] %prefix%&r %display_name%%suffix%&r &7вышел с сервера'
```

Работают все плейсхолдеры из раздела 3, кроме `%message%`. Примеры:

```text
&8[&a+&8] %prefix%%display_name%%suffix% &7присоединился к &b%world%
&8[&c-&8] %prefix%%display_name%%suffix% &7покинул сервер
&e%player% &7зашёл на сервер
```

Пустой `join: ''` убирает сообщение входа; `enabled: false` убирает оба.

---

## 7. Команды

`/chatfmt` (алиасы `/cfmt`, `/chatformat`):

| Команда | Пример |
|---------|--------|
| `help` | `/chatfmt help` |
| `reload` | `/chatfmt reload` |
| `get <путь>` | `/chatfmt get format.chat` |
| `set <путь> <значение>` | `/chatfmt set format.chat "&7%prefix%%display_name%%suffix%&8 » &r%message%"` |
| `reset <путь>` | `/chatfmt reset format.chat` |
| `group <группа> <поле> <значение\|none>` | `/chatfmt group admin prefix "&c[ADMIN] "` |
| `mode <OP_ONLY\|PERMISSION\|CONFIG_ONLY>` | `/chatfmt mode PERMISSION` |
| `list` | `/chatfmt list` |
| `preview [текст]` | `/chatfmt preview Привет, мир` |

Поля группы: `prefix`, `suffix`, `display-name`, `name-color`, `message-color`.

**Пути для `set` / `get` / `reset`:**

```text
settings.edit-mode, settings.admin-permission, settings.plugin-prefix, settings.debug
format.chat, format.default-name-color, format.default-message-color
format.allow-colors-in-message, format.force-message-color, format.max-message-length
groups.use-config-overrides, groups.<группа>.{prefix,suffix,display-name,name-color,message-color}
join-quit.enabled, join-quit.join, join-quit.quit
```

Tab-автодополнение подсказывает пути, группы из LuckPerms, поля и режимы. Типы значений проверяются (`true/false`, целое число, режим прав, строка).

---

## 8. Права редактирования

| `settings.edit-mode` | Кто может менять настройки |
|----------------------|----------------------------|
| `OP_ONLY` (по умолчанию) | Только операторы; `chatfmt.admin` имеет `default: false` и никому не выдаётся |
| `PERMISSION` | Только с `chatfmt.admin`, выданным вручную через LuckPerms (оп без права не сможет) |
| `CONFIG_ONLY` | Только правка `config.yml`; команды редактирования отключены |

Консоль редактирует в `OP_ONLY`/`PERMISSION`; в `CONFIG_ONLY` консоли доступен только `/chatfmt reload`.

```text
/chatfmt mode PERMISSION
/lp user FunDuk permission set chatfmt.admin true
```

---

## 9. Если что-то не так

- **Буквальные `&r`, `&8` в чате** — обновите JAR (исправление перевода шаблона) и `/chatfmt reload`.
- **HEX не работает** — нужен клиент 1.16+, формат `&#FF5555` без пробела.
- **Нет префикса LuckPerms** — проверьте `/lp user <Ник> meta info`, первичную группу и что `groups.<группа>.prefix` не задан пустым.
- **Правки не применяются** — `/chatfmt reload`; в YAML не оставляйте `: ` внутри некавыченной строки (это уже ломало `plugin.yml`).
- **Игрок пишет `%prefix%`** — плейсхолдеры подставляются только в шаблон, `%message%` вставляется последним.
