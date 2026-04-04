package com.alphapaysa.alphapayBootstrap.domain;

import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Service
public class DemoNoteService {

    private final DemoNoteRepository repository;

    public DemoNoteService(DemoNoteRepository repository) {
        this.repository = repository;
    }

    public DemoNote save(String message) {
        return repository.save(new DemoNote(message, Instant.now()));
    }

    public List<DemoNote> findAll() {
        return repository.findAll();
    }
}
