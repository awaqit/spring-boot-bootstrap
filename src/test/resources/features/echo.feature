Feature: Echo endpoint
  The /echo endpoint reflects the query parameter back to the caller.
  It requires a valid JWT token to prevent unauthenticated use.

  Scenario: Unauthenticated request is rejected with 401
    Given I am not authenticated
    When I call GET "/echo?q=hello"
    Then the response status is 401

  Scenario: Authenticated request returns the query value
    Given I am an authenticated user
    When I call GET "/echo?q=hello"
    Then the response status is 200
    And the response body is "hello"
