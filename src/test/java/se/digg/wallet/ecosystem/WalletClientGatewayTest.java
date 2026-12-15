// SPDX-FileCopyrightText: 2026 Digg - Agency for Digital Government
//
// SPDX-License-Identifier: EUPL-1.2

package se.digg.wallet.ecosystem;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.blankOrNullString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.instanceOf;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.fail;

import com.nimbusds.jose.Algorithm;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.gen.ECKeyGenerator;
import com.nimbusds.jwt.SignedJWT;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

public class WalletClientGatewayTest {

  private static final WalletClientGatewayClient walletClientGateway =
      new WalletClientGatewayClient();
  private static String session;

  @BeforeAll
  static void beforeAll() throws Exception {
    session = walletClientGateway.createSession();
  }

  @Test
  @DisabledIfEnvironmentVariable(
      named = "DIGG_WALLET_ECOSYSTEM_SKIP_TESTS_FOR_WALLET_CLIENT_GATEWAY_ACTUATOR",
      matches = "true")
  void actuator_is_not_reachable_through_the_ingress() {
    // Actuator is served only on the internal management port.
    walletClientGateway.tryGetHealth()
        .then()
        .assertThat().statusCode(not(equalTo(200)));
  }

  @ParameterizedTest
  @CsvSource({
      "Android, 2.0.0, 6, true",
      "iOS, 2.0.0, 6, false"
  })
  @DisabledIfEnvironmentVariable(
      named = "DIGG_WALLET_ECOSYSTEM_WALLET_CLIENT_GATEWAY_LOCAL_FEATURE_FLAGS_TESTING_ENABLED",
      matches = "(?i)false")
  void getClientConfig_shouldReturnTargetedFeatureFlags(String os, String version,
      int expectedCacheGenerationValue, boolean expectedExampleValue) {
    walletClientGateway.tryGetClientConfig(os, version).then()
        .assertThat().statusCode(200)
        .and().body("cacheGeneration", equalTo(expectedCacheGenerationValue))
        .and().body("features.example", equalTo(expectedExampleValue));
  }

  @Test
  @DisabledIfEnvironmentVariable(
      named = "DIGG_WALLET_ECOSYSTEM_WALLET_CLIENT_GATEWAY_LOCAL_FEATURE_FLAGS_TESTING_ENABLED",
      matches = "(?i)false")
  void getMaintenanceWindow_whenNoMaintenance_shouldReturnNoContent() {
    walletClientGateway.tryGetMaintenanceWindow().then()
        .assertThat().statusCode(204);
  }

  @Test
  void createAccount_should_return_accountId() throws Exception {
    var ecKey = generateKey();
    var accountRequestBody = stubAccountV0Request(ecKey);
    var accountId = walletClientGateway.createAccount(accountRequestBody);
    assertThat("accountId should be UUID", UUID.fromString(accountId), instanceOf(UUID.class));
  }

  @Test
  void v1_challenge_response_gives_session_that_authorizes_requests() throws Exception {
    var sessionV1 = walletClientGateway.createSessionV1();

    walletClientGateway.getLoteProviders(sessionV1)
        .then().assertThat()
        .statusCode(200);
  }

  @Test
  void v1_challenge_response_rejects_challenge_signed_the_v0_way() throws Exception {
    var challenge = walletClientGateway.startChallenge();
    var v0Jwt = WalletClientGatewayClient.createSignedJwt(challenge.deviceKey(), challenge.nonce());

    walletClientGateway.respondToChallengeV1(v0Jwt)
        .then().assertThat()
        .statusCode(401);
  }

  @Test
  void v1_challenge_response_rejects_challenge_for_another_audience() throws Exception {
    var challenge = walletClientGateway.startChallenge();
    var jwt = WalletClientGatewayClient.createSignedJwtV1(challenge, "https://other.example");

    walletClientGateway.respondToChallengeV1(jwt)
        .then().assertThat()
        .statusCode(401);
  }

  @Disabled
  void saveDeviceState() {
    var request = """
        {
          "deviceKey": {
            "kty": "EC",
            "kid": "%s",
            "alg": null,
            "use": null,
            "crv": "P-256",
            "x": "1fH0eqXgMMwCIafNaDc1axdCjLlw7zpTLvLWjpPvhEc",
            "y": "5qOejJs7BK-jLingaUTEhBrzP_YPyHfptS5yWE98I40"
          },
          "ttl": "P30D"
        }""".formatted(UUID.randomUUID().toString());

    walletClientGateway.saveDeviceState(session, request)
        .then()
        .assertThat()
        .statusCode(201);
  }

  @Disabled
  void malformedJwsInOuterRequest() {
    var request = """
        {
          "outerRequestJws": "malformed-outer-request-jws",
          "clientId": "%s",
          "stateJws": "the-state-jws"
        }""".formatted(UUID.randomUUID().toString());

    walletClientGateway.createHsmRequest(session, request)
        .then()
        .assertThat()
        .statusCode(500);
  }

  @Disabled
  void nonExistingHsmResultReturnsAccepted() {
    var nonExistingId = UUID.randomUUID().toString();
    walletClientGateway.getAsyncHsmResult(session, nonExistingId)
        .then()
        .assertThat()
        .statusCode(202);
  }

  @ParameterizedTest
  @ValueSource(strings = "the-nonce-value")
  @NullAndEmptySource
  void serves_key_attestation(String nonce) {
    var ecKey = generateKey();
    var jwt = walletClientGateway.createKeyAttestation(session, ecKey, nonce);
    assertDoesNotThrow(() -> SignedJWT.parse(jwt),
        "The Key Attestation result JWT could not be parsed");
  }

  @Test
  void serves_wallet_instance_attestation() {
    var ecKey = generateKey();
    var jwt = walletClientGateway.createWalletInstanceAttestation(session, ecKey);
    assertDoesNotThrow(() -> SignedJWT.parse(jwt),
        "The Wallet Instance Attestation result JWT could not be parsed");
  }

  @Test
  void every_lote_provider_has_an_id_and_url() {
    walletClientGateway.getLoteProviders(session)
        .then().assertThat()
        .statusCode(200)
        .and().body("items", not(empty()))
        .and().body("items.id", everyItem(not(blankOrNullString())))
        .and().body("items.url", everyItem(not(blankOrNullString())));
  }

  @ParameterizedTest
  @MethodSource("loteProviderUrls")
  void serves_valid_lote_provider_urls(String url) {
    assertDoesNotThrow(() -> URI.create(url).toURL());
  }

  private static List<String> loteProviderUrls() {
    return walletClientGateway.getLoteProviders(session)
        .then().assertThat().statusCode(200)
        .extract().body().jsonPath().getList("items.url", String.class);
  }

  @Test
  void client_log_creation_responds_with_empty_body() {
    walletClientGateway.createClientLog(session, "INFO", "wallet-ecosystem test")
        .then().assertThat().statusCode(204)
        .and().assertThat().body(blankOrNullString());
  }

  static ECKey generateKey() {
    try {
      return new ECKeyGenerator(Curve.P_256)
          .keyID(UUID.randomUUID().toString())
          .algorithm(Algorithm.NONE)
          .keyUse(KeyUse.SIGNATURE)
          .generate();
    } catch (Exception e) {
      fail("Unable to generate key");
      return null;
    }
  }

  private static String stubAccountV0Request(ECKey ecKey) {
    return """
        {
          "deviceKey": %s
        }""".formatted(ecKey.toPublicJWK().toJSONString());
  }
}
