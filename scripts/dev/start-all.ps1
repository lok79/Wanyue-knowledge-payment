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

. (Join-Path $PSScriptRoot "shared.ps1")

Ensure-DevDirectories

$services = @(Get-SelectedServices -BackendGroup $BackendGroup -BackendOnly:$BackendOnly -FrontendOnly:$FrontendOnly)
if ($services.Count -eq 0) {
    throw "No services were selected."
}

$backendServices = @($services | Where-Object { $_.Kind -eq "backend" })
$frontendServices = @($services | Where-Object { $_.Kind -eq "frontend" })
$existingEntries = @(Read-StateEntries)
$updatedEntries = @($existingEntries)
$shouldBuildBackend = $backendServices.Count -gt 0 -and -not $SkipBuild

if ($backendServices.Count -gt 0) {
    $activeBackendRuntimes = @(
        foreach ($service in $backendServices) {
            $runtime = Get-ServiceRuntimeState -Service $service -StateEntries $updatedEntries
            if ($runtime.Status -ne "stopped") {
                [pscustomobject]@{
                    Service = $service
                    Runtime = $runtime
                }
            }
        }
    )

    if ($activeBackendRuntimes.Count -gt 0) {
        if ($Force) {
            foreach ($item in $activeBackendRuntimes) {
                $service = $item.Service
                Write-Host "Stopping $($service.Name) before backend build..."
                [void](Stop-ServiceProcesses -Service $service -StateEntries $updatedEntries)
                $updatedEntries = @($updatedEntries | Where-Object { $_.name -ne $service.Name })
            }
            Write-StateEntries -Entries $updatedEntries
            Start-Sleep -Seconds 1
        } elseif ($shouldBuildBackend) {
            $runningServiceNames = @($activeBackendRuntimes | ForEach-Object { $_.Service.Name })
            Write-Warning ("Skipping backend build because these backend services are already running and may lock target jars: {0}. Use -Force to stop, rebuild, and restart them." -f ($runningServiceNames -join ", "))
            $shouldBuildBackend = $false
        }
    }
}

if ($shouldBuildBackend) {
    $mvnPath = Resolve-CommandPath -Name "mvn.cmd"
    Write-Host "Building backend jars..."
    & $mvnPath -f (Join-Path (Get-RepoRoot) "backend\pom.xml") -DskipTests package
    if ($LASTEXITCODE -ne 0) {
        throw "Backend build failed."
    }
}

$javaPath = $null
$nodePath = $null

if ($backendServices.Count -gt 0) {
    $javaPath = Resolve-CommandPath -Name "java"
}

if ($frontendServices.Count -gt 0) {
    $nodePath = Resolve-CommandPath -Name "node"
}

foreach ($service in $services) {
    $runtime = Get-ServiceRuntimeState -Service $service -StateEntries $updatedEntries

    if ($runtime.Status -ne "stopped") {
        if (-not $Force) {
            Write-Warning "$($service.Name) is already $($runtime.Status) on port $($service.Port). Use -Force to restart it."
            continue
        }

        Write-Host "Restarting $($service.Name)..."
        [void](Stop-ServiceProcesses -Service $service -StateEntries $updatedEntries)
        $updatedEntries = @($updatedEntries | Where-Object { $_.name -ne $service.Name })
        Start-Sleep -Seconds 1
    }

    $stdoutLog = Join-Path (Get-LogRoot) "$($service.Name).out.log"
    $stderrLog = Join-Path (Get-LogRoot) "$($service.Name).err.log"

    $logReuseFailed = $false
    foreach ($logPath in @($stdoutLog, $stderrLog)) {
        if (Test-Path -LiteralPath $logPath) {
            try {
                Remove-Item -LiteralPath $logPath -Force
            } catch {
                $logReuseFailed = $true
                Write-Warning "Could not rotate log file $logPath, fallback to timestamped logs."
            }
        }
    }
    if ($logReuseFailed) {
        $ts = Get-Date -Format "yyyyMMdd-HHmmss"
        $stdoutLog = Join-Path (Get-LogRoot) "$($service.Name).$ts.out.log"
        $stderrLog = Join-Path (Get-LogRoot) "$($service.Name).$ts.err.log"
    }

    $launch = Get-LaunchDefinition -Service $service -JavaPath $javaPath -NodePath $nodePath
    $process = Start-Process `
        -FilePath $launch.FilePath `
        -ArgumentList $launch.ArgumentList `
        -WorkingDirectory $launch.WorkingDirectory `
        -RedirectStandardOutput $stdoutLog `
        -RedirectStandardError $stderrLog `
        -WindowStyle Hidden `
        -PassThru

    Start-Sleep -Milliseconds 800
    $process.Refresh()
    if ($process.HasExited) {
        Write-Warning "$($service.Name) exited early. Check $stderrLog and $stdoutLog."
        continue
    }

    $updatedEntries = @($updatedEntries | Where-Object { $_.name -ne $service.Name })
    $updatedEntries += [pscustomobject]@{
        name        = $service.Name
        kind        = $service.Kind
        port        = $service.Port
        launcherPid = $process.Id
        url         = $service.Url
        stdoutLog   = $stdoutLog
        stderrLog   = $stderrLog
        startedAt   = (Get-Date).ToString("s")
    }

    Write-Host ("Started {0} -> {1}" -f $service.Name, $service.Url)
}

Write-StateEntries -Entries $updatedEntries
Start-Sleep -Seconds 2
Show-ServiceStatus -Services $services
