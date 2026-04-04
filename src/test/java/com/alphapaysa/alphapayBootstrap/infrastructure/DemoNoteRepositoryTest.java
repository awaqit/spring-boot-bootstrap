package com.alphapaysa.alphapayBootstrap.infrastructure;

import com.alphapaysa.alphapayBootstrap.domain.DemoNote;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;



import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
@DataJpaTest(properties = {
        "spring.flyway.enabled=true",
        "spring.flyway.locations=classpath:db/migration",
        "spring.flyway.clean-disabled=false",   // optional (debug only)
        "logging.level.org.flywaydb=DEBUG"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class DemoNoteRepositoryTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16")
            .withDatabaseName("demo")
            .withUsername("demo")
            .withPassword("demo");

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", postgres::getJdbcUrl);
        r.add("spring.datasource.username", postgres::getUsername);
        r.add("spring.datasource.password", postgres::getPassword);
        System.out.println("---------------");
        System.out.println("JDBC=" + postgres.getJdbcUrl());
        System.out.println("---------------");

        // ✅ Force Flyway to the SAME container DB
        r.add("spring.flyway.url", postgres::getJdbcUrl);
        r.add("spring.flyway.user", postgres::getUsername);
        r.add("spring.flyway.password", postgres::getPassword);
        r.add("spring.flyway.enabled", () -> true);
        r.add("spring.flyway.locations", () -> "classpath:db/migration");
        r.add("spring.jpa.hibernate.ddl-auto", () -> "none");
        // Optional but helpful: ensure Flyway runs before Hibernate validation
        r.add("logging.level.org.flywaydb", () -> "DEBUG");
    }

    @Autowired
    DemoNoteRepository repo;

    @Test
    void savesAndReads() {
        DemoNote saved = repo.save(new DemoNote("hello", Instant.now()));
        assertThat(saved.getId()).isNotNull();

        var all = repo.findAll();
        assertThat(all).isNotEmpty();
    }
}
