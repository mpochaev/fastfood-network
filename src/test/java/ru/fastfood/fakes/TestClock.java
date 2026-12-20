package ru.fastfood.fakes;

import ru.fastfood.shared.RestaurantClock;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Фиксированное время ресторана для тестов: 11.12.2026 12:00 по Москве.
 */
public final class TestClock {

    public static final ZoneId ZONE = ZoneId.of("Europe/Moscow");
    public static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");
    public static final LocalDate TODAY = LocalDate.of(2026, 12, 11);

    private TestClock() {
    }

    public static RestaurantClock fixed() {
        return new RestaurantClock(Clock.fixed(NOW, ZONE));
    }

    public static RestaurantClock at(Instant instant) {
        return new RestaurantClock(Clock.fixed(instant, ZONE));
    }
}
