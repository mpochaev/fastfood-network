package ru.fastfood.purchasing.adapter.integration;

import ru.fastfood.shared.DomainException;

/**
 * Сбой внешней системы поставщика. Наследует DomainException, чтобы сообщение показалось пользователю.
 */
public class SupplierUnavailableException extends DomainException {

    public SupplierUnavailableException(String message) {
        super(message);
    }
}
