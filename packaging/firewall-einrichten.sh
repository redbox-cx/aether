#!/usr/bin/env bash
# Sets up the ufw rules for Aether (once, with sudo).
# UDP 47800 = device discovery, TCP 47801 = file transfer. Only from the LAN.
# Usage:  sudo ./firewall-einrichten.sh [network ...]
#   without arguments: all private networks (192.168.0.0/16, 172.16.0.0/12, 10.0.0.0/8)
#   example:           sudo ./firewall-einrichten.sh 192.168.1.0/24
set -euo pipefail

if [[ $EUID -ne 0 ]]; then
    echo 'Bitte mit sudo ausfuehren.' >&2
    exit 1
fi
if ! command -v ufw > /dev/null; then
    echo 'ufw ist nicht installiert (sudo apt install ufw).' >&2
    exit 1
fi

netze=("$@")
if [[ ${#netze[@]} -eq 0 ]]; then
    netze=(192.168.0.0/16 172.16.0.0/12 10.0.0.0/8)
fi

for netz in "${netze[@]}"; do
    ufw allow from "$netz" to any port 47800 proto udp comment 'Aether Discovery'
    ufw allow from "$netz" to any port 47801 proto tcp comment 'Aether Transfer'
done

ufw status verbose
if ufw status | grep -q 'inactive'; then
    echo 'Hinweis: ufw ist nicht aktiv, die Regeln gelten erst nach "sudo ufw enable".'
fi
