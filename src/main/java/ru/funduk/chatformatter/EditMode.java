package ru.funduk.chatformatter;

public enum EditMode {
    /** Редактирование только у операторов (право chatfmt.admin не требуется и по умолчанию никому не выдано). */
    OP_ONLY,
    /** Редактирование только у игроков с правом chatfmt.admin (выдаётся вручную через LuckPerms). */
    PERMISSION,
    /** Редактирование командами отключено — только правка config.yml. */
    CONFIG_ONLY;

    public static EditMode parse(String value) {
        if (value == null) {
            return OP_ONLY;
        }
        try {
            return valueOf(value.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return OP_ONLY;
        }
    }
}
