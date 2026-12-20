package ru.fastfood.web;

import org.springframework.stereotype.Component;
import ru.fastfood.shared.RestaurantClock;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.format.DateTimeFormatter;

/**
 * Форматирование для шаблонов: ${@fmt.qty(x)}, ${@fmt.money(x)}, ${@fmt.time(x)}.
 */
@Component("fmt")
public class Formats {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss");

    private final RestaurantClock clock;

    public Formats(RestaurantClock clock) {
        this.clock = clock;
    }

    public String qty(BigDecimal value) {
        return value == null ? "" : value.stripTrailingZeros().toPlainString();
    }

    public String money(BigDecimal value) {
        return value == null ? "" : value.setScale(2, RoundingMode.HALF_UP).toPlainString() + " ₽";
    }

    public String time(Instant instant) {
        return instant == null ? "" : TIME.format(instant.atZone(clock.zone()));
    }
}
