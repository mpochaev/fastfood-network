package ru.fastfood.orders.domain;

public enum OrderStatus {
    DRAFT("Черновик"),
    PLACED("Передан на кухню"),
    COOKING("Готовится"),
    READY("Готов к выдаче"),
    COMPLETED("Выдан"),
    CANCELLED("Отменён");

    private final String title;

    OrderStatus(String title) {
        this.title = title;
    }

    public String title() {
        return title;
    }
}
