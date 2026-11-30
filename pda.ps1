param(
    [Parameter(Position = 0)]
    [string]$Command,

    [Parameter(ValueFromRemainingArguments = $true)]
    [string[]]$ExtraArgs
)

$ErrorActionPreference = "Stop"
$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path

function Show-Usage {
    Write-Host "Uso: .\pda.ps1 <comando>"
    Write-Host ""
    Write-Host "Comandos disponíveis:"
    Write-Host "  db-teste    Testa a ligação à BD PostgreSQL (versão, extensões, permissões e fn_ping)"
}

if ([string]::IsNullOrWhiteSpace($Command)) {
    Show-Usage
    exit 1
}

switch ($Command) {
    "db-teste" {
        & "$ScriptDir\gradlew.bat" -p "$ScriptDir" ":server:dbTeste" "--console=plain" "-q" @ExtraArgs
        exit $LASTEXITCODE
    }
    { $_ -in "-h", "--help", "help" } {
        Show-Usage
        exit 0
    }
    default {
        Write-Error "Comando desconhecido: $Command"
        Show-Usage
        exit 1
    }
}
