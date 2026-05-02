param(
    [ValidateSet("core", "full")]
    [string]$BackendGroup = "full",
    [switch]$BackendOnly,
    [switch]$FrontendOnly,
    [switch]$SkipBuild,
    [switch]$Force
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

$scriptRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$stopScript = Join-Path $scriptRoot "stop-all.ps1"
$startScript = Join-Path $scriptRoot "start-with-env.ps1"
. (Join-Path $scriptRoot "shared.ps1")

$services = @(Get-SelectedServices -BackendGroup $BackendGroup -BackendOnly:$BackendOnly -FrontendOnly:$FrontendOnly)

Write-Host "Stopping selected services before restart..."
& $stopScript -BackendGroup $BackendGroup -BackendOnly:$BackendOnly -FrontendOnly:$FrontendOnly

$stillRunning = @(
    foreach ($service in $services) {
        $owners = @(Get-PortOwners -Port $service.Port)
        if ($owners.Count -gt 0) {
            [pscustomobject]@{
                Name = $service.Name
                Port = $service.Port
                Pids = ($owners -join ",")
            }
        }
    }
)

if ($stillRunning.Count -gt 0) {
    Write-Warning "Some services are still running and could not be stopped."
    foreach ($item in $stillRunning) {
        Write-Warning ("{0} (port {1}) PID: {2}" -f $item.Name, $item.Port, $item.Pids)
    }
    throw "Stop failed due permission or external lock. Run terminal as Administrator and retry .\\run-dev.cmd, or end these PIDs manually."
}

Write-Host "Starting selected services..."
& $startScript -BackendGroup $BackendGroup -BackendOnly:$BackendOnly -FrontendOnly:$FrontendOnly -SkipBuild:$SkipBuild -Force:$true
