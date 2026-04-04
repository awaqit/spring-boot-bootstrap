package com.alphapaysa.alphapayBootstrap.bdd;

import com.alphapaysa.alphapayBootstrap.domain.DemoNoteRepository;
import io.cucumber.java.Before;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Resets database state before each scenario so tests are independent.
 */
public class DatabaseCleanupHooks {

    @Autowired
    DemoNoteRepository noteRepository;

    @Before
    public void cleanDatabase() {
        noteRepository.deleteAll();
    }
}
