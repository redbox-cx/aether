# Sets up the firewall rules for Aether (once, PowerShell as administrator).
# UDP 47800 = device discovery, TCP 47801 = file transfer. Profile "Private" only.
$ErrorActionPreference = 'Stop'
$regeln = @(
    @{ Name = 'Aether Discovery'; Protokoll = 'UDP'; Port = 47800 },
    @{ Name = 'Aether Transfer';  Protokoll = 'TCP'; Port = 47801 }
)
foreach ($r in $regeln) {
    Get-NetFirewallRule -DisplayName $r.Name -ErrorAction SilentlyContinue | Remove-NetFirewallRule
    New-NetFirewallRule -DisplayName $r.Name -Direction Inbound -Protocol $r.Protokoll `
        -LocalPort $r.Port -Action Allow -Profile Private | Out-Null
    Write-Host ("Regel erstellt: {0} ({1} {2})" -f $r.Name, $r.Protokoll, $r.Port)
}
Get-NetConnectionProfile | Select-Object Name, NetworkCategory
Write-Host 'Das Netzwerk muss als "Privat" eingestuft sein.'
