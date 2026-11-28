package com.example.seathold.catalog.shared;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

@Configuration
@EnableJpaAuditing // this populates audit fields when on all your entities when they are created or updated
public class CatalogAuditConfig {
}
