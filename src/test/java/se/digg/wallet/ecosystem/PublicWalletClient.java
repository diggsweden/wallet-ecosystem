// SPDX-FileCopyrightText: 2026 Digg - Agency for Digital Government
//
// SPDX-License-Identifier: EUPL-1.2

package se.digg.wallet.ecosystem;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.ECKey;

public class PublicWalletClient implements WalletClient {

  private final WalletClientGatewayClient gateway = new WalletClientGatewayClient();

  @Override
  public String createKeyAttestation(ECKey bindingKey, String nonce)
      throws JOSEException {
    var session = gateway.createSession();

    return gateway
        .tryCreateKeyAttestation(session, bindingKey, nonce)
        .then()
        .assertThat()
        .statusCode(201)
        .extract()
        .body()
        .jsonPath()
        .getString("jwt");
  }
}
