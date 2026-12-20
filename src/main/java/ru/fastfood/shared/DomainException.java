package ru.fastfood.shared;

/**
 * Нарушение бизнес-правила. Сообщение показывается пользователю как есть.
 */
public class DomainException extends RuntimeException {

    public DomainException(String message) {
        super(message);
    }
}
