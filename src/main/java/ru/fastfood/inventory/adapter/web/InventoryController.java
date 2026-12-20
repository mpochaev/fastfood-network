package ru.fastfood.inventory.adapter.web;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ru.fastfood.inventory.application.InventoryService;
import ru.fastfood.shared.DomainException;
import ru.fastfood.web.Web;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

@Controller
@RequestMapping("/inventory")
public class InventoryController {

    private final InventoryService inventory;

    public InventoryController(InventoryService inventory) {
        this.inventory = inventory;
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("items", inventory.allItems());
        model.addAttribute("today", inventory.today());
        return "inventory/list";
    }

    @GetMapping("/{productId}")
    public String item(@PathVariable long productId, Model model) {
        model.addAttribute("item", inventory.item(productId));
        model.addAttribute("counts", inventory.countsOf(productId));
        model.addAttribute("journal", inventory.journalOf(productId));
        model.addAttribute("today", inventory.today());
        return "inventory/item";
    }

    @PostMapping("/{productId}/consume")
    public String consume(@PathVariable long productId, @RequestParam BigDecimal quantity, RedirectAttributes ra) {
        return Web.run(ra, "/inventory/" + productId, "Расход зарегистрирован", () -> inventory.consume(productId, quantity));
    }

    @PostMapping("/write-off")
    public String writeOff(RedirectAttributes ra) {
        int changed = inventory.writeOffExpiredAll();
        ra.addFlashAttribute("message", changed == 0 ? "Просроченных партий нет" : "Списана просрочка по продуктам: " + changed);
        return "redirect:/inventory";
    }

    @PostMapping("/{productId}/count")
    public String count(@PathVariable long productId, @RequestParam Map<String, String> form, RedirectAttributes ra) {
        return Web.run(ra, "/inventory/" + productId, "Подсчёт записан, запас не изменён", () -> {
            Map<Integer, BigDecimal> counted = new HashMap<>();
            form.forEach((key, value) -> {
                if (key.startsWith("batch_") && !value.isBlank()) {
                    try {
                        counted.put(Integer.parseInt(key.substring(6)), new BigDecimal(value.replace(',', '.')));
                    } catch (NumberFormatException e) {
                        throw new DomainException("Неверное число: " + value);
                    }
                }
            });
            inventory.takeInventory(productId, counted);
        });
    }

    @PostMapping("/counts/{countId}/adjust")
    public String adjust(@PathVariable long countId, @RequestParam long productId, RedirectAttributes ra) {
        return Web.run(ra, "/inventory/" + productId, "Остаток скорректирован по подсчёту", () -> inventory.adjustInventory(countId));
    }
}
