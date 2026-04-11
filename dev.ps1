[CmdletBinding()]
param(
    [ValidateSet("backend", "frontend", "db", "all", "build-backend")]
    [string]$Target = "all"
)

$ErrorActionPreference = "Stop"

$repoRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$backendDir = Join-Path $repoRoot "backend"
$frontendDir = Join-Path $repoRoot "frontend"
$envFile = Join-Path $repoRoot ".env.local"

function Load-DotEnv {
    param([string]$Path)

    if (-not (Test-Path -LiteralPath $Path)) {
        return
    }

    Get-Content -LiteralPath $Path | ForEach-Object {
        $line = $_.Trim()
        if (-not $line -or $line.StartsWith("#")) {
            return
        }

        $parts = $line.Split("=", 2)
        if ($parts.Count -ne 2) {
            return
        }

        $name = $parts[0].Trim()
        $value = $parts[1].Trim()

        if (
            ($value.StartsWith('"') -and $value.EndsWith('"')) -or
            ($value.StartsWith("'") -and $value.EndsWith("'"))
        ) {
            $value = $value.Substring(1, $value.Length - 2)
        }

        Set-Item -Path "Env:$name" -Value $value
    }
}

function Require-Command {
    param(
        [string]$Name,
        [string]$Hint
    )

    if (-not (Get-Command $Name -ErrorAction SilentlyContinue)) {
        throw "$Name is not available. $Hint"
    }
}

function Start-Database {
    Require-Command -Name "docker" -Hint "Install Docker Desktop or start MySQL locally and skip 'dev db'."
    Push-Location $backendDir
    try {
        docker compose up -d
    }
    finally {
        Pop-Location
    }
}

function Start-Backend {
    Require-Command -Name "mvn" -Hint "Install Maven and make sure it is on PATH."
    Push-Location $backendDir
    try {
        mvn -f api-gateway/pom.xml spring-boot:run "-Dspring-boot.run.profiles=dev"
    }
    finally {
        Pop-Location
    }
}

function Build-Backend {
    Require-Command -Name "mvn" -Hint "Install Maven and make sure it is on PATH."
    Push-Location $backendDir
    try {
        mvn clean install
    }
    finally {
        Pop-Location
    }
}

function Start-Frontend {
    Require-Command -Name "npm" -Hint "Install Node.js and npm, then run npm install in the frontend if needed."
    Push-Location $frontendDir
    try {
        npm run dev
    }
    finally {
        Pop-Location
    }
}

Load-DotEnv -Path $envFile

switch ($Target) {
    "db" {
        Start-Database
    }
    "backend" {
        Start-Backend
    }
    "frontend" {
        Start-Frontend
    }
    "build-backend" {
        Build-Backend
    }
    "all" {
        $backendCommand = @(
            "-NoExit",
            "-ExecutionPolicy", "Bypass",
            "-File", "`"$PSCommandPath`"",
            "backend"
        )
        $frontendCommand = @(
            "-NoExit",
            "-ExecutionPolicy", "Bypass",
            "-File", "`"$PSCommandPath`"",
            "frontend"
        )

        Write-Host "Starting backend and frontend in separate PowerShell windows..."
        Start-Process powershell -ArgumentList $backendCommand -WorkingDirectory $backendDir | Out-Null
        Start-Process powershell -ArgumentList $frontendCommand -WorkingDirectory $frontendDir | Out-Null
    }
    default {
        throw "Unsupported target: $Target"
    }
}
