package com.alphapaysa.alphapayBootstrap.bdd.steps;

import com.alphapaysa.alphapayBootstrap.bdd.ScenarioContext;
import io.cucumber.java.en.Then;
import org.springframework.beans.factory.annotation.Autowired;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

public class ResponseSteps {

    @Autowired ScenarioContext ctx;

    @Then("the response status is {int}")
    public void responseStatusIs(int status) throws Exception {
        ctx.getLastResult().andExpect(status().is(status));
    }

    @Then("the response body is {string}")
    public void responseBodyIs(String body) throws Exception {
        ctx.getLastResult().andExpect(content().string(body));
    }

    @Then("the response JSON field {string} is {string}")
    public void jsonFieldIs(String field, String value) throws Exception {
        ctx.getLastResult().andExpect(jsonPath("$." + field).value(value));
    }

    @Then("the response JSON array is not empty")
    public void jsonArrayNotEmpty() throws Exception {
        ctx.getLastResult().andExpect(jsonPath("$").isArray());
    }
}
