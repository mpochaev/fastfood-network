package ru.fastfood.analytics.application;

import org.springframework.stereotype.Service;
import ru.fastfood.analytics.application.port.CompletedOrdersReadModel;
import ru.fastfood.shared.DomainException;

import java.time.LocalDate;

/**
 * Обработчик аналитического запроса (сторона чтения CQRS). Читает только ClickHouse.
 */
@Service
public class CompletedOrdersStatsQuery {

    private final CompletedOrdersReadModel readModel;

    public CompletedOrdersStatsQuery(CompletedOrdersReadModel readModel) {
        this.readModel = readModel;
    }

    public CompletedOrdersStats handle(LocalDate from, LocalDate to) {
        if (from == null || to == null || from.isAfter(to)) {
            throw new DomainException("Неверный период: дата начала позже даты окончания");
        }
        return readModel.stats(from, to);
    }
}
