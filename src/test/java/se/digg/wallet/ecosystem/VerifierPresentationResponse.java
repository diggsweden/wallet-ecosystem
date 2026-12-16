// SPDX-FileCopyrightText: 2027 Swedish Digitalisation Authority
//
// SPDX-License-Identifier: EUPL-1.2

package se.digg.wallet.ecosystem;

@SuppressWarnings("checkstyle:RecordComponentName")
public record VerifierPresentationResponse(
    String transaction_id,
    String client_id,
    String request_uri,
    String request_uri_method,
    String request) {
}
