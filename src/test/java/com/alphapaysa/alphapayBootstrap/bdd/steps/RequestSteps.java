package com.alphapaysa.alphapayBootstrap.bdd.steps;

import com.alphapaysa.alphapayBootstrap.bdd.ScenarioContext;
import io.cucumber.java.en.When;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

public class RequestSteps {

    @Autowired MockMvc mockMvc;
    @Autowired ScenarioContext ctx;

    @When("I call GET {string}")
    public void iCallGet(String url) throws Exception {
        ctx.setLastResult(mockMvc.perform(withAuth(get(url))));
    }

    @When("I POST to {string} with param {string} = {string}")
    public void iPost(String url, String param, String value) throws Exception {
        ctx.setLastResult(mockMvc.perform(withAuth(post(url).param(param, value))));
    }

    private MockHttpServletRequestBuilder withAuth(MockHttpServletRequestBuilder req) {
        return ctx.isAuthenticated() ? req.with(jwt()) : req;
    }
}
