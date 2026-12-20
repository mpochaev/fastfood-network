package ru.fastfood.web;

import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ru.fastfood.shared.DomainException;

/**
 * Выполнение команды из формы: при нарушении правила показываем сообщение и возвращаемся на страницу.
 */
public final class Web {

    private Web() {
    }

    public static String run(RedirectAttributes ra, String redirect, String okMessage, Runnable action) {
        try {
            action.run();
            if (okMessage != null) {
                ra.addFlashAttribute("message", okMessage);
            }
        } catch (DomainException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:" + redirect;
    }

    /** Безопасный адрес возврата: только локальные пути. */
    public static String back(String back, String fallback) {
        return back != null && back.startsWith("/") && !back.startsWith("//") ? back : fallback;
    }
}
