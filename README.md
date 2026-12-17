# Digg Wallet Local Development Environment

[![License: EUPL 1.2](https://img.shields.io/badge/License-European%20Union%20Public%20Licence%201.2-library?style=for-the-badge&&color=lightblue)](LICENSES/EUPL-1.2.txt)
[![OpenSSF Scorecard](https://api.securityscorecards.dev/projects/github.com/diggsweden/wallet-ecosystem/badge)](https://securityscorecards.dev/viewer/?uri=github.com/diggsweden/wallet-ecosystem)

Podman Compose scripts for starting the Digg Wallet environment services
locally.

---

## Prerequisites

Before running the local environment, ensure the following prerequisites are in
place.

### 1. Podman

*Note:* For local development we recomend docker compose v2 as compose provider
to podman. <https://docs.docker.com/compose/install/linux/>.

* **option 1**: Podman desktop <https://podman-desktop.io/>
* **option 2**: Headless: <https://github.com/containers/podman-compose>

Allow port 80+ for non-root users since podman runs rootless:

```sh
sudo sysctl -w net.ipv4.ip_unprivileged_port_start=80
```

### 2. Install mkcert

mkcert is required to generate trusted local TLS certificates for the Traefik
reverse proxy.

#### Debian/Ubuntu

```sh
sudo apt install libnss3-tools mkcert
```

#### macOS

```sh
brew install mkcert
brew install nss  # Required for Firefox
```

### 3. Trust the mkcert CA

Install the local CA in the system trust store so that browsers and tools trust
the generated certificates:

```sh
mkcert -install
```

> **Note:** The local issuer CA certificate can be found with `cat "$(mkcert -CAROOT)/rootCA.pem"`

### 4. Generate Traefik TLS Certificate

Generate a certificate and key pair for Traefik to serve local HTTPS traffic:

```sh
mkdir -p config/traefik/certs
mkcert \
  --cert-file ./config/traefik/certs/wallet-cert.pem \
  --key-file ./config/traefik/certs/wallet-key.pem \
  localhost 127.0.0.1 ::1 10.0.2.2
```

## Setup

Follow these steps in order to configure the environment before starting the
services.

### 1. Copy the Environment File

```sh
cp .env.example .env
```

Review the variables in `.env` and update them as needed for your local setup.
The key variable is `BASE_URL`, which defines the root URL used by all cluster
services and defaults to `https://localhost`.

Development PKI fixtures are checked in. To regenerate them with the
`wallet-pki-tool` container, follow [the certificate guide](config/certificates/README.md).

> **Android emulator note:** Android emulators cannot reach `localhost` on the host machine. If you are developing for Android, set `BASE_URL=https://10.0.2.2` so the emulator can resolve requests to the running services.

### 2. Corporate Proxy Note

If you are behind a corporate proxy, you may need to add the container network
ranges to Podman's configuration to prevent proxy errors. Edit
`~/.config/containers/containers.conf` and restart Podman (also possible
through Podman UI):
>
> ```toml
> [engine]
> env = [
>   "http_proxy=your-regular-proxy",
>   "https_proxy=your-regular-proxy",
>   "no_proxy=your-regular-no-proxy,172.0.0.0/8"
> ]
> ```

---

### 3. Pull certificates

Some of our services uses short-lived certificates.
In order to have valid certificates, you must pull valid certificates before starting the environment.

```shell
src/main/bash/pull-pts-registration-certificate-env.sh
```

---

## Running the Environment

### 1. Pull the Latest Images

```sh
podman compose pull
```

### 2. Start the Services

```sh
podman compose up
```

---

## Services

| Service | URL | Description                                                        |
|---|---|--------------------------------------------------------------------|
| Demo verifier | <https://localhost/demo-verifier> | Our verifier demo service                                          |
| EU reference verifier backend | <https://localhost/refimpl-verifier-backend> | Backend used by both verifier implementations                      |
| EU reference PID issuer | <https://localhost/pid-issuer> | EU's reference implementation of a PID issuer                      |
| Keycloak | <https://localhost/idp> | Identity provider for the PID issuer                               |
| Wallet Attestation Issuer | <https://localhost/wallet-attestation-issuer> | Issues Wallet Instance Attestations (WIA) and Key Attestations (KA) during credential issuance |
| Wallet Client Gateway | <https://localhost/wallet-client-gateway> | BFF for the wallet app(s)                                          |
| Wallet Account | <https://localhost/wallet-account> | Manages user accounts                                              |
| Traefik | <http://localhost:8080> | Reverse proxy handling TLS termination                             |

---

## Building Images

If you need to add a new application to the Docker Compose setup, its image
must be published before it can be pulled and used locally.

## Using Docker (Not officially supported)

Note this is not officially supported, but it might be possible. Override
`PODMAN_SOCK` in your `.env` file to point to the Docker socket before running
Note this is not officially supported but it might be possible to override `PODMAN_SOCK` in your `.env` file before running compose:

```env
PODMAN_SOCK=/var/run/docker.sock
```

Or export it inline:

```sh
export PODMAN_SOCK=/var/run/docker.sock
```

try running:

```sh
# run the compose file with docker
docker compose up -d; sleep 1s
# Run the tests
mvn test
# Teardown compose
docker compose down
```
