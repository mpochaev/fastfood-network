package ru.fastfood.purchasing.adapter.web;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ru.fastfood.inventory.application.InventoryService;
import ru.fastfood.purchasing.adapter.integration.SupplierGatewaySimulator;
import ru.fastfood.purchasing.application.PurchasingService;
import ru.fastfood.purchasing.domain.Delivery;
import ru.fastfood.purchasing.domain.DeliveryLine;
import ru.fastfood.shared.DomainException;
import ru.fastfood.web.Web;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

@Controller
@RequestMapping("/purchasing")
public class PurchasingController {

    private final PurchasingService purchasing;
    private final InventoryService inventory;
    private final SupplierGatewaySimulator supplierSimulator;

    public PurchasingController(PurchasingService purchasing, InventoryService inventory,
                                SupplierGatewaySimulator supplierSimulator) {
        this.purchasing = purchasing;
        this.inventory = inventory;
        this.supplierSimulator = supplierSimulator;
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("orders", purchasing.allOrders());
        model.addAttribute("deliveries", purchasing.allDeliveries());
        model.addAttribute("suppliers", purchasing.suppliers());
        model.addAttribute("failNext", supplierSimulator.isFailNext());
        return "purchasing/list";
    }

    @PostMapping("/orders")
    public String create(@RequestParam long supplierId, RedirectAttributes ra) {
        try {
            long id = purchasing.createSupplyOrder(supplierId);
            return "redirect:/purchasing/orders/" + id;
        } catch (DomainException e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/purchasing";
        }
    }

    @GetMapping("/orders/{id}")
    public String order(@PathVariable long id, Model model) {
        model.addAttribute("order", purchasing.order(id));
        model.addAttribute("delivery", purchasing.deliveryOfOrder(id).orElse(null));
        model.addAttribute("products", purchasing.products());
        return "purchasing/order";
    }

    @PostMapping("/orders/{id}/lines")
    public String addLine(@PathVariable long id, @RequestParam long productId, @RequestParam BigDecimal quantity,
                          RedirectAttributes ra) {
        return Web.run(ra, "/purchasing/orders/" + id, null, () -> purchasing.addLine(id, productId, quantity));
    }

    @PostMapping("/orders/{id}/lines/{productId}/remove")
    public String removeLine(@PathVariable long id, @PathVariable long productId, RedirectAttributes ra) {
        return Web.run(ra, "/purchasing/orders/" + id, null, () -> purchasing.removeLine(id, productId));
    }

    @PostMapping("/orders/{id}/send")
    public String send(@PathVariable long id, RedirectAttributes ra) {
        return Web.run(ra, "/purchasing/orders/" + id, "Заказ отправлен поставщику, создано ожидание поставки",
                () -> purchasing.sendSupplyOrder(id));
    }

    @PostMapping("/orders/{id}/response")
    public String response(@PathVariable long id, @RequestParam boolean confirmed, RedirectAttributes ra) {
        String ok = confirmed ? "Поставщик подтвердил заказ" : "Поставщик отказал, ожидаемая поставка отменена";
        return Web.run(ra, "/purchasing/orders/" + id, ok, () -> purchasing.registerSupplierResponse(id, confirmed));
    }

    @PostMapping("/simulator/fail-next")
    public String failNext(RedirectAttributes ra) {
        supplierSimulator.failNextSend();
        ra.addFlashAttribute("message", "Следующая отправка заказа поставщику завершится сбоем");
        return "redirect:/purchasing";
    }

    // ---------- поставки ----------

    @GetMapping("/deliveries/{id}")
    public String delivery(@PathVariable long id, Model model) {
        Delivery delivery = purchasing.delivery(id);
        model.addAttribute("delivery", delivery);
        model.addAttribute("order", purchasing.order(delivery.getSupplyOrderId()));
        model.addAttribute("today", inventory.today());
        return "purchasing/delivery";
    }

    @PostMapping("/deliveries/{id}/dispatch")
    public String dispatch(@PathVariable long id, RedirectAttributes ra) {
        return Web.run(ra, "/purchasing/deliveries/" + id, "Отгрузка записана", () -> purchasing.registerDispatch(id));
    }

    @PostMapping("/deliveries/{id}/arrival")
    public String arrival(@PathVariable long id, RedirectAttributes ra) {
        return Web.run(ra, "/purchasing/deliveries/" + id, "Прибытие записано", () -> purchasing.registerArrival(id));
    }

    @PostMapping("/deliveries/{id}/check")
    public String check(@PathVariable long id, @RequestParam boolean passed,
                        @RequestParam(required = false, defaultValue = "") String comment,
                        @RequestParam Map<String, String> form, RedirectAttributes ra) {
        return Web.run(ra, "/purchasing/deliveries/" + id, "Результат проверки записан", () -> {
            Map<Integer, LocalDate> expiry = new HashMap<>();
            for (DeliveryLine line : purchasing.delivery(id).getLines()) {
                String value = form.get("expiry_" + line.lineNo());
                if (value != null && !value.isBlank()) {
                    expiry.put(line.lineNo(), LocalDate.parse(value));
                }
            }
            purchasing.checkProducts(id, passed, comment, expiry);
        });
    }

    @PostMapping("/deliveries/{id}/accept")
    public String accept(@PathVariable long id, RedirectAttributes ra) {
        return Web.run(ra, "/purchasing/deliveries/" + id, "Поставка принята и оприходована на склад",
                () -> purchasing.acceptProducts(id));
    }

    @PostMapping("/deliveries/{id}/reject")
    public String reject(@PathVariable long id, RedirectAttributes ra) {
        return Web.run(ra, "/purchasing/deliveries/" + id, "Поставка отклонена, запас не изменился",
                () -> purchasing.rejectProducts(id));
    }

    @PostMapping("/deliveries/{id}/return-request")
    public String requestReturn(@PathVariable long id, RedirectAttributes ra) {
        return Web.run(ra, "/purchasing/deliveries/" + id, "Возврат оформлен", () -> purchasing.requestReturn(id));
    }

    @PostMapping("/deliveries/{id}/return-confirm")
    public String confirmReturn(@PathVariable long id, RedirectAttributes ra) {
        return Web.run(ra, "/purchasing/deliveries/" + id, "Возврат подтверждён", () -> purchasing.confirmReturn(id));
    }

    // ---------- дефицит: решение менеджера о закупке ----------

    @GetMapping("/shortages")
    public String shortages(Model model) {
        model.addAttribute("shortages", inventory.shortages());
        model.addAttribute("criticalEvents", inventory.criticalEvents());
        model.addAttribute("suppliers", purchasing.suppliers());
        model.addAttribute("today", inventory.today());
        return "purchasing/shortages";
    }

    @PostMapping("/shortages/order")
    public String orderForShortage(@RequestParam long productId, @RequestParam long supplierId,
                                   @RequestParam BigDecimal quantity, RedirectAttributes ra) {
        try {
            long id = purchasing.createSupplyOrderForShortage(supplierId, productId, quantity);
            ra.addFlashAttribute("message", "Создан черновик заказа поставщику. Проверьте состав и отправьте его.");
            return "redirect:/purchasing/orders/" + id;
        } catch (DomainException e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/purchasing/shortages";
        }
    }
}
