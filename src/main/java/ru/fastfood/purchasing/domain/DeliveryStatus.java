package ru.fastfood.purchasing.domain;

public enum DeliveryStatus {
    EXPECTED("Ожидается"),
    DISPATCHED("Отгружена"),
    ARRIVED("Прибыла"),
    CHECKED("Проверена"),
    ACCEPTED("Принята"),
    REJECTED("Отклонена"),
    RETURN_REQUESTED("Возврат запрошен"),
    RETURNED("Возвращена"),
    CANCELLED("Отменена");

    private final String title;

    DeliveryStatus(String title) {
        this.title = title;
    }

    public String title() {
        return title;
    }
}
