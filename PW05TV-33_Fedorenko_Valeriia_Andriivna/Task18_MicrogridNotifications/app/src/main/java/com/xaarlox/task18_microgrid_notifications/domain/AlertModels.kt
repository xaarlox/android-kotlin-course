package com.xaarlox.task18_microgrid_notifications.domain

/**
 * Notification categories. Each category is a separate Android notification channel
 * with its own importance (priority) and sound, which the user can also change in the system settings
 */
enum class AlertCategory(
    val channelId: String,
    val title: String,
    val description: String
) {
    CRITICAL(
        channelId = "microgrid_critical",
        title = "Аварії",
        description = "Небезпечні стани обладнання: висока важливість, звук тривоги, спливаюче сповіщення"
    ),
    WARNING(
        channelId = "microgrid_warning",
        title = "Попередження",
        description = "Відхилення режиму роботи ВДЕ: звичайна важливість, стандартний звук"
    ),
    REMINDER(
        channelId = "microgrid_reminder",
        title = "Нагадування",
        description = "Заплановані події обслуговування (WorkManager)"
    ),
    STATUS(
        channelId = "microgrid_status",
        title = "Живий статус",
        description = "Постійне тихе сповіщення з актуальними даними сенсорів"
    )
}

/** Types of microgrid events. The category decides the channel the notification goes to */
enum class AlertKind(val category: AlertCategory, val title: String) {
    WIND_VIBRATION(AlertCategory.CRITICAL, "Вібрація ВЕУ перевищує норму"),
    STORAGE_OVERHEAT(AlertCategory.CRITICAL, "Перегрів акумуляторів СНЕ"),
    LOW_INSOLATION(AlertCategory.WARNING, "Низька інсоляція — генерація СЕС падає"),
    STORAGE_LOW(AlertCategory.WARNING, "Низький заряд СНЕ"),
    MAINTENANCE(AlertCategory.REMINDER, "Планове нагадування")
}

/** Types of planned reminders that the user can schedule */
enum class ReminderType(val title: String, val message: String) {
    PANEL_CLEANING(
        "Очищення сонячних панелей",
        "Пил знижує генерацію СЕС до 15 %. Перевірте стан панелей."
    ),
    TURBINE_INSPECTION(
        "Огляд вітрової турбіни",
        "Перевірте кріплення лопатей та рівень вібрації гондоли."
    ),
    BATTERY_CHECK(
        "Перевірка СНЕ",
        "Перевірте температуру та ступінь заряду акумуляторних модулів."
    ),
    DAILY_REPORT("Звіт про генерацію", "Час переглянути добовий баланс генерації та споживання.")
}

/** Life cycle of an alert — the same state is shown in the notification shade and in the app */
enum class AlertStatus(val title: String) {
    ACTIVE("Активна"),
    SNOOZED("Відкладена"),
    ACKNOWLEDGED("Підтверджена"),
    DISMISSED("Закрита зі шторки")
}

data class MicrogridAlert(
    /** Also the notification id in NotificationManager */
    val id: Int,
    val kind: AlertKind,
    val title: String,
    val message: String,
    val createdAtMs: Long,
    val status: AlertStatus = AlertStatus.ACTIVE,
    /** When a snoozed alert will be shown again */
    val snoozedUntilMs: Long? = null,
    /** How many times the alert was snoozed and came back */
    val repeatCount: Int = 0,
    /** false — the category is disabled by the user, the alert exists only in the app */
    val postedToSystem: Boolean = true
) {
    val category: AlertCategory get() = kind.category
    val isOpen: Boolean get() = status == AlertStatus.ACTIVE || status == AlertStatus.SNOOZED
}

/** The minimal data needed to recreate an alert (passed through Intent extras and WorkManager Data) */
data class AlertPayload(
    val id: Int,
    val kind: AlertKind,
    val title: String,
    val message: String
)

fun MicrogridAlert.toPayload() = AlertPayload(id, kind, title, message)

/** A reminder scheduled in WorkManager */
data class ScheduledReminder(
    val id: String,
    val type: ReminderType,
    val fireAtMs: Long
)