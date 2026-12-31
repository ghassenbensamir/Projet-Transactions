package tn.markethub.shared;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class SharedConfiguration {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}

