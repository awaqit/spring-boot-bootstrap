Feature: Error handling
  The API returns structured JSON error responses for all error conditions.
  Every error response includes a machine-readable "code" field.

  Scenario: Unhandled exception returns 500 with INTERNAL_ERROR code
    Given I am an authenticated user
    When I call GET "/boom"
    Then the response status is 500
    And the response JSON field "code" is "INTERNAL_ERROR"
