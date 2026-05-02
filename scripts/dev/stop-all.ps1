param(
    [ValidateSet("core", "full")]
    [string]$BackendGroup = "full",
    [switch]$BackendOnly,
    [switch]$FrontendOnly
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

. (Join-Path $PSScriptRoot "shared.ps1")

$services = @(Get-SelectedServices -BackendGroup $BackendGroup -BackendOnly:$BackendOnly -FrontendOnly:$FrontendOnly)
if ($services.Count -eq 0) {
    throw "No services were selected."
}

$stateEntries = @(Read-StateEntries)
$remainingEntries = @($stateEntries)

foreach ($service in $services) {
    $stopped = @(Stop-ServiceProcesses -Service $service -StateEntries $remainingEntries)

    if ($stopped.Count -eq 0) {
        Write-Host ("No running process found for {0} on port {1}" -f $service.Name, $service.Port)
    } else {
        Write-Host ("Stopped {0} (PID: {1})" -f $service.Name, ($stopped -join ","))
    }

    $remainingEntries = @($remainingEntries | Where-Object { $_.name -ne $service.Name })
}

Write-StateEntries -Entries $remainingEntries
Start-Sleep -Seconds 1
Show-ServiceStatus -Services $services
