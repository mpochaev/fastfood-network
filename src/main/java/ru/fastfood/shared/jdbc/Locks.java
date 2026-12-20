package ru.fastfood.shared.jdbc;

import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Пессимистическая блокировка строки агрегата на время транзакции команды.
 * В транзакциях только для чтения блокировка не нужна (и PostgreSQL её там не разрешает).
 */
public final class Locks {

    private Locks() {
    }

    public static String forUpdate() {
        return TransactionSynchronizationManager.isCurrentTransactionReadOnly() ? "" : " for update";
    }

    public static java.sql.Timestamp ts(java.time.Instant instant) {
        return instant == null ? null : java.sql.Timestamp.from(instant);
    }
}
