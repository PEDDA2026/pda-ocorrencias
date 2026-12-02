param(
    [Parameter(Position = 0)]
    [string]$Command,

    [Parameter(Position = 1, ValueFromRemainingArguments = $true)]
    [string[]]$ExtraArgs
)

$ErrorActionPreference = "Stop"
$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$EnvFile = Join-Path $ScriptDir ".env"

# Load .env if present (without overriding existing environment variables)
if (Test-Path $EnvFile) {
    Get-Content $EnvFile | ForEach-Object {
        $line = $_.Trim()
        if ($line -and -not $line.StartsWith("#")) {
            if ($line.StartsWith("export ")) {
                $line = $line.Substring(7).Trim()
            }
            $eqIdx = $line.IndexOf("=")
            if ($eqIdx -gt 0) {
                $key = $line.Substring(0, $eqIdx).Trim()
                $val = $line.Substring($eqIdx + 1).Trim()
                if (($val.StartsWith('"') -and $val.EndsWith('"') -and $val.Length -ge 2) -or
                    ($val.StartsWith("'") -and $val.EndsWith("'") -and $val.Length -ge 2)) {
                    $val = $val.Substring(1, $val.Length - 2)
                }
                if (-not [System.Environment]::GetEnvironmentVariable($key)) {
                    [System.Environment]::SetEnvironmentVariable($key, $val)
                }
            }
        }
    }
}

$TestSchema = if ($env:PDA_TEST_SCHEMA) { $env:PDA_TEST_SCHEMA } else { "dev" }
$DemoSchema = if ($env:PDA_DEMO_SCHEMA) { $env:PDA_DEMO_SCHEMA } else { "pda_demo" }

function Show-Usage {
    Write-Host "Usage: .\pda.ps1 <command>"
    Write-Host ""
    Write-Host "Commands:"
    Write-Host "  db-teste            Testa a ligação à BD PostgreSQL (versão, extensões, permissões e fn_ping)"
    Write-Host "  hash-password <pw>  Generate password hash using the server CLI"
    Write-Host "  reset               Wipe and reseed PDA_TEST_SCHEMA (default: dev)"
    Write-Host "  reset-demo          Wipe and reseed PDA_DEMO_SCHEMA (default: pda_demo; asks confirmation)"
}

function Require-DbEnv {
    if (-not $env:PDA_DB_URL) {
        throw "Set PDA_DB_URL in environment or .env"
    }
    if (-not (Get-Command "psql" -ErrorAction SilentlyContinue)) {
        throw "'psql' command not found. Install PostgreSQL client tools."
    }
}

function Validate-SchemaName {
    param([string]$Schema)
    if ($Schema -notmatch '^[a-zA-Z_][a-zA-Z0-9_]*$') {
        throw "Invalid schema name '$Schema'. Use letters, digits, and '_' only."
    }
}

function Invoke-Psql {
    param(
        [string[]]$PsqlArgs,
        [string]$StdinSql
    )

    $psqlUrl = $env:PDA_DB_URL -replace '^jdbc:', ''
    $argsList = @($psqlUrl, "-v", "ON_ERROR_STOP=1")
    if ($env:PDA_DB_UTILIZADOR) {
        $argsList += @("-U", $env:PDA_DB_UTILIZADOR)
    }
    if ($PsqlArgs) {
        $argsList += $PsqlArgs
    }

    $prevPgPassword = $env:PGPASSWORD
    try {
        if ($env:PDA_DB_PASSWORD) {
            $env:PGPASSWORD = $env:PDA_DB_PASSWORD
        }
        if ($StdinSql) {
            $StdinSql | & psql @argsList
        } else {
            & psql @argsList
        }
        if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    } finally {
        if ($null -eq $prevPgPassword) {
            Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue
        } else {
            $env:PGPASSWORD = $prevPgPassword
        }
    }
}

function Reset-Schema {
    param([string]$TargetSchema, [bool]$SeedDemo)

    Validate-SchemaName -Schema $TargetSchema
    Write-Host "-> Resetting schema '$TargetSchema'..."
    Invoke-Psql -PsqlArgs @("-c", "DROP SCHEMA IF EXISTS `"$TargetSchema`" CASCADE; CREATE SCHEMA `"$TargetSchema`";")

    Write-Host "-> Running migrations on '$TargetSchema'..."
    $prevSchema = $env:PDA_DB_SCHEMA
    try {
        $env:PDA_DB_SCHEMA = $TargetSchema
        & "$ScriptDir\gradlew.bat" -p "$ScriptDir" ":server:run" "--args=migrate" "--quiet"
        if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    } finally {
        if ($null -eq $prevSchema) {
            Remove-Item Env:PDA_DB_SCHEMA -ErrorAction SilentlyContinue
        } else {
            $env:PDA_DB_SCHEMA = $prevSchema
        }
    }

    Write-Host "-> Loading demo seed procedure..."
    $seedsFile = Join-Path $ScriptDir "sql\test\090_seeds.sql"
    Invoke-Psql -PsqlArgs @("-c", "SET search_path TO `"$TargetSchema`", geo, public;", "-f", $seedsFile)

    if ($SeedDemo) {
        Write-Host "-> Running pr_seed_demo()..."
        Invoke-Psql -PsqlArgs @("-c", "SET search_path TO `"$TargetSchema`", geo, public; CALL pr_seed_demo();")
    }

    Write-Host "Done."
}

switch ($Command) {
    "db-teste" {
        & "$ScriptDir\gradlew.bat" -p "$ScriptDir" ":server:dbTeste" "--console=plain" "-q" @ExtraArgs
        exit $LASTEXITCODE
    }
    "hash-password" {
        $password = if ($ExtraArgs -and $ExtraArgs.Count -ge 1) { $ExtraArgs[0] } else { $null }
        if (-not $password) {
            Write-Error "Usage: .\pda.ps1 hash-password <password>"
            exit 1
        }
        & "$ScriptDir\gradlew.bat" -p "$ScriptDir" ":server:run" "--args=hash-password $password" "--quiet" "--console=plain"
        exit $LASTEXITCODE
    }
    "reset" {
        if ($TestSchema -eq $DemoSchema -or $TestSchema -match "demo") {
            Write-Error "ABORTED: reset is forbidden on demo schema ('$TestSchema')."
            exit 1
        }
        Require-DbEnv
        Reset-Schema -TargetSchema $TestSchema -SeedDemo $true
    }
    "reset-demo" {
        Write-Warning "This will wipe and reseed the DEMO schema ('$DemoSchema')."
        $confirm = Read-Host "Type 'demo' to confirm"
        if ($confirm -ne "demo") {
            Write-Host "Cancelled."
            exit 1
        }
        Require-DbEnv
        Reset-Schema -TargetSchema $DemoSchema -SeedDemo $true
    }
    { $_ -in @("-h", "--help", "help") } {
        Show-Usage
        exit 0
    }
    default {
        if ($Command) {
            Write-Error "Unknown command: $Command"
        }
        Show-Usage
        exit 1
    }
}
