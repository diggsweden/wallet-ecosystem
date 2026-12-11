// SPDX-FileCopyrightText: 2026 Digg - Agency for Digital Government
//
// SPDX-License-Identifier: EUPL-1.2

package se.digg.wallet.ecosystem;

import java.util.Map;
import java.util.Optional;

public enum Property {
  KEYCLOAK_BASE_URI("https://localhost/idp"),
  KEYCLOAK_PID_ISSUER_CLIENT_SECRET("cow3go8W5gbI5HcR5mim7O00DAYaAmfv"),
  KEYCLOAK_INTERNAL_BASE_URI("https://localhost/idp-internal"),
  UNTRUSTED_KEYCLOAK_BASE_URI("https://localhost/untrusted-idp"),
  PID_ISSUER_BASE_URI("https://localhost/pid-issuer"),
  UNTRUSTED_PID_ISSUER_BASE_URI("https://localhost/untrusted-pid-issuer"),
  WALLET_ATTESTATION_ISSUER_BASE_URI("https://localhost/wallet-attestation-issuer"),
  UNTRUSTED_WALLET_ATTESTATION_ISSUER_BASE_URI(
      "https://localhost/untrusted-wallet-attestation-issuer"),
  VERIFIER_BACKEND_BASE_URI("https://localhost/refimpl-verifier-backend"),
  VERIFIER_FRONTEND_BASE_URI("https://localhost/demo-verifier"),
  PTS_VERIFIER_FRONTEND_BASE_URI("https://localhost/pts-verifier"),
  PTS_VERIFIER_BACKEND_BASE_URI("https://localhost/pts-verifier-backend"),
  TRUST_VALIDATOR_BASE_URI("https://localhost/trust-validator"),
  TRUST_SOURCE_BASE_URI("https://localhost/trust-source"),
  UTVECKLARPORTALEN_ACCESS_KEYSTORE_URI(
      "utvecklarportalen/verifier/verifier-access-certificate.p12"),
  UTVECKLARPORTALEN_ACCESS_KEYSTORE_PASSWORD("verifier_password"),
  UTVECKLARPORTALEN_REGISTRATION_CERTIFICATE_URI(
      "utvecklarportalen/verifier/registration_certificate.jwt"),
  UTVECKLARPORTALEN_ISSUER_KEYSTORE_URI(
      "utvecklarportalen/issuer/issuer-signing-certificate.p12"),
  UTVECKLARPORTALEN_ISSUER_KEYSTORE_PASSWORD("abcd1234"),
  UTVECKLARPORTALEN_ISSUER_REGISTRATION_CERTIFICATE_URI(
      "utvecklarportalen/issuer/registration_certificate.jwt"),
  WALLET_CLIENT_GATEWAY_BASE_URI("https://localhost/wallet-client-gateway"),
  WALLET_ACCOUNT_DB_BASE_URI("jdbc:postgresql://localhost:5432/wallet-account"),
  PID_ISSUER_DB_BASE_URI("jdbc:postgresql://localhost:5433/pid-issuer"),
  WALLET_ACCOUNT_DB_TESTING_ENABLED("true"),
  PID_ISSUER_DB_TESTING_ENABLED("true"),
  WALLET_CLIENT_GATEWAY_API_KEY("apikey"),
  WALLET_CLIENT_GATEWAY_LOCAL_FEATURE_FLAGS_TESTING_ENABLED("true"),
  VERIFIER_AUDIENCE("x509_san_dns:localhost"),
  PTS_VERIFIER_AUDIENCE("x509_hash:mw2Gt_oJpbJADdMHZUkBoRp7B-g3_RiQanGqj3xhVXA"),
  VERIFIER_REGISTRATION_CERTIFICATE_KEYSTORE_PASSWORD("verifier_registration_password"),
  VERIFIER_ACCESS_CERTIFICATE_KEYSTORE_PASSWORD("verifier_password");

  private final String defaultValue;

  Property(String defaultValue) {
    this.defaultValue = defaultValue;
  }

  public String getValue() {
    return getValue(System.getenv());
  }

  String getValue(Map<String, String> environment) {
    return Optional.ofNullable(environment.get(getEnvironmentVariableName())).orElse(defaultValue);
  }

  String getEnvironmentVariableName() {
    return String.format("DIGG_WALLET_ECOSYSTEM_%s", name());
  }
}
