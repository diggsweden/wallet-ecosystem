# SPDX-FileCopyrightText: 2025 Digg - Agency for Digital Government
#
# SPDX-License-Identifier: CC0-1.0

# Quality checks and automation for Wallet Ecosystem
# Run 'just' to see available commands

maven_opts := "--batch-mode --no-transfer-progress --errors -Dstyle.color=always"

pki_image := "ghcr.io/diggsweden/wallet-pki-tool:v0.1.5"
pki_env_file := ".env"

# Color variables
CYAN_BOLD := "\\033[1;36m"
GREEN := "\\033[1;32m"
BLUE := "\\033[1;34m"
NC := "\\033[0m"

# ==================================================================================== #
# DEFAULT - Show available recipes
# ==================================================================================== #

# Display available recipes
default:
    @printf "{{ CYAN_BOLD }} Wallet Ecosystem{{ NC }}\n\n"
    @printf "Quick start: {{ GREEN }}just install{{ NC }} | {{ BLUE }}just verify{{ NC }}\n\n"
    @just --list --unsorted

# ==================================================================================== #
# SETUP - Development environment setup
# ==================================================================================== #

# ▪ Install devtools and tools
[group('setup')]
install: tools-install npm-install

# ▪ Install the pinned development tools
[group('setup')]
setup-devtools:
    @mise install

# Check required tools are installed
[group('setup')]
check-tools:
    @mise exec -- nanolinter check-tools --required-for-plan

# Install tools via mise
[group('setup')]
tools-install:
    @mise install

# Install npm dependencies (for prettier XML)
[group('setup')]
npm-install:
    npm ci --include=dev

# ==================================================================================== #
# DOCUMENTATION
# ==================================================================================== #

# Generate architecure diagrams from the Docker compose file
[group('document')]
document:
    mkdir -p target/documentation
    podman run \
        --rm \
        -v "$PWD":/data ghcr.io/derlin/docker-compose-viz-mermaid \
        /data/docker-compose.yaml \
        --no-ports \
        --no-volumes \
        --no-networks \
        --no-ilinks \
        -f svg \
        --out=/data/target/documentation/wallet-ecosystem-minimal.svg
    podman run \
        --rm \
        -v "$PWD":/data ghcr.io/derlin/docker-compose-viz-mermaid \
        /data/docker-compose.yaml \
        --ports \
        --volumes \
        --networks \
        --ilinks \
        -f svg \
        --out=/data/target/documentation/wallet-ecosystem-detailed.svg

# ==================================================================================== #
# VERIFY - Quality assurance
# ==================================================================================== #

# ▪ Run all checks (linters only - tests require podman-compose)
[group('verify')]
verify: check-tools
    @mise exec -- nanolinter verify

# ==================================================================================== #
# LINT - Code quality checks
# ==================================================================================== #

# ▪ Run all linters with summary
[group('lint')]
lint-all:
    @mise exec -- nanolinter verify

# Validate version control
[group('lint')]
lint-version-control:
    @mise exec -- nanolinter lint version-control

# Validate commit messages
[group('lint')]
lint-commits:
    @mise exec -- nanolinter lint commits

# Scan for secrets
[group('lint')]
lint-secrets:
    @mise exec -- nanolinter lint secrets

# Lint YAML files
[group('lint')]
lint-yaml:
    @mise exec -- nanolinter lint yaml

# Lint markdown files
[group('lint')]
lint-markdown:
    @mise exec -- nanolinter lint markdown

# Lint shell scripts
[group('lint')]
lint-shell:
    @mise exec -- nanolinter lint shell

# Check shell formatting
[group('lint')]
lint-shell-fmt:
    @mise exec -- nanolinter lint shell-format

# Lint GitHub Actions
[group('lint')]
lint-actions:
    @mise exec -- nanolinter lint actions

# Check license compliance
[group('lint')]
lint-license:
    @mise exec -- nanolinter lint license

# Lint XML files
[group('lint')]
lint-xml:
    @mise exec -- nanolinter lint xml

# Lint Java code (all: checkstyle, pmd, spotbugs)
[group('lint')]
lint-java:
    @mise exec -- nanolinter lint java

# Lint Java - checkstyle only
[group('lint')]
lint-java-checkstyle:
    @mise exec -- nanolinter lint java-checkstyle

# Lint Java - pmd only
[group('lint')]
lint-java-pmd:
    @mise exec -- nanolinter lint java-pmd

# Check Java formatting
[group('lint')]
lint-java-fmt:
    @mise exec -- nanolinter lint java-format

# Lint container files (Containerfile)
[group('lint')]
lint-container:

# Lint Node - prettier check only
[group('lint')]
lint-node-format:
    @mise exec -- nanolinter lint node-format

# ==================================================================================== #
# LINT-FIX - Auto-fix code issues
# ==================================================================================== #

# ▪ Fix all auto-fixable issues
[group('lint-fix')]
lint-fix: lint-yaml-fix lint-markdown-fix lint-shell-fmt-fix lint-java-fmt-fix lint-node-format-fix
    #!/usr/bin/env bash
    set -euo pipefail
    printf '%s\n' "All auto-fixes completed"

# Fix YAML formatting
[group('lint-fix')]
lint-yaml-fix:
    @mise exec -- nanolinter lint yaml --fix

# Fix markdown formatting
[group('lint-fix')]
lint-markdown-fix:
    @mise exec -- nanolinter lint markdown --fix

# Fix shell formatting
[group('lint-fix')]
lint-shell-fmt-fix:
    @mise exec -- nanolinter lint shell-format --fix

# Fix Java formatting
[group('lint-fix')]
lint-java-fmt-fix:
    @mise exec -- nanolinter lint java-format --fix

# Fix Node formatting
[group('lint-fix')]
lint-node-format-fix:
    @mise exec -- nanolinter lint node-format --fix
# ==================================================================================== #
# PODMAN COMPOSE - Service orchestration
# ==================================================================================== #

# Start all ecosystem services
[group('podman')]
up:
    podman compose up -d

# Stop all ecosystem services
[group('podman')]
down:
    podman compose down

# Pull latest images
[group('podman')]
pull:
    podman compose pull

# View service logs (optionally specify service name)
[group('podman')]
logs service="":
    podman compose logs -f {{ service }}

# Show service status
[group('podman')]
status:
    podman compose ps

# Restart a specific service
[group('podman')]
restart service:
    podman compose restart {{ service }}

# ==================================================================================== #
# TEST - Integration tests (requires podman compose services)
# ==================================================================================== #

# ▪ Run integration tests (requires services running)
[group('test')]
test:
    #!/usr/bin/env bash
    set -euo pipefail
    printf '%s\n' "Running" "mvn test"
    mvn {{ maven_opts }} test
    printf '%s\n' "Tests completed"

# Run Maven verify
[group('test')]
verify-maven:
    #!/usr/bin/env bash
    set -euo pipefail
    printf '%s\n' "Running" "mvn verify"
    mvn {{ maven_opts }} verify
    printf '%s\n' "Maven verify completed"

# Generate test report
[group('test')]
produce-test-report:
    #!/usr/bin/env bash
    set -euo pipefail
    printf '%s\n' "Running" "mvn exec:exec"
    mvn {{ maven_opts }} exec:exec
    printf '%s\n' "Maven exec:exec completed"

# ==================================================================================== #
# CERTS - Certificate management
# ==================================================================================== #

# Generate Traefik TLS certificates using mkcert
[group('setup')]
certs-tls:
    #!/usr/bin/env bash
    set -euo pipefail
    if [[ -f set-host.sh ]]; then
        source set-host.sh
    fi
    mkdir -p config/traefik/certs
    mkcert --cert-file ./config/traefik/certs/wallet-cert.pem \
           --key-file ./config/traefik/certs/wallet-key.pem \
           localhost 127.0.0.1 ::1

# Run wallet-pki-tool with custom arguments
[group('pki')]
[positional-arguments]
pki *args:
    podman run --rm --pull=missing --userns=keep-id --user "$(id -u):$(id -g)" \
        --env-file "{{ pki_env_file }}" \
        --volume "$PWD:/workspace:z" \
        --volume "$PWD/config/certificates/ca:/workspace/config/certificates/ca:ro,z" \
        --workdir /workspace "{{ pki_image }}" \
        "$@"

# Generate Utvecklarportalen PKI before the ecosystem certificates and LoTE
[group('pki')]
pki-generate:
    just pki verifier access generate --config config/certificates/utvecklarportalen.yaml
    just pki verifier registration generate --config config/certificates/utvecklarportalen.yaml
    just pki pid-issuer generate --config config/certificates/utvecklarportalen.yaml
    just pki ecosystem generate --config config/certificates/ecosystem.yaml
    just pki-verifier-env

# Rebuild the Compose environment file after generating verifier registration JWTs
[group('pki')]
pki-verifier-env:
    #!/usr/bin/env bash
    set -euo pipefail
    registration_dir=config/certificates/verifier-registration-certificate
    pid_jwt=$(cat "$registration_dir/registration_certificate.jwt")
    learning_jwt=$(cat "$registration_dir/learning/registration_certificate.jwt")
    test -n "$pid_jwt"
    test -n "$learning_jwt"
    printf 'VERIFIER_INTENDEDUSES_0_REGISTRATIONCERTIFICATE=%s\nVERIFIER_INTENDEDUSES_1_REGISTRATIONCERTIFICATE=%s\n' \
        "$pid_jwt" "$learning_jwt" > "$registration_dir/registration_certificate.env"

# Generate all certificates (TLS via mkcert and ecosystem PKI via wallet-pki-tool)
[group('setup')]
certs: certs-tls pki-generate

# ==================================================================================== #
# INTERNAL
# ==================================================================================== #
