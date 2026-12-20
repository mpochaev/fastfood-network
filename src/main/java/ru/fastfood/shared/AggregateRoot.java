package ru.fastfood.shared;

import java.util.ArrayList;
import java.util.List;

/**
 * Базовый класс корня агрегата: копит события, которые произошли при выполнении команды.
 * Прикладной сервис забирает их после сохранения агрегата.
 */
public abstract class AggregateRoot {

    private final List<DomainEvent> events = new ArrayList<>();

    protected void registerEvent(DomainEvent event) {
        events.add(event);
    }

    public List<DomainEvent> pullEvents() {
        List<DomainEvent> result = List.copyOf(events);
        events.clear();
        return result;
    }
}
