package com.alphapaysa.alphapayBootstrap.api;

import com.alphapaysa.alphapayBootstrap.domain.DemoNote;
import com.alphapaysa.alphapayBootstrap.domain.DemoNoteService;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class DemoController {

    private final DemoNoteService demoNoteService;

    public DemoController(DemoNoteService demoNoteService) {
        this.demoNoteService = demoNoteService;
    }

    @GetMapping("/ping")
    public String ping() {
        return "pong!";
    }

    @GetMapping("/echo")
    public String echo(@RequestParam @NotBlank(message = "q is required") String q) {
        return q;
    }

    @GetMapping("/notes")
    public List<DemoNote> listNotes() {
        return demoNoteService.findAll();
    }

    @PostMapping("/notes")
    @ResponseStatus(HttpStatus.CREATED)
    public DemoNote createNote(@RequestParam @NotBlank(message = "message is required") String message) {
        return demoNoteService.save(message);
    }

    @GetMapping("/boom")
    public String boom() {
        throw new RuntimeException("boom");
    }
}
