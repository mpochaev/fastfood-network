package ru.fastfood.purchasing.application.port;

import java.util.List;
import java.util.Optional;

/**
 * Справочные данные закупок: поставщики и продукты (демонстрационные данные).
 */
public interface PurchasingCatalog {

    List<SupplierInfo> suppliers();

    List<ProductInfo> products();

    Optional<SupplierInfo> supplier(long id);

    Optional<ProductInfo> product(long id);

    record SupplierInfo(long id, String name) {
    }

    record ProductInfo(long id, String name, String unit) {
    }
}
