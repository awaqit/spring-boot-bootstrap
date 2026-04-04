package com.alphapaysa.alphapayBootstrap;

import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DemoController {

    @GetMapping("/ping")
    public String test() {
        return "pong!";
    }

    @GetMapping("/echo")
    public String echo(@RequestParam @NotBlank(message = "q is required") String q) {
        return q;
    }

    @GetMapping("/boom")
    public String boom() {
        throw new RuntimeException("boom");
    }

}
