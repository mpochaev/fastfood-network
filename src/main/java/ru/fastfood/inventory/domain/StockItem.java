package ru.fastfood.inventory.domain;

import ru.fastfood.inventory.domain.InventoryEvents.CriticalStockLevelReached;
import ru.fastfood.inventory.domain.InventoryEvents.InventoryAdjusted;
import ru.fastfood.inventory.domain.InventoryEvents.InventoryTaken;
import ru.fastfood.inventory.domain.InventoryEvents.ProductsWrittenOff;
import ru.fastfood.inventory.domain.InventoryEvents.StockConsumed;
import ru.fastfood.inventory.domain.InventoryEvents.StockReceived;
import ru.fastfood.shared.AggregateRoot;
import ru.fastfood.shared.DomainException;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;
import java.util.TreeMap;

/**
 * Агрегат "Запас продукта" (StockItem) с партиями StockBatch.
 * Инварианты: расход по FEFO, остаток не меньше нуля, просроченные партии недоступны,
 * повторное поступление по одной строке поставки не дублируется,
 * корректировка применяется только если запас не менялся после подсчёта (версия).
 */
public class StockItem extends AggregateRoot {

    private final long productId;
    private final String productName;
    private final String unit;
    private final BigDecimal criticalLevel;
    private long version;
    private boolean belowCritical;
    private final List<StockBatch> batches;

    public StockItem(long productId, String productName, String unit, BigDecimal criticalLevel,
                     long version, boolean belowCritical, List<StockBatch> batches) {
        this.productId = productId;
        this.productName = productName;
        this.unit = unit;
        this.criticalLevel = criticalLevel;
        this.version = version;
        this.belowCritical = belowCritical;
        this.batches = new ArrayList<>(batches);
    }

    /** Пригодный запас: непросроченные партии. */
    public BigDecimal availableQuantity(LocalDate today) {
        return batches.stream()
                .filter(b -> b.isUsable(today))
                .map(StockBatch::getQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Учётный остаток: всё, что физически числится, включая просрочку до списания. */
    public BigDecimal totalQuantity() {
        return batches.stream().map(StockBatch::getQuantity).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public boolean isBelowCritical(LocalDate today) {
        return availableQuantity(today).compareTo(criticalLevel) < 0;
    }

    /**
     * ReceiveStock -> StockReceived.
     *
     * @return false, если эта строка поставки уже была оприходована (повтор игнорируется)
     */
    public boolean receive(String sourceKey, BigDecimal quantity, LocalDate expiryDate, LocalDate today) {
        if (quantity == null || quantity.signum() <= 0) {
            throw new DomainException("Количество поступления должно быть больше нуля");
        }
        if (expiryDate == null) {
            throw new DomainException("У поступления должен быть срок годности");
        }
        boolean alreadyReceived = batches.stream().anyMatch(b -> sourceKey.equals(b.getSourceKey()));
        if (alreadyReceived) {
            return false;
        }
        int batchNo = batches.stream().mapToInt(StockBatch::getBatchNo).max().orElse(0) + 1;
        batches.add(new StockBatch(batchNo, sourceKey, quantity, quantity, expiryDate, today));
        version++;
        registerEvent(new StockReceived(productId, batchNo, quantity, sourceKey));
        if (!isBelowCritical(today)) {
            belowCritical = false;
        }
        return true;
    }

    /**
     * ConsumeStock -> StockConsumed. Сначала берутся партии с ближайшим сроком годности (FEFO).
     * Если пригодного запаса не хватает, расход отклоняется целиком без частичных изменений.
     */
    public void consume(BigDecimal quantity, LocalDate today) {
        if (quantity == null || quantity.signum() <= 0) {
            throw new DomainException("Расход должен быть больше нуля");
        }
        BigDecimal available = availableQuantity(today);
        if (quantity.compareTo(available) > 0) {
            throw new DomainException("Недостаточно пригодного запаса " + productName
                    + ": доступно " + available.stripTrailingZeros().toPlainString() + " " + unit
                    + ", запрошено " + quantity.stripTrailingZeros().toPlainString());
        }
        List<StockBatch> fefo = batches.stream()
                .filter(b -> b.isUsable(today))
                .sorted(Comparator.comparing(StockBatch::getExpiryDate)
                        .thenComparing(StockBatch::getBatchNo))
                .toList();
        BigDecimal rest = quantity;
        StringJoiner taken = new StringJoiner(", ");
        for (StockBatch batch : fefo) {
            if (rest.signum() == 0) {
                break;
            }
            BigDecimal part = batch.getQuantity().min(rest);
            batch.take(part);
            rest = rest.subtract(part);
            taken.add("партия " + batch.getBatchNo() + ": "
                    + part.stripTrailingZeros().toPlainString());
        }
        version++;
        registerEvent(new StockConsumed(productId, quantity, taken.toString()));
        checkCriticalLevel(today);
    }

    /**
     * WriteOffExpiredProducts -> ProductsWrittenOff. Списываются партии, срок которых закончился до сегодняшней даты.
     *
     * @return списанное количество (0, если нечего списывать)
     */
    public BigDecimal writeOffExpired(LocalDate today) {
        BigDecimal total = BigDecimal.ZERO;
        StringJoiner written = new StringJoiner(", ");
        for (StockBatch batch : batches) {
            if (batch.isExpired(today) && batch.getQuantity().signum() > 0) {
                total = total.add(batch.getQuantity());
                written.add("партия " + batch.getBatchNo() + ": " + batch.getQuantity().stripTrailingZeros().toPlainString());
                batch.setQuantity(BigDecimal.ZERO);
            }
        }
        if (total.signum() == 0) {
            return total;
        }
        version++;
        registerEvent(new ProductsWrittenOff(productId, total, written.toString()));
        checkCriticalLevel(today);
        return total;
    }

    /**
     * TakeInventory -> InventoryTaken. Фиксирует фактическое количество по каждой непустой партии.
     * Запас при этом не меняется.
     */
    public InventoryCount takeInventory(long countId, Map<Integer, BigDecimal> counted, Instant now) {
        Map<Integer, BigDecimal> result = new HashMap<>();
        for (StockBatch batch : batches) {
            if (batch.getQuantity().signum() == 0) {
                continue;
            }
            BigDecimal value = counted.get(batch.getBatchNo());
            if (value == null) {
                throw new DomainException("Не указано количество для партии " + batch.getBatchNo());
            }
            if (value.signum() < 0) {
                throw new DomainException("Подсчитанное количество не может быть отрицательным");
            }
            result.put(batch.getBatchNo(), value);
        }
        if (result.isEmpty()) {
            throw new DomainException("Нет партий для подсчёта");
        }
        registerEvent(new InventoryTaken(productId, countId, version));
        return new InventoryCount(countId, productId, version, result, now, false);
    }

    /** Подсчёт ещё можно применить: корректировки не было и запас с тех пор не менялся. */
    public boolean isActual(InventoryCount count) {
        return !count.isApplied() && count.getStockVersion() == version;
    }

    /** Модель чтения "Расхождения по партиям": подсчитанное количество минус учётное. */
    public Map<Integer, BigDecimal> differences(InventoryCount count) {
        Map<Integer, BigDecimal> result = new TreeMap<>();
        for (StockBatch batch : batches) {
            BigDecimal value = count.getCounted().get(batch.getBatchNo());
            if (value != null) {
                result.put(batch.getBatchNo(), value.subtract(batch.getQuantity()));
            }
        }
        return result;
    }

    /**
     * AdjustInventory -> InventoryAdjusted. Если после подсчёта были движения запаса,
     * версия не совпадёт и корректировка будет отклонена: нужен новый подсчёт.
     */
    public void adjust(InventoryCount count, LocalDate today) {
        if (count.getProductId() != productId) {
            throw new DomainException("Подсчёт относится к другому продукту");
        }
        if (count.isApplied()) {
            throw new DomainException("Корректировка по этому подсчёту уже применена");
        }
        if (count.getStockVersion() != version) {
            throw new DomainException("После подсчёта были движения запаса - нужен новый подсчёт");
        }
        BigDecimal before = totalQuantity();
        for (StockBatch batch : batches) {
            BigDecimal value = count.getCounted().get(batch.getBatchNo());
            if (value != null) {
                batch.setQuantity(value);
            }
        }
        count.markApplied();
        version++;
        registerEvent(new InventoryAdjusted(productId, count.getId(), totalQuantity().subtract(before)));
        checkCriticalLevel(today);
    }

    /**
     * CriticalStockLevelReached публикуется один раз при переходе ниже порога.
     * Пока запас не поднимется выше порога, повторного события нет.
     */
    private void checkCriticalLevel(LocalDate today) {
        if (isBelowCritical(today)) {
            if (!belowCritical) {
                belowCritical = true;
                registerEvent(new CriticalStockLevelReached(productId, availableQuantity(today), criticalLevel));
            }
        } else {
            belowCritical = false;
        }
    }

    public long getProductId() { return productId; }
    public String getProductName() { return productName; }
    public String getUnit() { return unit; }
    public BigDecimal getCriticalLevel() { return criticalLevel; }
    public long getVersion() { return version; }
    public boolean isBelowCriticalFlag() { return belowCritical; }
    public List<StockBatch> getBatches() { return List.copyOf(batches); }
}
