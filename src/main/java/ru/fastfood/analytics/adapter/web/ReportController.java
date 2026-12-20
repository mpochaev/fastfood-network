package ru.fastfood.analytics.adapter.web;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ru.fastfood.analytics.adapter.clickhouse.AnalyticsUnavailableException;
import ru.fastfood.analytics.application.CompletedOrdersProjection;
import ru.fastfood.analytics.application.CompletedOrdersStatsQuery;
import ru.fastfood.shared.DomainException;
import ru.fastfood.shared.RestaurantClock;
import ru.fastfood.shared.outbox.OutboxRelay;
import ru.fastfood.shared.outbox.OutboxStore;

import java.time.LocalDate;

/**
 * Отчёт по выданным заказам (данные из ClickHouse) и состояние синхронизации.
 */
@Controller
public class ReportController {

    private final CompletedOrdersStatsQuery statsQuery;
    private final CompletedOrdersProjection projection;
    private final OutboxRelay relay;
    private final OutboxStore outbox;
    private final RestaurantClock clock;

    public ReportController(CompletedOrdersStatsQuery statsQuery, CompletedOrdersProjection projection,
                            OutboxRelay relay, OutboxStore outbox, RestaurantClock clock) {
        this.statsQuery = statsQuery;
        this.projection = projection;
        this.relay = relay;
        this.outbox = outbox;
        this.clock = clock;
    }

    @GetMapping("/report")
    public String report(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                         Model model) {
        LocalDate today = clock.today();
        LocalDate periodFrom = from == null ? today.minusDays(7) : from;
        LocalDate periodTo = to == null ? today : to;
        model.addAttribute("from", periodFrom);
        model.addAttribute("to", periodTo);
        model.addAttribute("zone", clock.zone());
        try {
            model.addAttribute("stats", statsQuery.handle(periodFrom, periodTo));
        } catch (AnalyticsUnavailableException | DomainException e) {
            model.addAttribute("reportError", e.getMessage());
        }
        model.addAttribute("pending", outbox.countPending());
        model.addAttribute("lastFailed", outbox.lastFailed().orElse(null));
        model.addAttribute("outboxMessages", outbox.findLast(10));
        return "report/report";
    }

    @PostMapping("/report/process")
    public String process(RedirectAttributes ra) {
        int processed = relay.processPending();
        ra.addFlashAttribute("message", "Обработано сообщений outbox: " + processed);
        return "redirect:/report";
    }

    @PostMapping("/report/reprocess")
    public String reprocess(RedirectAttributes ra) {
        int reset = projection.reprocessAll();
        int processed = relay.processPending();
        ra.addFlashAttribute("message", "Повторно обработано сообщений: " + processed + " из " + reset
                + ". Итоги отчёта не должны измениться.");
        return "redirect:/report";
    }

    @PostMapping("/report/rebuild")
    public String rebuild(RedirectAttributes ra) {
        try {
            projection.rebuild();
            int processed = relay.processPending();
            ra.addFlashAttribute("message", "Модель чтения пересобрана из outbox, загружено строк: " + processed);
        } catch (AnalyticsUnavailableException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/report";
    }
}
