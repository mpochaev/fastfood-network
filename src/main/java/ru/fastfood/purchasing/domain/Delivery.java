package ru.fastfood.purchasing.domain;

import ru.fastfood.shared.AggregateRoot;
import ru.fastfood.shared.DomainException;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Агрегат "Поставка" (Delivery). Связан с заказом поставщику через supplyOrderId.
 * Инварианты: приёмка только после проверки прибывшей поставки, принимается или отклоняется вся поставка,
 * отказ поставщика отменяет ожидание только до отгрузки.
 */
public class Delivery extends AggregateRoot {

    private final long id;
    private final long supplyOrderId;
    private DeliveryStatus status;
    private final List<DeliveryLine> lines;
    private Boolean checkPassed;
    private String checkComment;

    private Delivery(long id, long supplyOrderId, DeliveryStatus status, List<DeliveryLine> lines,
                     Boolean checkPassed, String checkComment) {
        this.id = id;
        this.supplyOrderId = supplyOrderId;
        this.status = status;
        this.lines = new ArrayList<>(lines);
        this.checkPassed = checkPassed;
        this.checkComment = checkComment;
    }

    /** ScheduleDelivery -> DeliveryExpected (после отправки заказа). */
    public static Delivery expect(long id, SupplyOrder order) {
        if (order.getStatus() != SupplyOrderStatus.SENT) {
            throw new DomainException("Ожидание поставки создаётся только для отправленного заказа");
        }
        List<DeliveryLine> lines = new ArrayList<>();
        int no = 1;
        for (SupplyOrderLine l : order.getLines()) {
            lines.add(new DeliveryLine(no++, l.productId(), l.productName(), l.quantity(), l.unit(), null));
        }
        return new Delivery(id, order.getId(), DeliveryStatus.EXPECTED, lines, null, null);
    }

    public static Delivery restore(long id, long supplyOrderId, DeliveryStatus status, List<DeliveryLine> lines,
                                   Boolean checkPassed, String checkComment) {
        return new Delivery(id, supplyOrderId, status, lines, checkPassed, checkComment);
    }

    /** CancelExpectedDelivery -> DeliveryCancelled (при отказе поставщика). */
    public void cancel() {
        require(DeliveryStatus.EXPECTED, "Отменить можно только ожидаемую, ещё не отгруженную поставку");
        status = DeliveryStatus.CANCELLED;
    }

    /** RegisterDeliveryDispatch -> DeliveryDispatched */
    public void registerDispatch(boolean supplyOrderConfirmed) {
        require(DeliveryStatus.EXPECTED, "Отгрузку можно записать только для ожидаемой поставки");
        if (!supplyOrderConfirmed) {
            throw new DomainException("Отгрузка регистрируется только для подтверждённой закупки");
        }
        status = DeliveryStatus.DISPATCHED;
    }

    /** RegisterDeliveryArrival -> DeliveryArrived */
    public void registerArrival() {
        require(DeliveryStatus.DISPATCHED, "Прибытие записывается только для отгруженной поставки");
        status = DeliveryStatus.ARRIVED;
    }

    /**
     * CheckProducts -> ProductsChecked.
     * При положительном результате у каждой строки должен быть срок годности не раньше сегодняшней даты.
     */
    public void checkProducts(boolean passed, String comment, Map<Integer, LocalDate> expiryDates, LocalDate today) {
        require(DeliveryStatus.ARRIVED, "Проверить можно только прибывшую поставку");
        if (passed) {
            for (int i = 0; i < lines.size(); i++) {
                DeliveryLine line = lines.get(i);
                LocalDate expiry = expiryDates.get(line.lineNo());
                if (expiry == null) {
                    throw new DomainException("Не указан срок годности для строки " + line.lineNo() + " (" + line.productName() + ")");
                }
                if (expiry.isBefore(today)) {
                    throw new DomainException("Срок годности " + line.productName() + " уже истёк, проверку нельзя считать успешной");
                }
                lines.set(i, line.withExpiryDate(expiry));
            }
        }
        checkPassed = passed;
        checkComment = comment;
        status = DeliveryStatus.CHECKED;
    }

    /** AcceptProducts -> ProductsAccepted */
    public void accept() {
        if (status == DeliveryStatus.ACCEPTED) {
            throw new DomainException("Поставка уже принята, повторная приёмка не выполняется");
        }
        require(DeliveryStatus.CHECKED, "Приёмка возможна только после проверки прибывшей поставки");
        if (!Boolean.TRUE.equals(checkPassed)) {
            throw new DomainException("Проверка отрицательная: поставку можно только отклонить");
        }
        status = DeliveryStatus.ACCEPTED;
        registerEvent(new ProductsAccepted(id, List.copyOf(lines)));
    }

    /** RejectProducts -> ProductsRejected */
    public void reject() {
        require(DeliveryStatus.CHECKED, "Отклонить можно только проверенную поставку");
        status = DeliveryStatus.REJECTED;
    }

    /** RequestReturn -> ReturnRequested */
    public void requestReturn() {
        require(DeliveryStatus.REJECTED, "Возврат оформляется только для отклонённой поставки");
        status = DeliveryStatus.RETURN_REQUESTED;
    }

    /** ConfirmReturn -> ProductsReturned */
    public void confirmReturn() {
        require(DeliveryStatus.RETURN_REQUESTED, "Подтвердить можно только запрошенный возврат");
        status = DeliveryStatus.RETURNED;
    }

    private void require(DeliveryStatus expected, String message) {
        if (status != expected) {
            throw new DomainException(message + " (сейчас: " + status.title() + ")");
        }
    }

    public long getId() { return id; }
    public long getSupplyOrderId() { return supplyOrderId; }
    public DeliveryStatus getStatus() { return status; }
    public List<DeliveryLine> getLines() { return List.copyOf(lines); }
    public Boolean getCheckPassed() { return checkPassed; }
    public String getCheckComment() { return checkComment; }
}
