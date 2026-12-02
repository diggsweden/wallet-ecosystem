// SPDX-FileCopyrightText: 2026 Digg - Agency for Digital Government
//
// SPDX-License-Identifier: EUPL-1.2

package se.digg.wallet.ecosystem;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.ECKey;

public class PublicWalletClient implements WalletClient {

  public static PublicWalletClient withDefaultConfiguration() {
    WalletClientGatewayClient gateway = new WalletClientGatewayClient();
    try {
      return new PublicWalletClient(gateway, gateway.createSession());
    } catch (JOSEException e) {
      throw new RuntimeException(e);
    }
  }

  private final WalletClientGatewayClient gateway;
  private final String sessionId;

  private PublicWalletClient(WalletClientGatewayClient gateway, String sessionId) {
    this.gateway = gateway;
    this.sessionId = sessionId;
  }

  @Override
  public String createWalletInstanceAttestation(ECKey bindingKey) {
    return gateway.createWalletInstanceAttestation(sessionId, bindingKey);
  }

  @Override
  public String createKeyAttestation(ECKey bindingKey, String nonce) {
    return gateway
        .tryCreateKeyAttestation(sessionId, bindingKey, nonce)
        .then()
        .assertThat()
        .statusCode(201)
        .extract()
        .body()
        .jsonPath()
        .getString("jwt");
  }
}
