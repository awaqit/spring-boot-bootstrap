Feature: Health check
  The /ping endpoint is a public liveness probe.
  It must be accessible without authentication so that
  load balancers and infrastructure monitoring can use it.

  Scenario: Public ping returns pong without authentication
    Given I am not authenticated
    When I call GET "/ping"
    Then the response status is 200
    And the response body is "pong!"

  Scenario: Public ping returns pong even when authenticated
    Given I am an authenticated user
    When I call GET "/ping"
    Then the response status is 200
    And the response body is "pong!"
