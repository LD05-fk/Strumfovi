package hr.fer.artconnect.common;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Uključuje zakazane poslove ({@code @Scheduled}). Svaki posao sam određuje postavku kojom se isključuje. */
@Configuration
@EnableScheduling
public class SchedulingConfiguration {
}
