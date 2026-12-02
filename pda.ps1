param(
    [Parameter(Position = 0)]
    [string]$Command,

    [Parameter(Position = 1, ValueFromRemainingArguments = $true)]
    [string[]]$RestArgs
)

$ErrorActionPreference = 'Stop'

$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$AppId = 'ocorrencias.grupo2.pda.estga'
$MainActivity = "$AppId/.MainActivity"

# ---------------------------------------------------------------------
# Utilitários internos
# ---------------------------------------------------------------------

function Write-Info {
    param([string]$Message)
    Write-Host "-> $Message"
}

function Write-ErrMsg {
    param([string]$Message)
    Write-Host "[ERRO] $Message" -ForegroundColor Red
}

function Load-EnvFile {
    $envFile = Join-Path $ScriptDir '.env'
    if (-not (Test-Path $envFile)) {
        return
    }

    foreach ($rawLine in Get-Content -Path $envFile -Encoding UTF8) {
        $line = $rawLine.Trim()
        if ([string]::IsNullOrWhiteSpace($line) -or $line.StartsWith('#')) {
            continue
        }
        if ($line.StartsWith('export ')) {
            $line = $line.Substring(7).Trim()
        }
        $eqIndex = $line.IndexOf('=')
        if ($eqIndex -lt 1) {
            continue
        }

        $key = $line.Substring(0, $eqIndex).Trim()
        $val = $line.Substring($eqIndex + 1).Trim()

        if ($val.Length -ge 2) {
            if (($val.StartsWith('"') -and $val.EndsWith('"')) -or ($val.StartsWith("'") -and $val.EndsWith("'"))) {
                $val = $val.Substring(1, $val.Length - 2)
            }
        }

        $existing = [Environment]::GetEnvironmentVariable($key, 'Process')
        if ([string]::IsNullOrEmpty($existing)) {
            [Environment]::SetEnvironmentVariable($key, $val, 'Process')
        }
    }
}

function Test-HasPlaceholderEnv {
    foreach ($name in @('PDA_DB_URL', 'PDA_DB_UTILIZADOR', 'PDA_DB_PASSWORD', 'PDA_JWT_SEGREDO')) {
        $val = [Environment]::GetEnvironmentVariable($name, 'Process')
        if ([string]::IsNullOrWhiteSpace($val) -or ($val -match '<.*>')) {
            return $true
        }
    }
    return $false
}

function Require-EnvConfigured {
    $envFile = Join-Path $ScriptDir '.env'
    if ((-not (Test-Path $envFile)) -and [string]::IsNullOrWhiteSpace($env:PDA_DB_URL)) {
        Write-ErrMsg "Ficheiro '.env' não encontrado na raiz do projeto."
        Write-Host "Dica: corre '.\pda.ps1 setup' para copiar '.env.exemplo' para '.env' e preenche as credenciais da BD da UA."
        exit 1
    }
    if (Test-HasPlaceholderEnv) {
        Write-ErrMsg "O ficheiro '.env' ainda tem valores por preencher (<host>, <utilizador>, <password> ou <segredo-jwt>)."
        Write-Host "Dica: edita '$envFile' com as credenciais reais da BD da UA e volta a tentar."
        exit 1
    }
}

function Require-Jdk17 {
    $javaCmd = Get-Command java -ErrorAction SilentlyContinue
    if (-not $javaCmd) {
        Write-ErrMsg "JDK não encontrado no PATH (é necessário JDK 17 ou superior)."
        Write-Host "Dica: instala o JDK 17+ (ex.: Temurin/Adoptium) e configura JAVA_HOME."
        exit 1
    }

    $versionOutput = & java -version 2>&1
    $versionLine = ($versionOutput | Select-Object -First 1).ToString()
    if ($versionLine -match '"(\d+)(?:\.(\d+))?') {
        $major = [int]$Matches[1]
        if ($major -eq 1 -and $Matches[2]) {
            $major = [int]$Matches[2]
        }
        if ($major -lt 17) {
            Write-ErrMsg "JDK inválido ($versionLine). É necessário JDK 17 ou superior."
            exit 1
        }
        Write-Host "JDK: $versionLine (OK)"
    } else {
        Write-ErrMsg "Não foi possível determinar a versão do JDK ($versionLine)."
        exit 1
    }
}

function Find-AndroidSdk {
    foreach ($candidate in @($env:ANDROID_HOME, $env:ANDROID_SDK_ROOT)) {
        if (-not [string]::IsNullOrWhiteSpace($candidate) -and (Test-Path $candidate)) {
            return $candidate
        }
    }

    $localProps = Join-Path $ScriptDir 'local.properties'
    if (Test-Path $localProps) {
        foreach ($line in Get-Content -Path $localProps) {
            if ($line -match '^sdk\.dir=(.+)$') {
                $sdkPath = $Matches[1].Trim() -replace '\\\\', '\' -replace '\\:', ':'
                if (Test-Path $sdkPath) {
                    return $sdkPath
                }
            }
        }
    }

    if (-not [string]::IsNullOrWhiteSpace($env:LOCALAPPDATA)) {
        $defaultWin = Join-Path $env:LOCALAPPDATA 'Android\Sdk'
        if (Test-Path $defaultWin) {
            return $defaultWin
        }
    }

    return $null
}

function Resolve-Adb {
    $adbCmd = Get-Command adb -ErrorAction SilentlyContinue
    if ($adbCmd) {
        return $adbCmd.Source
    }
    $sdk = Find-AndroidSdk
    if ($sdk) {
        $candidate = Join-Path $sdk 'platform-tools\adb.exe'
        if (Test-Path $candidate) {
            return $candidate
        }
    }
    Write-ErrMsg "'adb' não encontrado. Instala os Android SDK Platform-Tools ou configura ANDROID_HOME."
    exit 1
}

function Resolve-Emulator {
    $emuCmd = Get-Command emulator -ErrorAction SilentlyContinue
    if ($emuCmd) {
        return $emuCmd.Source
    }
    $sdk = Find-AndroidSdk
    if ($sdk) {
        $candidate = Join-Path $sdk 'emulator\emulator.exe'
        if (Test-Path $candidate) {
            return $candidate
        }
    }
    Write-ErrMsg "'emulator' não encontrado. Instala o Android Emulator no SDK Manager do Android Studio."
    exit 1
}

function Require-AdbDevice {
    param([string]$AdbBin)
    $lines = & $AdbBin devices
    if ($LASTEXITCODE -ne 0) {
        Write-ErrMsg "Falha ao consultar dispositivos ADB."
        exit $LASTEXITCODE
    }
    $connected = $lines | Select-Object -Skip 1 | Where-Object { $_ -match '\s+device$' }
    if (-not $connected) {
        Write-ErrMsg "Nenhum emulador ou telemóvel Android detetado."
        Write-Host "Dica: arranca um emulador com '.\pda.ps1 emulador' ou liga um telemóvel por USB com depuração ativa."
        exit 1
    }
}

function Invoke-Gradlew {
    param([string[]]$GradleArgs)
    $gradlew = Join-Path $ScriptDir 'gradlew.bat'
    & $gradlew -p $ScriptDir @GradleArgs
    if ($LASTEXITCODE -ne 0) {
        exit $LASTEXITCODE
    }
}

function Require-Psql {
    Require-EnvConfigured
    if (-not (Get-Command psql -ErrorAction SilentlyContinue)) {
        Write-ErrMsg "'psql' não encontrado. Instala as ferramentas de cliente PostgreSQL (psql) para usar 'reset'."
        exit 1
    }
}

function Validate-SchemaName {
    param([string]$Schema)
    if ($Schema -notmatch '^[a-zA-Z_][a-zA-Z0-9_]*$') {
        Write-ErrMsg "Nome de schema inválido '$Schema'. Usa apenas letras, dígitos e '_'."
        exit 1
    }
}

function Invoke-Psql {
    param([string[]]$PsqlArgs)
    $psqlUrl = $env:PDA_DB_URL -replace '^jdbc:', ''
    $allArgs = @($psqlUrl, '-v', 'ON_ERROR_STOP=1')
    if (-not [string]::IsNullOrWhiteSpace($env:PDA_DB_UTILIZADOR)) {
        $allArgs += @('-U', $env:PDA_DB_UTILIZADOR)
    }
    $allArgs += $PsqlArgs

    $prevPgPassword = $env:PGPASSWORD
    try {
        if (-not [string]::IsNullOrWhiteSpace($env:PDA_DB_PASSWORD)) {
            $env:PGPASSWORD = $env:PDA_DB_PASSWORD
        }
        & psql @allArgs
        if ($LASTEXITCODE -ne 0) {
            Write-ErrMsg "Falha ao executar comando na BD PostgreSQL."
            Write-Host "Dica: confirma se estás na rede da UA ou com a VPN da UA ligada e se o '.env' está correto."
            exit $LASTEXITCODE
        }
    } finally {
        $env:PGPASSWORD = $prevPgPassword
    }
}

function Reset-Schema {
    param(
        [string]$TargetSchema,
        [bool]$SeedDemo
    )

    Validate-SchemaName -Schema $TargetSchema
    Write-Info "A repor o schema '$TargetSchema'..."

    Invoke-Psql -PsqlArgs @('-c', "DROP SCHEMA IF EXISTS `"$TargetSchema`" CASCADE; CREATE SCHEMA `"$TargetSchema`";")

    Write-Info "A aplicar migrações Flyway (inclui limites administrativos OSM) em '$TargetSchema'..."
    $prevSchema = $env:PDA_DB_SCHEMA
    try {
        $env:PDA_DB_SCHEMA = $TargetSchema
        Invoke-Gradlew -GradleArgs @(':server:run', '--args=migrate', '--quiet', '--console=plain')
    } finally {
        $env:PDA_DB_SCHEMA = $prevSchema
    }

    $seedFile = Join-Path $ScriptDir 'sql\test\090_seeds.sql'
    Write-Info "A carregar procedure de sementes de demonstração..."
    Invoke-Psql -PsqlArgs @('-c', "SET search_path TO `"$TargetSchema`", public;", '-f', $seedFile)

    if ($SeedDemo) {
        Write-Info "A executar pr_seed_demo()..."
        Invoke-Psql -PsqlArgs @('-c', "SET search_path TO `"$TargetSchema`", public; CALL pr_seed_demo();")
    }

    Write-Host "Concluído: schema '$TargetSchema' reposto com sucesso."
}

# ---------------------------------------------------------------------
# Subcomandos (uma função cmd_<nome> por subcomando)
# ---------------------------------------------------------------------

function cmd_ajuda {
    Write-Host @"
Uso: .\pda.ps1 <comando> [argumentos]

Comandos disponíveis:
  ajuda                Mostra esta lista de comandos
  setup                Verifica JDK 17+, Android SDK, cria .env a partir de .env.exemplo e testa ligação à BD
  db-teste             Testa a ligação à BD PostgreSQL da UA (versão, extensões, permissões e fn_ping)
  db-migrar            Aplica as migrações Flyway pendentes (esquema, dados OSM, referência e procedures)
  hash-password <pw>   Gera o hash BCrypt de uma password com o mesmo código do servidor
  reset                Repõe o schema de testes (PDA_TEST_SCHEMA, omissão: dev): migrações + sementes
  reset-demo           Repõe o schema de demonstração (PDA_DEMO_SCHEMA, omissão: pda_demo; pede confirmação)
  server               Arranca o servidor Ktor (:server:run) com o .env carregado
  desktop              Arranca a aplicação Desktop (:app:desktopApp:run) com o .env carregado
  apk                  Compila o APK de debug da aplicação Android (:app:androidApp:assembleDebug)
  emulador [avd]       Arranca um emulador Android (o indicado ou o primeiro AVD disponível)
  android              Instala o APK, ativa 'adb reverse' e abre a app no emulador/telemóvel
  gps <lat> <lon>      Simula a posição GPS no emulador (ex.: .\pda.ps1 gps 40.574 -8.444)
  ip                   Mostra o IP local deste PC na rede (para ligar telemóveis físicos)
  testes               Corre todas as verificações e testes do projeto (.\gradlew.bat check)
"@
}

function cmd_setup {
    Write-Info "A verificar pré-requisitos do ambiente..."
    Require-Jdk17

    $sdk = Find-AndroidSdk
    if (-not $sdk) {
        Write-ErrMsg "Android SDK não encontrado (ANDROID_HOME/ANDROID_SDK_ROOT não definido)."
        Write-Host "Dica: instala o Android SDK pelo Android Studio e define ANDROID_HOME (ex.: %LOCALAPPDATA%\Android\Sdk)."
        exit 1
    }
    $env:ANDROID_HOME = $sdk
    Write-Host "Android SDK: $sdk (OK)"

    $adbBin = Resolve-Adb
    Write-Host "ADB: $adbBin (OK)"

    $envFile = Join-Path $ScriptDir '.env'
    $envExample = Join-Path $ScriptDir '.env.exemplo'
    if (-not (Test-Path $envFile)) {
        if (-not (Test-Path $envExample)) {
            Write-ErrMsg "Ficheiro '.env.exemplo' não encontrado."
            exit 1
        }
        Copy-Item -Path $envExample -Destination $envFile
        Write-Host ""
        Write-Host "[AVISO] Ficheiro '.env' criado a partir de '.env.exemplo'." -ForegroundColor Yellow
        Write-Host "Preenche PDA_DB_URL, PDA_DB_UTILIZADOR, PDA_DB_PASSWORD e PDA_JWT_SEGREDO em '$envFile' e volta a correr '.\pda.ps1 setup'."
        exit 1
    }

    if (Test-HasPlaceholderEnv) {
        Write-ErrMsg "O ficheiro '.env' ainda contém placeholders (<host>, <utilizador>, <password> ou <segredo-jwt>)."
        Write-Host "Edita '$envFile' com os dados reais da BD da UA e volta a correr '.\pda.ps1 setup'."
        exit 1
    }

    Write-Host ".env: configurado (OK)"
    Write-Host ""
    Write-Info "A testar ligação à base de dados da UA..."
    cmd_db_teste
    Write-Host ""
    Write-Host "Setup concluído! Podes arrancar o servidor com '.\pda.ps1 server' e a app desktop com '.\pda.ps1 desktop'."
}

function cmd_db_teste {
    Require-EnvConfigured
    $argsList = @(':server:dbTeste', '--console=plain', '-q')
    if ($RestArgs) { $argsList += $RestArgs }
    Invoke-Gradlew -GradleArgs $argsList
}

function cmd_db_migrar {
    Require-EnvConfigured
    $schema = if ($env:PDA_DB_SCHEMA) { $env:PDA_DB_SCHEMA } else { 'dev' }
    Write-Info "A aplicar migrações Flyway no schema '$schema'..."
    $gradlew = Join-Path $ScriptDir 'gradlew.bat'
    $argsList = @(':server:run', '--args=migrate', '--console=plain', '-q')
    if ($RestArgs) { $argsList += $RestArgs }
    & $gradlew -p $ScriptDir @argsList
    if ($LASTEXITCODE -ne 0) {
        Write-ErrMsg "Falha ao aplicar migrações na BD."
        Write-Host "Dica: confirma se estás na rede da UA ou com a VPN da UA ligada e se as credenciais em '.env' estão corretas."
        exit $LASTEXITCODE
    }
}

function cmd_hash_password {
    $password = if ($RestArgs -and $RestArgs.Count -gt 0) { $RestArgs[0] } else { '' }
    if ([string]::IsNullOrEmpty($password)) {
        Write-ErrMsg "Password em falta."
        Write-Host "Uso: .\pda.ps1 hash-password <password>"
        exit 1
    }
    Invoke-Gradlew -GradleArgs @(':server:run', "--args=hash-password $password", '--quiet', '--console=plain')
}

function cmd_reset {
    $testSchema = if ($env:PDA_TEST_SCHEMA) { $env:PDA_TEST_SCHEMA } else { 'dev' }
    $demoSchema = if ($env:PDA_DEMO_SCHEMA) { $env:PDA_DEMO_SCHEMA } else { 'pda_demo' }
    if ($testSchema -eq $demoSchema -or $testSchema.ToLowerInvariant().Contains('demo')) {
        Write-ErrMsg "ABORTADO: '.\pda.ps1 reset' é proibido no schema de demonstração ('$testSchema'). Usa '.\pda.ps1 reset-demo'."
        exit 1
    }
    Require-Psql
    Reset-Schema -TargetSchema $testSchema -SeedDemo $true
}

function cmd_reset_demo {
    $demoSchema = if ($env:PDA_DEMO_SCHEMA) { $env:PDA_DEMO_SCHEMA } else { 'pda_demo' }
    Write-Host "[AVISO] Isto vai apagar e recriar o schema de DEMONSTRAÇÃO ('$demoSchema')." -ForegroundColor Yellow
    $confirm = Read-Host "Escreve 'demo' para confirmar"
    if ($confirm -ne 'demo') {
        Write-Host "Cancelado."
        exit 1
    }
    Require-Psql
    Reset-Schema -TargetSchema $demoSchema -SeedDemo $true
}

function cmd_server {
    Require-EnvConfigured
    $porta = if ($env:PDA_PORTA) { $env:PDA_PORTA } else { '8080' }
    $schema = if ($env:PDA_DB_SCHEMA) { $env:PDA_DB_SCHEMA } else { 'dev' }
    Write-Info "A arrancar o servidor Ktor (porta $porta, schema '$schema')..."
    $argsList = @(':server:run', '--console=plain')
    if ($RestArgs) { $argsList += $RestArgs }
    Invoke-Gradlew -GradleArgs $argsList
}

function cmd_desktop {
    Write-Info "A arrancar a aplicação Desktop..."
    $argsList = @(':app:desktopApp:run', '--console=plain')
    if ($RestArgs) { $argsList += $RestArgs }
    Invoke-Gradlew -GradleArgs $argsList
}

function cmd_apk {
    Write-Info "A compilar o APK de debug..."
    $argsList = @(':app:androidApp:assembleDebug', '--console=plain')
    if ($RestArgs) { $argsList += $RestArgs }
    Invoke-Gradlew -GradleArgs $argsList

    $apkDir = Join-Path $ScriptDir 'app\androidApp\build\outputs\apk\debug'
    if (Test-Path $apkDir) {
        $apkFile = Get-ChildItem -Path $apkDir -Filter '*.apk' | Select-Object -First 1
        if ($apkFile) {
            Write-Host "APK gerado em: $($apkFile.FullName)"
        }
    }
}

function cmd_emulador {
    $emuBin = Resolve-Emulator
    $avdName = if ($RestArgs -and $RestArgs.Count -gt 0) { $RestArgs[0] } else { '' }

    if ([string]::IsNullOrWhiteSpace($avdName)) {
        $avds = & $emuBin -list-avds
        $avdName = ($avds | Select-Object -First 1)
        if ([string]::IsNullOrWhiteSpace($avdName)) {
            Write-ErrMsg "Nenhum AVD encontrado."
            Write-Host "Dica: cria um dispositivo virtual no Android Studio (Device Manager) e volta a correr '.\pda.ps1 emulador'."
            exit 1
        }
        $avdName = $avdName.Trim()
    }

    Write-Info "A arrancar emulador '$avdName'..."
    Start-Process -FilePath $emuBin -ArgumentList @('-avd', $avdName) | Out-Null
    Write-Host "Emulador '$avdName' iniciado em segundo plano. Aguarda que termine o arranque e depois corre '.\pda.ps1 android'."
}

function cmd_android {
    $adbBin = Resolve-Adb
    Require-AdbDevice -AdbBin $adbBin

    Write-Info "A compilar e instalar a app Android..."
    $argsList = @(':app:androidApp:installDebug', '--console=plain')
    if ($RestArgs) { $argsList += $RestArgs }
    Invoke-Gradlew -GradleArgs $argsList

    $port = if ($env:PDA_PORTA) { $env:PDA_PORTA } else { '8080' }
    Write-Info "A configurar 'adb reverse tcp:$port tcp:$port'..."
    & $adbBin reverse "tcp:$port" "tcp:$port" | Out-Null
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

    Write-Info "A abrir a aplicação ($MainActivity)..."
    & $adbBin shell am start -n $MainActivity
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}

function cmd_gps {
    if (-not $RestArgs -or $RestArgs.Count -lt 2) {
        Write-ErrMsg "Latitude e longitude são obrigatórias."
        Write-Host "Uso: .\pda.ps1 gps <lat> <lon>  (ex.: .\pda.ps1 gps 40.574 -8.444)"
        exit 1
    }
    $lat = $RestArgs[0]
    $lon = $RestArgs[1]
    if (($lat -notmatch '^-?\d+(\.\d+)?$') -or ($lon -notmatch '^-?\d+(\.\d+)?$')) {
        Write-ErrMsg "Coordenadas inválidas: lat='$lat', lon='$lon'. Usa números decimais (ex.: 40.574 -8.444)."
        exit 1
    }

    $adbBin = Resolve-Adb
    Require-AdbDevice -AdbBin $adbBin

    # No comando 'adb emu geo fix', a longitude vem primeiro (<lon> <lat>)
    Write-Info "A definir GPS no emulador: lat=$lat, lon=$lon (adb emu geo fix $lon $lat)..."
    & $adbBin emu geo fix $lon $lat
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}

function cmd_ip {
    $ipObj = Get-NetIPAddress -AddressFamily IPv4 -ErrorAction SilentlyContinue |
        Where-Object {
            $_.IPAddress -notlike '127.*' -and
            $_.IPAddress -notlike '169.254.*' -and
            $_.PrefixOrigin -ne 'WellKnown'
        } |
        Sort-Object InterfaceMetric |
        Select-Object -First 1

    if (-not $ipObj) {
        Write-ErrMsg "Não foi possível determinar o IP local na rede."
        exit 1
    }

    $port = if ($env:PDA_PORTA) { $env:PDA_PORTA } else { '8080' }
    Write-Host "IP local: $($ipObj.IPAddress)"
    Write-Host "URL do servidor na rede local: http://$($ipObj.IPAddress):$port"
}

function cmd_testes {
    Write-Info "A correr todas as verificações e testes (.\gradlew.bat check)..."
    $argsList = @('check', '--console=plain')
    if ($RestArgs) { $argsList += $RestArgs }
    Invoke-Gradlew -GradleArgs $argsList
}

# ---------------------------------------------------------------------
# Ponto de entrada
# ---------------------------------------------------------------------

Load-EnvFile

switch ($Command) {
    { $_ -in @('ajuda', 'help', '-h', '--help') } { cmd_ajuda }
    'setup'         { cmd_setup }
    'db-teste'      { cmd_db_teste }
    'db-migrar'     { cmd_db_migrar }
    'hash-password' { cmd_hash_password }
    'reset'         { cmd_reset }
    'reset-demo'    { cmd_reset_demo }
    'server'        { cmd_server }
    'desktop'       { cmd_desktop }
    'apk'           { cmd_apk }
    'emulador'      { cmd_emulador }
    'android'       { cmd_android }
    'gps'           { cmd_gps }
    'ip'            { cmd_ip }
    'testes'        { cmd_testes }
    default {
        if (-not [string]::IsNullOrWhiteSpace($Command)) {
            Write-ErrMsg "Comando desconhecido: '$Command'"
        }
        cmd_ajuda
        exit 1
    }
}
