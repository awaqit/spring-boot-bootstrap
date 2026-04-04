# Security Patterns

**When to use:** Adding endpoints, changing auth rules, reviewing security config, Keycloak setup, JWT claims extraction.

---

## Stack

- Spring Security 6 + OAuth2 Resource Server (JWT)
- Keycloak 26.1 (local dev on `:8180/realms/alphapay`)
- Production IdP configured via `JWT_ISSUER_URI` env var
- Stateless — no sessions, CSRF disabled

---

## Current SecurityConfig summary

```
GET /ping                          → permitAll (liveness probe)
GET /actuator/health/**            → permitAll (Cloud Run health)
/swagger/**, /v3/api-docs/**,
/api-docs/**                       → permitAll (OpenAPI UI)
everything else                    → authenticated()
```

---

## Adding a new public endpoint

```java
// In SecurityConfig.java — add to the requestMatchers chain:
.requestMatchers(HttpMethod.GET, "/v1/public-rates").permitAll()
```

---

## Adding role-based access

Keycloak encodes roles in the JWT. Extract them via a custom `JwtAuthenticationConverter`:

```java
@Bean
public JwtAuthenticationConverter jwtAuthenticationConverter() {
    var converter = new JwtGrantedAuthoritiesConverter();
    // Keycloak puts roles at realm_access.roles or resource_access.<client>.roles
    converter.setAuthoritiesClaimName("realm_access.roles");
    converter.setAuthorityPrefix("ROLE_");

    var jwtConverter = new JwtAuthenticationConverter();
    jwtConverter.setJwtGrantedAuthoritiesConverter(converter);
    return jwtConverter;
}
```

Then use in config:
```java
.oauth2ResourceServer(oauth2 -> oauth2
    .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter())))
```

Secure endpoints:
```java
.requestMatchers(HttpMethod.DELETE, "/v1/payments/**").hasRole("ADMIN")
.requestMatchers("/v1/payments/**").hasAnyRole("USER", "ADMIN")
```

Or use method security:
```java
@EnableMethodSecurity   // in SecurityConfig or a @Configuration class
```
```java
@PreAuthorize("hasRole('ADMIN')")
public void deletePayment(Long id) { ... }
```

---

## Extracting JWT claims in a controller/service

```java
@GetMapping("/v1/payments")
public List<PaymentResponse> myPayments(@AuthenticationPrincipal Jwt jwt) {
    String subject = jwt.getSubject();             // user ID
    String email   = jwt.getClaimAsString("email");
    List<String> roles = jwt.getClaimAsStringList("realm_access.roles");
    return service.findBySubject(subject);
}
```

---

## Local Keycloak — realm: alphapay

```bash
# Get JWT
TOKEN=$(curl -s -X POST \
  http://localhost:8180/realms/alphapay/protocol/openid-connect/token \
  -d "grant_type=password&client_id=alphapay-bootstrap&client_secret=dev-secret&username=dev&password=devpassword" \
  | jq -r .access_token)

curl -H "Authorization: Bearer $TOKEN" http://localhost:8080/echo?q=hello
```

Realm config is in `keycloak/alphapay-realm.json` — auto-imported on `docker compose up`.

---

## Test security patterns

### WebMvcTest (unit, fast)

```java
@WebMvcTest(PaymentController.class)
class PaymentControllerTest {

    @Autowired MockMvc mvc;
    @MockBean JwtDecoder jwtDecoder;          // required — prevents Keycloak lookup
    @MockBean PaymentService paymentService;

    @Test
    void getPayment_authenticated_returns200() throws Exception {
        given(paymentService.findById(1L)).willReturn(sampleResponse());

        mvc.perform(get("/v1/payments/1")
                .with(jwt().jwt(j -> j.subject("user-123").claim("email", "dev@test.com"))))
            .andExpect(status().isOk());
    }

    @Test
    void getPayment_unauthenticated_returns401() throws Exception {
        mvc.perform(get("/v1/payments/1"))
            .andExpect(status().isUnauthorized());
    }
}
```

### SpringBootTest (integration)

```java
@SpringBootTest(webEnvironment = RANDOM_PORT)
@AutoConfigureMockMvc
class PaymentIntegrationTest {

    @Autowired MockMvc mvc;

    @Test
    void createPayment_validRequest_returns201() throws Exception {
        mvc.perform(post("/v1/payments")
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER")))
                .contentType(APPLICATION_JSON)
                .content("""
                    {"reference": "PAY-001", "amount": "100.00", "currency": "SAR"}
                """))
            .andExpect(status().isCreated());
    }
}
```

---

## Secrets — never in code

| Environment | Source |
|---|---|
| Local dev | `application-local.yml` (dummy values only) |
| Cloud Run | `application-cloudrun.yml` via `${sm://secret-name}` |
| Tests | `application-test.yml` (no real secrets needed) |

```yaml
# application-cloudrun.yml
spring:
  datasource:
    username: ${sm://alphapay-db-user}
    password: ${sm://alphapay-db-pass}
```

Creating a new secret:
```bash
echo -n "my-value" | gcloud secrets create my-secret --data-file=- --project=alphapay-dev-001
# Grant access to the runtime SA:
gcloud secrets add-iam-policy-binding my-secret \
  --member="serviceAccount:cloudrun-runtime@alphapay-dev-001.iam.gserviceaccount.com" \
  --role="roles/secretmanager.secretAccessor" --project=alphapay-dev-001
```

---

## Security rules

- CSRF disabled — stateless JWT API, no cookies
- No HTTP Basic, no form login
- All secrets via Secret Manager in GCP — never in env vars or config files
- Never log JWT tokens, passwords, card numbers, or PAN data
- Validate `Authorization` header format before processing — Spring Security handles this
- Scope `permitAll()` to the minimum necessary surface area
