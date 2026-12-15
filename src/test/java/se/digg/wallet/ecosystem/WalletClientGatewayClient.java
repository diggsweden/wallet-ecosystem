// SPDX-FileCopyrightText: 2026 Digg - Agency for Digital Government
//
// SPDX-License-Identifier: EUPL-1.2

package se.digg.wallet.ecosystem;

import static org.hamcrest.Matchers.blankOrNullString;
import static org.hamcrest.Matchers.not;
import static se.digg.wallet.ecosystem.RestAssuredSugar.given;

import com.nimbusds.jose.Algorithm;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.gen.ECKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import java.net.URI;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.ObjectMapper;

public class WalletClientGatewayClient {

  private final URI base = ServiceIdentifier.WALLET_CLIENT_GATEWAY.getResourceRoot();
  private static final String API_KEY = Property.WALLET_CLIENT_GATEWAY_API_KEY.getValue();

  public Response tryGetHealth() {
    return given()
        .when()
        .get(base.resolve("actuator/health"));
  }

  public Response tryGetClientConfig(String deviceOs, String appVersion) {
    return given()
        .when()
        .header("X-API-KEY", API_KEY)
        .header("Wallet-Device-OS", deviceOs)
        .header("Wallet-App-Version", appVersion)
        .get(base.resolve("util/v0/client-configs"));
  }

  public Response createClientLog(String sessionId, String level, String message) {
    Map<String, Object> body = new HashMap<>();
    body.put("level", level);
    body.put("message", message);
    return given()
        .when()
        .header("X-API-KEY", API_KEY)
        .header("Session", sessionId)
        .contentType(ContentType.JSON)
        .body(body)
        .post(base.resolve("util/v0/client-logs"));
  }

  public Response tryGetMaintenanceWindow() {
    return given()
        .when()
        .header("X-API-KEY", API_KEY)
        .get(base.resolve("util/v0/maintenance-windows"));
  }

  public String createSession() throws JOSEException {
    var challenge = startChallenge();
    var signedJwt = createSignedJwt(challenge.deviceKey(), challenge.nonce());
    return respondToChallenge(signedJwt);
  }

  /** A session from the v1 challenge response, which requires typ, aud, sub and iat. */
  public String createSessionV1() throws JOSEException {
    var challenge = startChallenge();
    var signedJwt = createSignedJwtV1(challenge, audience());
    return respondToChallengeV1(signedJwt)
        .then()
        .assertThat().statusCode(200)
        .and().body("sessionId", not(blankOrNullString()))
        .extract().body().jsonPath().get("sessionId");
  }

  /** The gateway's public URL, which v1 challenge JWTs must name as aud. */
  public static String audience() {
    return Property.WALLET_CLIENT_GATEWAY_BASE_URI.getValue();
  }

  /** A device key, its new account and a challenge nonce for it, ready to be signed. */
  public record Challenge(ECKey deviceKey, String accountId, String nonce) {
  }

  public Challenge startChallenge() throws JOSEException {
    ECKey deviceKey =
        new ECKeyGenerator(Curve.P_256)
            .keyID("device-key-" + java.util.UUID.randomUUID())
            .algorithm(Algorithm.NONE)
            .keyUse(KeyUse.SIGNATURE)
            .generate();

    var accountId =
        createAccount(
            "{\"deviceKey\": %s}".formatted(deviceKey.toPublicJWK().toJSONString()));
    var nonce = initChallenge(accountId, deviceKey.getKeyID());
    return new Challenge(deviceKey, accountId, nonce);
  }

  public String createAccount(String postBody) {
    return given()
        .when()
        .contentType(ContentType.JSON).body(postBody)
        .header("X-API-KEY", API_KEY)
        .post(base.resolve("v0/accounts"))
        .then()
        .assertThat().statusCode(201)
        .and().body("accountId", not(blankOrNullString()))
        .extract().body().jsonPath().getString("accountId");
  }

  public String initChallenge(String accountId, String keyId) {
    return given()
        .get(
            base.resolve("public/auth/session/challenge?accountId=%s&keyId=%s"
                .formatted(accountId, keyId)))
        .then()
        .assertThat().statusCode(200)
        .and().body("nonce", not(blankOrNullString()))
        .extract().body().jsonPath().getString("nonce");
  }

  public static String createSignedJwt(ECKey ecJwk, String nonce) throws JOSEException {
    var claims =
        new JWTClaimsSet.Builder()
            .claim("nonce", nonce)
            .expirationTime(new Date(new Date().getTime() + 60 * 1000))
            .build();
    var header = new JWSHeader.Builder(JWSAlgorithm.ES256).keyID(ecJwk.getKeyID()).build();
    var signedJwt = new SignedJWT(header, claims);

    signedJwt.sign(new ECDSASigner(ecJwk));

    return signedJwt.serialize();
  }

  /** The challenge JWT the v1 response requires: typ, aud (the gateway), sub (the account), iat. */
  public static String createSignedJwtV1(Challenge challenge, String audience)
      throws JOSEException {
    var now = new Date();
    var claims =
        new JWTClaimsSet.Builder()
            .claim("nonce", challenge.nonce())
            .subject(challenge.accountId())
            .audience(audience)
            .issueTime(now)
            .expirationTime(new Date(now.getTime() + 60 * 1000))
            .build();
    var header = new JWSHeader.Builder(JWSAlgorithm.ES256)
        .type(new JOSEObjectType("wallet-auth-challenge+jwt"))
        .keyID(challenge.deviceKey().getKeyID())
        .build();
    var signedJwt = new SignedJWT(header, claims);

    signedJwt.sign(new ECDSASigner(challenge.deviceKey()));

    return signedJwt.serialize();
  }

  public Response respondToChallengeV1(String signedJwt) {
    return given()
        .when().contentType(ContentType.JSON).body("""
            {
              "signedJwt": "%s"
            }""".formatted(signedJwt))
        .post(base.resolve("public/auth/v1/session/response"));
  }

  public String respondToChallenge(String signedJwt) {
    return given()
        .when().contentType(ContentType.JSON).body("""
            {
              "signedJwt": "%s"
            }""".formatted(signedJwt))
        .post(base.resolve("public/auth/session/response"))
        .then()
        .assertThat().statusCode(200)
        .and().body("sessionId", not(blankOrNullString()))
        // Deprecated header
        .and().header("session", not(blankOrNullString()))
        .extract().body().jsonPath().get("sessionId");
  }

  public String createWalletInstanceAttestation(String sessionId, ECKey bindingKey) {
    Map<String, Object> body = new HashMap<>();
    body.put("key", bindingKey.toPublicJWK().toJSONObject());
    return given()
        .when()
        .contentType(ContentType.JSON)
        .body(body)
        .header("Session", sessionId)
        .header("X-API-KEY", API_KEY)
        .post(base.resolve("attestation/v0/wallet-instance-attestations"))
        .then().assertThat()
        .statusCode(201)
        .and().body("jwt", not(blankOrNullString()))
        .extract().body().jsonPath().getString("jwt");
  }

  public Response getLoteProviders(String sessionId) {
    return given()
        .when()
        .accept(ContentType.JSON)
        .header("Session", sessionId)
        .header("X-API-KEY", API_KEY)
        .get(base.resolve("trust/v0/lote-providers"));
  }

  public String createKeyAttestation(String sessionId, ECKey bindingKey, String nonce) {
    Map<String, Object> body = new HashMap<>();
    body.put("keys", List.of(bindingKey.toPublicJWK().toJSONObject()));
    if (nonce != null) {
      body.put("nonce", nonce);
    }
    return given()
        .contentType(ContentType.JSON)
        .body(new ObjectMapper().writeValueAsString(body))
        .header("Session", sessionId)
        .header("X-API-KEY", API_KEY)
        .when()
        .post(base.resolve("attestation/v0/key-attestations"))
        .then().assertThat().statusCode(201)
        .and().body("jwt", not(blankOrNullString()))
        .extract().body().jsonPath().getString("jwt");
  }

  public Response saveDeviceState(String sessionId, String body) {
    return given()
        .when()
        .contentType(ContentType.JSON)
        .body(body)
        .header("Session", sessionId)
        .header("X-API-KEY", API_KEY)
        .post(base.resolve("hsm/v0/device-states"));
  }

  public Response createHsmRequest(String sessionId, String body) {
    return given()
        .when()
        .contentType(ContentType.JSON)
        .body(body)
        .header("Session", sessionId)
        .header("X-API-KEY", API_KEY)
        .post(base.resolve("hsm/v0/requests"));
  }

  public Response getAsyncHsmResult(String sessionId, String id) {
    return given()
        .when()
        .contentType(ContentType.JSON)
        .header("Session", sessionId)
        .header("X-API-KEY", API_KEY)
        .get(base.resolve("hsm/v0/requests/%s".formatted(id)));
  }
}
