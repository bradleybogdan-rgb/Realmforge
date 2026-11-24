# Desktop fallback for the embedded Ledger

## Intent / requested behavior

Restore access to the Ledger when the embedded WebGUI screen opens without loading the page.

## Before and after

The Test profile had the latest published WebGUI for NeoForge 1.21.1, version 2.0.0. Logs show the open call returning with protocol 1. No browser request reaches the Ledger endpoint in that attempt. The new singleplayer command `/realmforgeledger browser` offers a clickable link to the same local Ledger in the desktop browser.

## Files and systems touched

`ClaimEvents` registers the command and `LedgerWebBridge` creates the existing authenticated, loopback-only session. The normal book and inventory entry points still use the embedded path.

## Save and network compatibility

The fallback uses the existing per-session token, same-origin HTTP requests and game-thread action checks. It adds no save fields or payloads.

## Tests and results

The rebuilt preview passed Gradle assembly and the configured audits. The stalled embedded WebGUI path remains unverified in a live client.

## Artifact provenance

Built locally with Java 21 and cached NeoForge 21.1.248 development artifacts.

## Rollback / removal

Revert this source commit to remove the desktop command.
