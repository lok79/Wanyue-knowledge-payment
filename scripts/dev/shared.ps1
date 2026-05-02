Set-StrictMode -Version Latest

$script:RepoRoot = (Resolve-Path (Join-Path $PSScriptRoot "..\..")).Path
$script:DevRoot = Join-Path $script:RepoRoot ".dev"
$script:LogRoot = Join-Path $script:DevRoot "logs"
$script:RunRoot = Join-Path $script:DevRoot "run"
$script:StatePath = Join-Path $script:RunRoot "state.json"

function Get-RepoRoot {
    return $script:RepoRoot
}

function Get-LogRoot {
    return $script:LogRoot
}

function Ensure-DevDirectories {
    foreach ($path in @($script:DevRoot, $script:LogRoot, $script:RunRoot)) {
        if (-not (Test-Path -LiteralPath $path)) {
            New-Item -ItemType Directory -Path $path | Out-Null
        }
    }
}

function Resolve-CommandPath {
    param(
        [Parameter(Mandatory)]
        [string]$Name
    )

    $command = Get-Command $Name -ErrorAction SilentlyContinue
    if (-not $command) {
        throw "Required command was not found in PATH: $Name"
    }

    return $command.Source
}

function Test-ProcessExists {
    param(
        [Parameter(Mandatory)]
        [int]$Id
    )

    try {
        Get-Process -Id $Id -ErrorAction Stop | Out-Null
        return $true
    } catch {
        return $false
    }
}

function Read-StateEntries {
    if (-not (Test-Path -LiteralPath $script:StatePath)) {
        return @()
    }

    $raw = Get-Content -LiteralPath $script:StatePath -Raw
    if ([string]::IsNullOrWhiteSpace($raw)) {
        return @()
    }

    $state = $raw | ConvertFrom-Json
    return @($state.services)
}

function Write-StateEntries {
    param(
        [AllowEmptyCollection()]
        [array]$Entries
    )

    Ensure-DevDirectories

    $normalized = @($Entries | Where-Object { $_ })
    if ($normalized.Count -eq 0) {
        if (Test-Path -LiteralPath $script:StatePath) {
            Remove-Item -LiteralPath $script:StatePath -Force
        }
        return
    }

    $state = [pscustomobject]@{
        updatedAt = (Get-Date).ToString("s")
        services  = $normalized
    }

    $state |
        ConvertTo-Json -Depth 6 |
        Set-Content -LiteralPath $script:StatePath -Encoding UTF8
}

function Get-PortOwners {
    param(
        [Parameter(Mandatory)]
        [int]$Port
    )

    $processIds = @()

    try {
        $connections = Get-NetTCPConnection -State Listen -LocalPort $Port -ErrorAction Stop
        $processIds = @($connections | Select-Object -ExpandProperty OwningProcess -Unique)
    } catch {
        $pattern = ":{0}\s+.*LISTENING\s+(\d+)$" -f $Port
        $matches = netstat -ano -p tcp | Select-String -Pattern $pattern
        foreach ($match in $matches) {
            $regexMatch = [regex]::Match($match.Line, $pattern)
            if ($regexMatch.Success) {
                $processIds += [int]$regexMatch.Groups[1].Value
            }
        }
    }

    return @(
        $processIds |
            Where-Object { $_ -and $_ -ne 0 } |
            Sort-Object -Unique
    )
}

function Get-ServiceCatalog {
    $backendRoot = Join-Path $script:RepoRoot "backend"
    $frontendRoot = Join-Path $script:RepoRoot "frontend"

    return @(
        [pscustomobject]@{
            Name             = "app-server"
            Kind             = "backend"
            Groups           = @("core", "full")
            Port             = 8080
            Url              = "http://localhost:8080"
            Order            = 10
            WorkingDirectory = $script:RepoRoot
            TargetDirectory  = Join-Path $backendRoot "app-server\target"
            JarPrefix        = "app-server-"
        }
        [pscustomobject]@{
            Name             = "auth-service"
            Kind             = "backend"
            Groups           = @("legacy")
            Port             = 8101
            Url              = "http://localhost:8101"
            Order            = 110
            WorkingDirectory = $script:RepoRoot
            TargetDirectory  = Join-Path $backendRoot "services\auth-service\target"
            JarPrefix        = "auth-service-"
        }
        [pscustomobject]@{
            Name             = "user-service"
            Kind             = "backend"
            Groups           = @("legacy")
            Port             = 8102
            Url              = "http://localhost:8102"
            Order            = 120
            WorkingDirectory = $script:RepoRoot
            TargetDirectory  = Join-Path $backendRoot "services\user-service\target"
            JarPrefix        = "user-service-"
        }
        [pscustomobject]@{
            Name             = "course-service"
            Kind             = "backend"
            Groups           = @("legacy")
            Port             = 8103
            Url              = "http://localhost:8103"
            Order            = 130
            WorkingDirectory = $script:RepoRoot
            TargetDirectory  = Join-Path $backendRoot "services\course-service\target"
            JarPrefix        = "course-service-"
        }
        [pscustomobject]@{
            Name             = "admin-service"
            Kind             = "backend"
            Groups           = @("legacy")
            Port             = 8104
            Url              = "http://localhost:8104"
            Order            = 140
            WorkingDirectory = $script:RepoRoot
            TargetDirectory  = Join-Path $backendRoot "services\admin-service\target"
            JarPrefix        = "admin-service-"
        }
        [pscustomobject]@{
            Name             = "order-service"
            Kind             = "backend"
            Groups           = @("legacy")
            Port             = 8105
            Url              = "http://localhost:8105"
            Order            = 150
            WorkingDirectory = $script:RepoRoot
            TargetDirectory  = Join-Path $backendRoot "services\order-service\target"
            JarPrefix        = "order-service-"
        }
        [pscustomobject]@{
            Name             = "pay-service"
            Kind             = "backend"
            Groups           = @("legacy")
            Port             = 8106
            Url              = "http://localhost:8106"
            Order            = 160
            WorkingDirectory = $script:RepoRoot
            TargetDirectory  = Join-Path $backendRoot "services\pay-service\target"
            JarPrefix        = "pay-service-"
        }
        [pscustomobject]@{
            Name             = "learn-service"
            Kind             = "backend"
            Groups           = @("legacy")
            Port             = 8107
            Url              = "http://localhost:8107"
            Order            = 170
            WorkingDirectory = $script:RepoRoot
            TargetDirectory  = Join-Path $backendRoot "services\learn-service\target"
            JarPrefix        = "learn-service-"
        }
        [pscustomobject]@{
            Name             = "interaction-service"
            Kind             = "backend"
            Groups           = @("legacy")
            Port             = 8108
            Url              = "http://localhost:8108"
            Order            = 180
            WorkingDirectory = $script:RepoRoot
            TargetDirectory  = Join-Path $backendRoot "services\interaction-service\target"
            JarPrefix        = "interaction-service-"
        }
        [pscustomobject]@{
            Name             = "live-service"
            Kind             = "backend"
            Groups           = @("legacy")
            Port             = 8109
            Url              = "http://localhost:8109"
            Order            = 190
            WorkingDirectory = $script:RepoRoot
            TargetDirectory  = Join-Path $backendRoot "services\live-service\target"
            JarPrefix        = "live-service-"
        }
        [pscustomobject]@{
            Name             = "user-app"
            Kind             = "frontend"
            Groups           = @("all")
            Port             = 5173
            Url              = "http://localhost:5173"
            Order            = 300
            WorkingDirectory = Join-Path $frontendRoot "user-app"
            NodeScript       = Join-Path $frontendRoot "user-app\node_modules\@dcloudio\vite-plugin-uni\bin\uni.js"
            NodeArgs         = @("-p", "h5", "--host", "0.0.0.0")
        }
        [pscustomobject]@{
            Name             = "admin-web"
            Kind             = "frontend"
            Groups           = @("all")
            Port             = 5174
            Url              = "http://localhost:5174"
            Order            = 310
            WorkingDirectory = Join-Path $frontendRoot "admin-web"
            NodeScript       = Join-Path $frontendRoot "admin-web\node_modules\vite\bin\vite.js"
            NodeArgs         = @("--host", "0.0.0.0")
        }
        [pscustomobject]@{
            Name             = "teacher-web"
            Kind             = "frontend"
            Groups           = @("all")
            Port             = 5175
            Url              = "http://localhost:5175"
            Order            = 320
            WorkingDirectory = Join-Path $frontendRoot "teacher-web"
            NodeScript       = Join-Path $frontendRoot "teacher-web\node_modules\vite\bin\vite.js"
            NodeArgs         = @("--host", "0.0.0.0")
        }
    )
}

function Get-SelectedServices {
    param(
        [ValidateSet("core", "full")]
        [string]$BackendGroup = "full",
        [switch]$BackendOnly,
        [switch]$FrontendOnly
    )

    if ($BackendOnly -and $FrontendOnly) {
        throw "BackendOnly and FrontendOnly cannot be used together."
    }

    $selected = foreach ($service in (Get-ServiceCatalog | Sort-Object Order)) {
        if ($service.Kind -eq "backend" -and -not $FrontendOnly) {
            if ($service.Groups -contains $BackendGroup) {
                $service
            }
            continue
        }

        if ($service.Kind -eq "frontend" -and -not $BackendOnly) {
            $service
        }
    }

    return @($selected)
}

function Resolve-BackendJar {
    param(
        [Parameter(Mandatory)]
        [pscustomobject]$Service
    )

    $candidates = @(
        Get-ChildItem -LiteralPath $Service.TargetDirectory -Filter "$($Service.JarPrefix)*.jar" -ErrorAction SilentlyContinue |
            Where-Object {
                $_.Name -notlike "original-*" -and
                $_.Name -notlike "*-plain.jar"
            } |
            Sort-Object LastWriteTime -Descending
    )

    if ($candidates.Count -eq 0) {
        throw "Jar was not found for $($Service.Name). Run start-all.ps1 without -SkipBuild first."
    }

    return $candidates[0]
}

function Get-LaunchDefinition {
    param(
        [Parameter(Mandatory)]
        [pscustomobject]$Service,
        [string]$JavaPath,
        [string]$NodePath
    )

    if ($Service.Kind -eq "backend") {
        $jar = Resolve-BackendJar -Service $Service
        return [pscustomobject]@{
            FilePath         = $JavaPath
            ArgumentList     = @("-jar", $jar.FullName)
            WorkingDirectory = $Service.WorkingDirectory
        }
    }

    if (-not (Test-Path -LiteralPath $Service.NodeScript)) {
        throw "Node launch script was not found for $($Service.Name): $($Service.NodeScript)"
    }

    return [pscustomobject]@{
        FilePath         = $NodePath
        ArgumentList     = @($Service.NodeScript) + $Service.NodeArgs
        WorkingDirectory = $Service.WorkingDirectory
    }
}

function Get-ServiceRuntimeState {
    param(
        [Parameter(Mandatory)]
        [pscustomobject]$Service,
        [AllowEmptyCollection()]
        [array]$StateEntries
    )

    $entry = @($StateEntries | Where-Object { $_.name -eq $Service.Name }) | Select-Object -First 1
    $portOwners = @(Get-PortOwners -Port $Service.Port)
    $launcherRunning = $false

    if ($entry -and $entry.launcherPid) {
        $launcherRunning = Test-ProcessExists -Id ([int]$entry.launcherPid)
    }

    $status = if ($portOwners.Count -gt 0) {
        "running"
    } elseif ($launcherRunning) {
        "starting"
    } else {
        "stopped"
    }

    return [pscustomobject]@{
        Entry           = $entry
        PortOwners      = $portOwners
        LauncherRunning = $launcherRunning
        Status          = $status
    }
}

function Stop-ServiceProcesses {
    param(
        [Parameter(Mandatory)]
        [pscustomobject]$Service,
        [AllowEmptyCollection()]
        [array]$StateEntries
    )

    $pids = New-Object "System.Collections.Generic.HashSet[int]"

    foreach ($processId in (Get-PortOwners -Port $Service.Port)) {
        [void]$pids.Add([int]$processId)
    }

    $entry = @($StateEntries | Where-Object { $_.name -eq $Service.Name }) | Select-Object -First 1
    if ($entry -and $entry.launcherPid) {
        [void]$pids.Add([int]$entry.launcherPid)
    }

    $stopped = @()
    foreach ($processId in $pids) {
        if (-not (Test-ProcessExists -Id $processId)) {
            continue
        }

        try {
            Stop-Process -Id $processId -Force -ErrorAction Stop
            $stopped += $processId
        } catch {
            try {
                # Fallback for cases where Stop-Process returns access denied.
                $null = taskkill /PID $processId /T /F 2>$null
                Start-Sleep -Milliseconds 200
                if (-not (Test-ProcessExists -Id $processId)) {
                    $stopped += $processId
                    continue
                }
            } catch {
            }
            Write-Warning "Failed to stop PID $processId for $($Service.Name): $($_.Exception.Message)"
        }
    }

    return @($stopped)
}

function Show-ServiceStatus {
    param(
        [Parameter(Mandatory)]
        [array]$Services
    )

    $stateEntries = @(Read-StateEntries)
    $selectedNames = @($Services | ForEach-Object { $_.Name })
    $liveSelectedNames = New-Object "System.Collections.Generic.HashSet[string]"
    $rows = foreach ($service in $Services) {
        $runtime = Get-ServiceRuntimeState -Service $service -StateEntries $stateEntries
        if ($runtime.Status -ne "stopped" -and $runtime.Entry) {
            [void]$liveSelectedNames.Add($service.Name)
        }

        $pidDisplay = if ($runtime.PortOwners.Count -gt 0) {
            ($runtime.PortOwners -join ",")
        } elseif ($runtime.LauncherRunning -and $runtime.Entry) {
            [string]$runtime.Entry.launcherPid
        } else {
            "-"
        }

        [pscustomobject]@{
            Name   = $service.Name
            Kind   = $service.Kind
            Port   = $service.Port
            Status = $runtime.Status
            PID    = $pidDisplay
            Url    = $service.Url
        }
    }

    $prunedEntries = foreach ($entry in $stateEntries) {
        if ($selectedNames -contains $entry.name) {
            if ($liveSelectedNames.Contains($entry.name)) {
                $entry
            }
            continue
        }

        $entry
    }

    if (@($prunedEntries).Count -ne $stateEntries.Count) {
        Write-StateEntries -Entries @($prunedEntries)
    }

    $rows |
        Format-Table -AutoSize |
        Out-String -Width 220 |
        Write-Host

    Write-Host ("Logs:  {0}" -f $script:LogRoot)
    Write-Host ("State: {0}" -f $script:StatePath)
}
