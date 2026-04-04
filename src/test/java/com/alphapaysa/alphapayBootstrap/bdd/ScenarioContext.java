package com.alphapaysa.alphapayBootstrap.bdd;

import io.cucumber.spring.ScenarioScope;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Shared state for a single Cucumber scenario.
 * A fresh instance is created per scenario and torn down after it completes.
 * Use this — never instance fields on step classes — to share state between steps.
 */
@Component
@ScenarioScope
public class ScenarioContext {

    private ResultActions lastResult;
    private boolean authenticated = false;

    public ResultActions getLastResult() { return lastResult; }
    public void setLastResult(ResultActions result) { this.lastResult = result; }

    public boolean isAuthenticated() { return authenticated; }
    public void setAuthenticated(boolean authenticated) { this.authenticated = authenticated; }
}
