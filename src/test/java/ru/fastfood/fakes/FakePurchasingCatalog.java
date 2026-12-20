package ru.fastfood.fakes;

import ru.fastfood.purchasing.application.port.PurchasingCatalog;

import java.util.List;
import java.util.Optional;

public class FakePurchasingCatalog implements PurchasingCatalog {

    @Override
    public List<SupplierInfo> suppliers() {
        return List.of(new SupplierInfo(1, "Поставщик мяса"));
    }

    @Override
    public List<ProductInfo> products() {
        return List.of(new ProductInfo(1, "Говяжий фарш", "кг"), new ProductInfo(2, "Сыр", "кг"));
    }

    @Override
    public Optional<SupplierInfo> supplier(long id) {
        return suppliers().stream().filter(s -> s.id() == id).findFirst();
    }

    @Override
    public Optional<ProductInfo> product(long id) {
        return products().stream().filter(p -> p.id() == id).findFirst();
    }
}
