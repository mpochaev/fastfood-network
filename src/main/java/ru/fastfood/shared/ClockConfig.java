package ru.fastfood.shared;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
public class ClockConfig {

    @Bean
    public RestaurantClock restaurantClock(@Value("${fastfood.timezone}") String timezone) {
        return new RestaurantClock(Clock.system(ZoneId.of(timezone)));
    }
}
