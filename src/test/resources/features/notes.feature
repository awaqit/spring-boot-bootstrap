Feature: Notes management
  Authenticated users can create and list notes.
  All note operations require a valid JWT token.

  Background:
    Given I am an authenticated user

  Scenario: Create a note returns 201 with the saved message
    When I POST to "/notes" with param "message" = "my first note"
    Then the response status is 201
    And the response JSON field "message" is "my first note"

  Scenario: List notes returns all created notes
    When I POST to "/notes" with param "message" = "note one"
    And I POST to "/notes" with param "message" = "note two"
    And I call GET "/notes"
    Then the response status is 200
    And the response JSON array is not empty

  Scenario: Unauthenticated note creation is rejected
    Given I am not authenticated
    When I POST to "/notes" with param "message" = "unauthorized"
    Then the response status is 401
