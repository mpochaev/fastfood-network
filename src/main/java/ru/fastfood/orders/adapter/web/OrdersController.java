package ru.fastfood.orders.adapter.web;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ru.fastfood.orders.application.OrderCommandService;
import ru.fastfood.orders.application.OrderQueryService;
import ru.fastfood.web.Web;

/**
 * Экраны кассира, повара и выдачи. Команды идут в OrderCommandService, просмотр - в OrderQueryService.
 */
@Controller
public class OrdersController {

    private final OrderCommandService commands;
    private final OrderQueryService queries;

    public OrdersController(OrderCommandService commands, OrderQueryService queries) {
        this.commands = commands;
        this.queries = queries;
    }

    @GetMapping("/orders")
    public String list(Model model) {
        model.addAttribute("orders", queries.lastOrders());
        return "orders/list";
    }

    @PostMapping("/orders")
    public String create() {
        long id = commands.createDraft();
        return "redirect:/orders/" + id;
    }

    @GetMapping("/orders/{id}")
    public String order(@PathVariable long id, Model model) {
        model.addAttribute("order", queries.order(id));
        model.addAttribute("menu", queries.menu());
        model.addAttribute("history", queries.historyOf(id));
        return "orders/order";
    }

    @PostMapping("/orders/{id}/items")
    public String addItem(@PathVariable long id, @RequestParam long dishId, @RequestParam int quantity, RedirectAttributes ra) {
        return Web.run(ra, "/orders/" + id, null, () -> commands.addItem(id, dishId, quantity));
    }

    @PostMapping("/orders/{id}/items/{lineNo}/change")
    public String changeItem(@PathVariable long id, @PathVariable int lineNo, @RequestParam int quantity, RedirectAttributes ra) {
        return Web.run(ra, "/orders/" + id, null, () -> commands.changeItem(id, lineNo, quantity));
    }

    @PostMapping("/orders/{id}/items/{lineNo}/remove")
    public String removeItem(@PathVariable long id, @PathVariable int lineNo, RedirectAttributes ra) {
        return Web.run(ra, "/orders/" + id, null, () -> commands.removeItem(id, lineNo));
    }

    @PostMapping("/orders/{id}/place")
    public String place(@PathVariable long id, RedirectAttributes ra) {
        return Web.run(ra, "/orders/" + id, "Заказ передан на кухню", () -> commands.place(id));
    }

    @PostMapping("/orders/{id}/cancel")
    public String cancel(@PathVariable long id, @RequestParam(required = false) String back, RedirectAttributes ra) {
        return Web.run(ra, Web.back(back, "/orders/" + id), "Заказ " + id + " отменён", () -> commands.cancel(id));
    }

    @PostMapping("/orders/{id}/start-cooking")
    public String startCooking(@PathVariable long id, @RequestParam(required = false) String back, RedirectAttributes ra) {
        return Web.run(ra, Web.back(back, "/kitchen"), "Заказ " + id + ": приготовление начато", () -> commands.startCooking(id));
    }

    @PostMapping("/orders/{id}/items/{lineNo}/prepared")
    public String prepared(@PathVariable long id, @PathVariable int lineNo, @RequestParam(required = false) String back,
                           RedirectAttributes ra) {
        return Web.run(ra, Web.back(back, "/kitchen"), null, () -> commands.markDishPrepared(id, lineNo));
    }

    @PostMapping("/orders/{id}/complete")
    public String complete(@PathVariable long id, @RequestParam(required = false) String back, RedirectAttributes ra) {
        return Web.run(ra, Web.back(back, "/pickup"), "Заказ " + id + " выдан посетителю", () -> commands.complete(id));
    }

    @GetMapping("/kitchen")
    public String kitchen(Model model) {
        model.addAttribute("orders", queries.kitchenBoard());
        return "orders/kitchen";
    }

    @GetMapping("/pickup")
    public String pickup(Model model) {
        model.addAttribute("orders", queries.readyForPickup());
        return "orders/pickup";
    }
}
