package ru.fastfood.web;

import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import ru.fastfood.shared.DomainException;

/**
 * Ошибка при открытии страницы (например, заказ не найден).
 */
@ControllerAdvice
public class ErrorAdvice {

    @ExceptionHandler(DomainException.class)
    public String domainError(DomainException e, Model model) {
        model.addAttribute("error", e.getMessage());
        return "error-page";
    }
}
