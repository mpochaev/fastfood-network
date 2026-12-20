package ru.fastfood.analytics.adapter.clickhouse;

public class AnalyticsUnavailableException extends RuntimeException {

    public AnalyticsUnavailableException(String message) {
        super(message);
    }
}
