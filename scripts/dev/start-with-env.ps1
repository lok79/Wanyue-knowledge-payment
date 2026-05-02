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

function Import-EnvFile {
    param(
        [Parameter(Mandatory)]
        [string]$Path
    )

    if (-not (Test-Path -LiteralPath $Path)) {
        return $false
    }

    Write-Host "Loading env from $Path"
    foreach ($line in (Get-Content -LiteralPath $Path)) {
        $trimmed = $line.Trim()
        if ([string]::IsNullOrWhiteSpace($trimmed) -or $trimmed.StartsWith("#")) {
            continue
        }

        $pair = $trimmed -split "=", 2
        if ($pair.Count -ne 2) {
            continue
        }

        $name = $pair[0].Trim()
        $value = $pair[1].Trim()
        if ([string]::IsNullOrWhiteSpace($name)) {
            continue
        }

        # Support quoted values in .env (single or double quotes).
        if (($value.StartsWith('"') -and $value.EndsWith('"')) -or ($value.StartsWith("'") -and $value.EndsWith("'"))) {
            $value = $value.Substring(1, $value.Length - 2)
        }

        Set-Item -Path ("Env:" + $name) -Value $value
    }

    return $true
}

function Escape-JsLiteral {
    param([string]$Value)
    if ($null -eq $Value) {
        $Value = ""
    }
    return $Value.Replace("\", "\\").Replace("'", "\'")
}

function Write-AliPlayerConfigFiles {
    param(
        [Parameter(Mandatory)]
        [string]$RepoRoot
    )

    $domain = [Environment]::GetEnvironmentVariable("ALIPLAYER_LICENSE_DOMAIN")
    $key = [Environment]::GetEnvironmentVariable("ALIPLAYER_LICENSE_KEY")
    if ([string]::IsNullOrWhiteSpace($domain)) {
        $domain = "lok779.icu"
    }

    $js = @(
        ";(function () {"
        "  window.__WANYUE_ALIPLAYER__ = {"
        ("    domain: '" + (Escape-JsLiteral $domain) + "',")
        ("    key: '" + (Escape-JsLiteral $key) + "'")
        "  };"
        "})();"
        ""
    ) -join [Environment]::NewLine

    $targets = @(
        (Join-Path $RepoRoot "frontend\admin-web\public\aliplayer-config.local.js"),
        (Join-Path $RepoRoot "frontend\user-app\src\static\aliplayer-config.local.js")
    )

    foreach ($target in $targets) {
        $parent = Split-Path -Parent $target
        if (-not (Test-Path -LiteralPath $parent)) {
            New-Item -ItemType Directory -Path $parent | Out-Null
        }
        Set-Content -LiteralPath $target -Value $js -Encoding UTF8
    }

    Write-Host "AliPlayer local config generated."
}

$repoRoot = Get-RepoRoot
$loadedMainEnv = Import-EnvFile -Path (Join-Path $repoRoot ".env")
if (-not $loadedMainEnv) {
    Write-Warning ".env not found at repository root. Starting with existing environment variables only."
}

$loadedPlayerEnv = Import-EnvFile -Path (Join-Path $repoRoot ".env.player")
if (-not $loadedPlayerEnv) {
    Write-Warning ".env.player not found. AliPlayer key will use current environment or stay empty."
}

Write-AliPlayerConfigFiles -RepoRoot $repoRoot

$startScript = Join-Path $PSScriptRoot "start-all.ps1"
& $startScript -BackendGroup $BackendGroup -BackendOnly:$BackendOnly -FrontendOnly:$FrontendOnly -SkipBuild:$SkipBuild -Force:$Force
