package com.alphapaysa.alphapayBootstrap.bdd.steps;

import com.alphapaysa.alphapayBootstrap.bdd.ScenarioContext;
import io.cucumber.java.en.Given;
import org.springframework.beans.factory.annotation.Autowired;

public class CommonSteps {

    @Autowired ScenarioContext ctx;

    @Given("I am an authenticated user")
    public void iAmAuthenticated() {
        ctx.setAuthenticated(true);
    }

    @Given("I am not authenticated")
    public void iAmNotAuthenticated() {
        ctx.setAuthenticated(false);
    }
}
