package ru.fastfood.architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * Проверка заявленных свойств архитектуры (гексагональная архитектура, границы контекстов, CQRS).
 */
@AnalyzeClasses(packages = "ru.fastfood", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    // ---------- гексагональная архитектура ----------

    @ArchTest
    static final ArchRule domainDoesNotDependOnFrameworksOrOuterLayers = noClasses()
            .that().resideInAPackage("..domain..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "org.springframework..", "java.sql..", "javax.sql..", "java.net..",
                    "..application..", "..adapter..", "..outbox..", "..web..")
            .because("доменная модель не знает о БД, вебе и Spring");

    @ArchTest
    static final ArchRule applicationDoesNotDependOnAdapters = noClasses()
            .that().resideInAPackage("..application..")
            .should().dependOnClassesThat().resideInAnyPackage("..adapter..", "..web..")
            .because("прикладной слой обращается к внешнему миру только через порты");

    @ArchTest
    static final ArchRule applicationDoesNotUseJdbcOrHttp = noClasses()
            .that().resideInAPackage("..application..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "org.springframework.jdbc..", "java.sql..", "java.net.http..", "com.fasterxml.jackson..")
            .because("технологии хранения и обмена находятся в адаптерах");

    // ---------- границы контекстов ----------

    @ArchTest
    static final ArchRule ordersIsIndependent = noClasses()
            .that().resideInAPackage("ru.fastfood.orders..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "ru.fastfood.purchasing..", "ru.fastfood.inventory..", "ru.fastfood.analytics..");

    @ArchTest
    static final ArchRule inventoryDoesNotKnowPurchasingOrOrders = noClasses()
            .that().resideInAPackage("ru.fastfood.inventory..")
            .should().dependOnClassesThat().resideInAnyPackage("ru.fastfood.purchasing..", "ru.fastfood.orders..");

    @ArchTest
    static final ArchRule purchasingCoreUsesInventoryOnlyThroughPort = noClasses()
            .that().resideInAnyPackage("ru.fastfood.purchasing.domain..", "ru.fastfood.purchasing.application..")
            .should().dependOnClassesThat().resideInAPackage("ru.fastfood.inventory..")
            .because("оприходование вызывается через порт StockReceiver, реализацию даёт адаптер");

    // ---------- CQRS ----------

    @ArchTest
    static final ArchRule analyticsQueryReadsOnlyReadModel = noClasses()
            .that().haveSimpleName("CompletedOrdersStatsQuery")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "ru.fastfood.orders..", "ru.fastfood.shared.outbox..", "org.springframework.jdbc..")
            .because("аналитический запрос читает только модель чтения в ClickHouse");

    @ArchTest
    static final ArchRule analyticsDoesNotUseWriteModel = noClasses()
            .that().resideInAPackage("ru.fastfood.analytics..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "ru.fastfood.orders..", "ru.fastfood.purchasing..", "ru.fastfood.inventory..")
            .because("модель чтения получает данные только из сообщений outbox");

    @ArchTest
    static final ArchRule writeSideDoesNotTouchClickHouse = noClasses()
            .that().resideInAnyPackage("ru.fastfood.orders..", "ru.fastfood.purchasing..", "ru.fastfood.inventory..")
            .should().dependOnClassesThat().resideInAPackage("ru.fastfood.analytics..")
            .because("команды работают только с PostgreSQL");
}
