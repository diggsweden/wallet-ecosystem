// SPDX-FileCopyrightText: 2026 Digg - Agency for Digital Government
//
// SPDX-License-Identifier: EUPL-1.2

package se.digg.wallet.ecosystem;

import static org.hamcrest.CoreMatchers.containsString;
import static org.hamcrest.CoreMatchers.hasItem;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.gen.ECKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.cert.CertPathValidatorException;
import java.security.cert.CertificateFactory;
import java.security.cert.PKIXReason;
import java.security.cert.X509Certificate;
import java.sql.Date;
import java.text.ParseException;
import java.time.Instant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ListOfTrustedEntitiesTest {
  private static final Path LOTE_PATH = Path.of(
      "config/trust-source/signed/trusted-entities.json");
  private static final Path TRUST_SOURCE_CA_PATH = Path.of(
      "config/certificates/ca/trust-source/ca.pem");
  private static SignedJWT configuredLote;
  private static X509Certificate configuredAccessCertificate;
  private static SignedJWT configuredRegistrationCertificate;
  private static X509Certificate configuredTrustSourceCa;
  private static X509Certificate configuredIssuerSigningCertificate;
  private static SignedJWT configuredIssuerRegistrationCertificate;

  @BeforeAll
  static void beforeAll() throws Exception {
    configuredAccessCertificate = CertificateTestSupport.loadAccessCertificateX509();
    configuredRegistrationCertificate = CertificateTestSupport.loadRegistrationCertificateJwt();
    configuredLote = SignedJWT.parse(Files.readString(LOTE_PATH));
    configuredTrustSourceCa = readCertificate(TRUST_SOURCE_CA_PATH);
    configuredIssuerSigningCertificate =
        CertificateTestSupport.loadUtvecklarportalenIssuerSigningCertificate();
    configuredIssuerRegistrationCertificate =
        CertificateTestSupport.loadUtvecklarportalenIssuerRegistrationCertificate();
  }

  private final ListOfTrustedEntities subject = new ListOfTrustedEntities(configuredLote);

  @Test
  void acceptsTrustedLoteAndRequest() throws Exception {
    subject.validateWalletRelyingPartyTrust(
        configuredAccessCertificate, configuredRegistrationCertificate);
  }

  @ParameterizedTest
  @CsvSource({
      "http://uri.etsi.org/19602/SvcType/PID/Issuance, config/certificates/ca/pid-issuer/ca.pem",
      "http://uri.etsi.org/19602/SvcType/PID/Issuance, config/certificates/utvecklarportalen/ca/pid-issuer/ca.pem",
      "http://uri.etsi.org/19602/SvcType/WRPAC/Issuance, config/certificates/ca/verifier-access-certificate/ca.pem",
      "http://uri.etsi.org/19602/SvcType/WRPAC/Issuance, config/certificates/utvecklarportalen/ca/verifier-access-certificate/ca.pem",
      "http://uri.etsi.org/19602/SvcType/WRPRC/Issuance, config/certificates/ca/verifier-registration-certificate/ca.pem",
      "http://uri.etsi.org/19602/SvcType/WRPRC/Issuance, config/certificates/utvecklarportalen/ca/verifier-registration-certificate/ca.pem"
  })
  void containsEcosystemAndUtvecklarportalenCas(
      String serviceType, String pathOfExpectedCertificate) throws Exception {
    var trustedCertificates = subject.trustedCertificatesForService(serviceType);

    assertThat(trustedCertificates, hasItem(readCertificate(Path.of(pathOfExpectedCertificate))));
  }

  @Test
  void rejectsWalletRelyingPartyTrustWithUntrustedAccessCertificate()
      throws Exception {
    var untrustedAccessCertificate =
        CertificateTestSupport.loadRegistrationCertificateX509();

    var exception = assertThrows(
        CertPathValidatorException.class,
        () -> subject.validateWalletRelyingPartyTrust(
            untrustedAccessCertificate, configuredRegistrationCertificate));

    assertThat(exception.getReason(), is(PKIXReason.NO_TRUST_ANCHOR));
  }

  @Test
  void acceptsConfiguredAccessCertificate() throws Exception {
    subject.validateAccessCertificate(configuredAccessCertificate);
  }

  @Test
  void rejectsAccessCertificateFromAnotherCa() throws Exception {
    var untrustedAccessCertificate = CertificateTestSupport.loadRegistrationCertificateX509();

    var exception = assertThrows(CertPathValidatorException.class,
        () -> subject.validateAccessCertificate(untrustedAccessCertificate));
    assertThat(exception.getReason(), is(PKIXReason.NO_TRUST_ANCHOR));
  }

  @Test
  void acceptsConfiguredRegistrationCertificate() throws Exception {
    subject.validateRegistrationCertificate(configuredRegistrationCertificate);
  }

  @Test
  void rejectsRegistrationCertificateWithInvalidSignature() throws Exception {
    var registrationCertificateSignedByAnotherKey = signWithAnotherKey(
        configuredRegistrationCertificate);

    var exception = assertThrows(AssertionError.class,
        () -> subject.validateRegistrationCertificate(
            registrationCertificateSignedByAnotherKey));
    assertThat(exception.getMessage(),
        containsString("The registration certificate was not signed by expected key"));
  }

  @Test
  void rejectsRegistrationCertificateNotYetValid() throws Exception {
    Instant now = Instant.parse("2026-10-30T12:00:00Z");
    var signedJwt = new SignedJWT(
        configuredRegistrationCertificate.getHeader(),
        new JWTClaimsSet.Builder(configuredRegistrationCertificate.getJWTClaimsSet())
            .notBeforeTime(Date.from(now.plusSeconds(1)))
            .build());

    var registrationCertificateSignedByAnotherKey = signWithAnotherKey(signedJwt);

    var exception = assertThrows(AssertionError.class,
        () -> subject.validateRegistrationCertificate(
            registrationCertificateSignedByAnotherKey, now));
    assertThat(exception.getMessage(), is(
        "The registration certificate is not yet valid. "
            + "Expected current time >= 'not before', "
            + "but current time was '2026-10-30T12:00:00Z' "
            + "and 'not before' was '2026-10-30T12:00:01Z'."));
  }

  @Test
  void rejectsExpiredRegistrationCertificate() throws Exception {
    Instant now = Instant.parse("2026-10-30T12:00:00Z");
    var signedJwt = new SignedJWT(
        configuredRegistrationCertificate.getHeader(),
        new JWTClaimsSet.Builder(configuredRegistrationCertificate.getJWTClaimsSet())
            .expirationTime(Date.from(now.minusSeconds(1)))
            .build());

    var registrationCertificateSignedByAnotherKey = signWithAnotherKey(signedJwt);

    var exception = assertThrows(AssertionError.class,
        () -> subject.validateRegistrationCertificate(
            registrationCertificateSignedByAnotherKey, now));
    assertThat(exception.getMessage(), is(
        "The registration certificate has expired. "
            + "Expected current time <= 'expiration time', "
            + "but current time was '2026-10-30T12:00:00Z' "
            + "and 'expiration time' was '2026-10-30T11:59:59Z'."));
  }

  @Test
  void rejectsLoteWhenSignerIsNotTrustedByTrustSourceCa() throws Exception {
    var unrelatedCertificate = CertificateTestSupport.loadAccessCertificateX509();
    var exception = assertThrows(CertPathValidatorException.class,
        () -> subject.validateSignature(unrelatedCertificate));
    assertThat(exception.getReason(), is(PKIXReason.NO_TRUST_ANCHOR));
  }

  @Test
  void rejectsLoteWithInvalidSignature() throws Exception {
    var loteWithInvalidSignature = new ListOfTrustedEntities(signWithAnotherKey(configuredLote));
    var exception = assertThrows(AssertionError.class,
        () -> loteWithInvalidSignature.validateSignature(configuredTrustSourceCa));
    assertThat(exception.getMessage(), containsString("LoTE was not signed by expected key"));
  }

  @Test
  void acceptsUtvecklarportalenIssuerCertificates() throws Exception {
    subject.validatePidIssuerTrust(
        configuredIssuerSigningCertificate, configuredIssuerRegistrationCertificate);
  }

  @Test
  void rejectsIssuerSigningCertificateFromAnotherCa() throws Exception {
    var exception = assertThrows(CertPathValidatorException.class,
        () -> subject.validatePidIssuerTrust(
            configuredAccessCertificate, configuredIssuerRegistrationCertificate));

    assertThat(exception.getReason(), is(PKIXReason.NO_TRUST_ANCHOR));
  }

  @Test
  void rejectsIssuerRegistrationCertificateWithInvalidSignature() throws Exception {
    var registrationCertificateSignedByAnotherKey =
        signWithAnotherKey(configuredIssuerRegistrationCertificate);

    var exception = assertThrows(AssertionError.class,
        () -> subject.validatePidIssuerTrust(
            configuredIssuerSigningCertificate, registrationCertificateSignedByAnotherKey));

    assertThat(exception.getMessage(),
        containsString("The registration certificate was not signed by expected key"));
  }

  @Test
  void rejectsIssuerRegistrationCertificateFromAnotherSigner() throws Exception {
    var otherIssuerRegistrationCertificate = SignedJWT.parse(
        Files.readString(Path.of("config/pid-issuer/issuer_wrprc.jwt")));

    var exception = assertThrows(AssertionError.class,
        () -> subject.validatePidIssuerTrust(
            configuredIssuerSigningCertificate, otherIssuerRegistrationCertificate));

    assertThat(exception.getMessage(),
        containsString("The issuer registration certificate must use the signing certificate"));
  }

  private static X509Certificate readCertificate(Path path) throws Exception {
    try (var input = Files.newInputStream(path)) {
      return (X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(input);
    }
  }

  private static SignedJWT signWithAnotherKey(SignedJWT toSign)
      throws JOSEException, ParseException {
    var signedJwt = new SignedJWT(toSign.getHeader(), toSign.getJWTClaimsSet());
    signedJwt.sign(new ECDSASigner(new ECKeyGenerator(Curve.P_256).generate()));
    return signedJwt;
  }

}
