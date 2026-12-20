-- Демонстрационные данные. Даты считаются от дня первого запуска.

insert into suppliers (id, name) values
    (1, 'ООО "Мясной двор"'),
    (2, 'ООО "Овощебаза №1"'),
    (3, 'ООО "Молочный край"'),
    (4, 'ООО "Хлебозавод №3"');

insert into products (id, name, unit) values
    (1, 'Говяжий фарш', 'кг'),
    (2, 'Булочка для бургера', 'шт'),
    (3, 'Картофель', 'кг'),
    (4, 'Сыр чеддер', 'кг'),
    (5, 'Салат айсберг', 'кг'),
    (6, 'Томаты', 'кг'),
    (7, 'Масло фритюрное', 'л');

insert into menu_dishes (id, name, price, available) values
    (1, 'Бургер классический', 290.00, true),
    (2, 'Чизбургер', 320.00, true),
    (3, 'Картофель фри', 140.00, true),
    (4, 'Салат овощной', 190.00, true),
    (5, 'Кола 0,5', 120.00, true),
    (6, 'Молочный коктейль', 210.00, true),
    (7, 'Пирожок вишнёвый', 90.00, false);

-- Запасы и партии
insert into stock_items (product_id, critical_level, version, below_critical) values
    (1, 3, 2, false),
    (2, 50, 1, false),
    (3, 10, 1, false),
    (4, 1, 2, false),
    (5, 3, 1, false),
    (6, 4, 1, false),
    (7, 5, 1, false);

insert into stock_batches (product_id, batch_no, source_key, initial_quantity, quantity, expiry_date, received_date) values
    -- фарш: пример из задания, партии 3 кг и 4 кг с разными сроками
    (1, 1, 'DEMO-1', 3, 3, current_date + 2, current_date - 1),
    (1, 2, 'DEMO-2', 4, 4, current_date + 5, current_date),
    (2, 1, 'DEMO-3', 120, 120, current_date + 3, current_date),
    (3, 1, 'DEMO-4', 25, 25, current_date + 20, current_date - 2),
    -- сыр: одна партия уже просрочена, для списания
    (4, 1, 'DEMO-5', 1.5, 1.5, current_date - 1, current_date - 10),
    (4, 2, 'DEMO-6', 2, 2, current_date + 10, current_date),
    (5, 1, 'DEMO-7', 4, 4, current_date + 4, current_date),
    (6, 1, 'DEMO-8', 6, 6, current_date + 6, current_date),
    (7, 1, 'DEMO-9', 20, 20, current_date + 90, current_date - 5);

-- Закупки для быстрой демонстрации:
-- №1 подтверждена поставщиком, поставка отгружена (можно записать прибытие, проверить и принять)
-- №2 подтверждена, поставка прибыла (можно провести отрицательную проверку и вернуть)
insert into supply_orders (id, supplier_id, status, created_at) values
    (1, 1, 'CONFIRMED', now() - interval '2 day'),
    (2, 2, 'CONFIRMED', now() - interval '1 day');

insert into supply_order_lines (supply_order_id, product_id, product_name, quantity, unit) values
    (1, 1, 'Говяжий фарш', 10, 'кг'),
    (1, 4, 'Сыр чеддер', 3, 'кг'),
    (2, 5, 'Салат айсберг', 5, 'кг'),
    (2, 6, 'Томаты', 8, 'кг');

insert into deliveries (id, supply_order_id, status) values
    (1, 1, 'DISPATCHED'),
    (2, 2, 'ARRIVED');

insert into delivery_lines (delivery_id, line_no, product_id, product_name, quantity, unit) values
    (1, 1, 1, 'Говяжий фарш', 10, 'кг'),
    (1, 2, 4, 'Сыр чеддер', 3, 'кг'),
    (2, 1, 5, 'Салат айсберг', 5, 'кг'),
    (2, 2, 6, 'Томаты', 8, 'кг');

-- Несколько выданных заказов за прошлые дни. Их факты выдачи лежат в outbox
-- и после запуска приложения попадут в ClickHouse.
insert into customer_orders (id, status, created_at, completed_at) values
    (1, 'COMPLETED', now() - interval '2 day 20 minute', now() - interval '2 day'),
    (2, 'COMPLETED', now() - interval '1 day 30 minute', now() - interval '1 day'),
    (3, 'COMPLETED', now() - interval '1 day 15 minute', now() - interval '1 day' + interval '5 minute'),
    (4, 'CANCELLED', now() - interval '1 day', null);

insert into customer_order_items (order_id, line_no, dish_id, dish_name, price, quantity, prepared) values
    (1, 1, 1, 'Бургер классический', 290.00, 2, true),
    (1, 2, 5, 'Кола 0,5', 120.00, 2, true),
    (2, 1, 2, 'Чизбургер', 320.00, 1, true),
    (2, 2, 3, 'Картофель фри', 140.00, 1, true),
    (3, 1, 4, 'Салат овощной', 190.00, 1, true),
    (4, 1, 6, 'Молочный коктейль', 210.00, 1, false);

insert into order_history (order_id, status, description, created_at) values
    (1, 'COMPLETED', 'Заказ выдан посетителю (демо-данные)', now() - interval '2 day'),
    (2, 'COMPLETED', 'Заказ выдан посетителю (демо-данные)', now() - interval '1 day'),
    (3, 'COMPLETED', 'Заказ выдан посетителю (демо-данные)', now() - interval '1 day' + interval '5 minute'),
    (4, 'CANCELLED', 'Заказ отменён (демо-данные)', now() - interval '1 day');

insert into outbox_events (event_type, aggregate_id, payload, created_at)
select 'CustomerOrderCompleted',
       o.id::text,
       json_build_object(
               'orderId', o.id,
               'completedAt', to_char(o.completed_at at time zone 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS.MS"Z"'),
               'total', (select sum(i.price * i.quantity) from customer_order_items i where i.order_id = o.id)::text
       )::text,
       o.completed_at
from customer_orders o
where o.status = 'COMPLETED'
order by o.id;

select setval('supply_order_seq', 2);
select setval('delivery_seq', 2);
select setval('customer_order_seq', 4);
