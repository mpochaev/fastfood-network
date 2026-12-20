package ru.fastfood.inventory.adapter.scheduling;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import ru.fastfood.inventory.application.InventoryService;

/**
 * "Ежедневный запуск" из модели: списание просрочки каждую ночь по времени ресторана.
 */
@Component
public class ExpiryWriteOffJob {

    private final InventoryService inventory;

    public ExpiryWriteOffJob(InventoryService inventory) {
        this.inventory = inventory;
    }

    @Scheduled(cron = "0 5 0 * * *", zone = "${fastfood.timezone}")
    public void run() {
        inventory.writeOffExpiredAll();
    }
}
