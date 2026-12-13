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

    $prevErrorAction = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    $versionOutput = & java -version 2>&1
    $ErrorActionPreference = $prevErrorAction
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

    foreach ($candidate in @($env:ANDROID_HOME, $env:ANDROID_SDK_ROOT)) {
        if (-not [string]::IsNullOrWhiteSpace($candidate) -and (Test-Path $candidate)) {
            return $candidate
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
# Mapa (PEDDA-57): gerar o portugal.mbtiles a partir da fonte e servir/verificar o contentor
# ---------------------------------------------------------------------
# Nota: no Windows PowerShell 5.1, ler o stderr do docker com $ErrorActionPreference = 'Stop'
# rebenta o script; por isso as funções que o fazem põem 'Continue' (só dentro delas).

$MapaDir = Join-Path $ScriptDir 'mapa\dados'
$MapaMbtiles = Join-Path $MapaDir 'portugal.mbtiles'
$MapaPbf = Join-Path $MapaDir 'portugal-latest.osm.pbf'
# Fonte: OpenStreetMap de Portugal na Geofabrik (publica um .md5 ao lado de cada ficheiro)
$MapaPbfUrl = 'https://download.geofabrik.de/europe/portugal/portugal-latest.osm.pbf'
$MapaPlanetiler = 'ghcr.io/onthegomap/planetiler:0.10.2'
$MapaMinMb = 200                  # o de Portugal tem ~400 MB; abaixo disto a geração ficou a meio
$MapaTileTeste = '14/7797/6165'   # campus da UA (Aveiro)
$MapaTileMinBytes = 8000          # um tile com ruas tem ~30 KB; um tile sem dados tem ~2 KB
$MapaUrlInternoOmissao = 'http://127.0.0.1:8081/styles/pda'
$MapaUrlInternoAntigo = 'http://127.0.0.1:8081/styles/basic-preview'   # antes dos limites; já não existe
$MapaContentor = 'pda-tiles'
$script:MapaMotivo = ''

# Limites administrativos (CAOP2025, DGT): linhas no mapa + "em que freguesia fica este ponto"
$LimitesDir = Join-Path $MapaDir 'caop'                           # zips da DGT e ficheiros intermédios
$LimitesMbtiles = Join-Path $MapaDir 'caop2025.mbtiles'           # tiles vetoriais para o estilo "pda"
$LimitesFreguesias = Join-Path $MapaDir 'freguesias.geojsonl'     # polígonos lidos pelo servidor (GET /geo/freguesia)
$LimitesFreguesiasEnv = 'mapa/dados/freguesias.geojsonl'          # o mesmo, relativo à raiz (vai para o .env)
$LimitesUrlBase = 'https://geo2.dgterritorio.gov.pt/caop'
$LimitesZips = @('CAOP_Continente_2025-gpkg.zip', 'CAOP_RAA_2025-gpkg.zip', 'CAOP_RAM_2025-gpkg.zip')
$LimitesGdal = 'ghcr.io/osgeo/gdal:alpine-small-3.12.1'
$LimitesTippecanoe = 'pda-tippecanoe:2.79.0'                      # imagem local (mapa\limites\tippecanoe\Dockerfile)
$LimitesMinMb = 10                                                # o caop2025.mbtiles tem ~32 MB
$LimitesMinFreguesias = 3200                                      # a CAOP2025 tem 3259
$script:LimitesMotivo = ''
$script:ContainerEngine = ''
$script:MapaLanca = $false        # no setup/server, um erro do mapa lança exceção em vez de sair

function Write-WarnMsg {
    param([string]$Message)
    Write-Host "[AVISO] $Message" -ForegroundColor Yellow
}

function Stop-Mapa {
    param([string]$Message, [string]$Dica)
    Write-ErrMsg $Message
    if ($Dica) { Write-Host "Dica: $Dica" }
    if ($script:MapaLanca) { throw $Message }
    exit 1
}

# Docker ou Podman (o que estiver disponível); decide uma vez
function Get-ContainerEngine {
    if ($script:ContainerEngine) { return $script:ContainerEngine }
    $ErrorActionPreference = 'Continue'
    if (Get-Command docker -ErrorAction SilentlyContinue) {
        docker info *> $null
        if ($LASTEXITCODE -eq 0) { $script:ContainerEngine = 'docker'; return 'docker' }
    }
    if (Get-Command podman -ErrorAction SilentlyContinue) { $script:ContainerEngine = 'podman'; return 'podman' }
    if (Get-Command docker -ErrorAction SilentlyContinue) {
        Stop-Mapa "O Docker Desktop não está a correr." "abre o Docker Desktop, espera que fique pronto e corre '.\pda.ps1 mapa'."
    }
    Stop-Mapa "Docker não encontrado (é preciso para o contentor do mapa)." "instala o Docker Desktop com 'winget install Docker.DockerDesktop' e corre '.\pda.ps1 mapa'."
}

function Get-MapaUrlInterno {
    if ($env:PDA_TILES_INTERNO_URL) { return $env:PDA_TILES_INTERNO_URL.TrimEnd('/') }
    return $MapaUrlInternoOmissao
}

function Get-MapaOrigemInterna {
    return [regex]::Match((Get-MapaUrlInterno), '^https?://[^/]+').Value
}

function Get-MapaTamanhoMb {
    param([string]$Path)
    return [int][math]::Floor((Get-Item $Path).Length / 1MB)
}

# $true se o portugal.mbtiles parece bom; senão deixa o motivo em $script:MapaMotivo
function Test-MapaFicheiro {
    $script:MapaMotivo = ''
    if (-not (Test-Path $MapaMbtiles)) { $script:MapaMotivo = 'não existe'; return $false }
    $buf = New-Object byte[] 15
    $fs = [System.IO.File]::OpenRead($MapaMbtiles)
    try { [void]$fs.Read($buf, 0, 15) } finally { $fs.Close() }
    if ([System.Text.Encoding]::ASCII.GetString($buf) -ne 'SQLite format 3') {
        $script:MapaMotivo = 'não é um ficheiro .mbtiles (ficou estragado)'; return $false
    }
    $mb = Get-MapaTamanhoMb $MapaMbtiles
    if ($mb -lt $MapaMinMb) { $script:MapaMotivo = "tem só $mb MB, esperado ~400 MB (a geração ficou a meio)"; return $false }
    return $true
}

# O "latest" da Geofabrik redireciona (para http, que o PowerShell recusa) para o ficheiro do dia,
# ex. portugal-261206.osm.pbf. Pedimos esse diretamente por https: não muda a meio do download
# e tem o seu próprio .md5.
function Get-MapaUrlPbfDatado {
    try {
        $req = [System.Net.HttpWebRequest]::Create($MapaPbfUrl)
        $req.Method = 'HEAD'
        $req.AllowAutoRedirect = $false
        $resp = $req.GetResponse()
        $loc = $resp.Headers['Location']
        $resp.Close()
        if ($loc) {
            return $MapaPbfUrl.Substring(0, $MapaPbfUrl.LastIndexOf('/') + 1) + $loc.Substring($loc.LastIndexOf('/') + 1)
        }
    } catch { }
    return $MapaPbfUrl
}

# Descarrega o OpenStreetMap de Portugal e confirma-o com o .md5 da Geofabrik
function Save-MapaPbf {
    [Net.ServicePointManager]::SecurityProtocol = [Net.ServicePointManager]::SecurityProtocol -bor [Net.SecurityProtocolType]::Tls12
    $ProgressPreference = 'SilentlyContinue'   # acelera muito o Invoke-WebRequest
    $url = Get-MapaUrlPbfDatado
    $parcial = "$MapaPbf.parcial"
    Write-Info "A descarregar $url (~430 MB)..."
    try { Invoke-WebRequest $url -OutFile $parcial -UseBasicParsing }
    catch {
        Remove-Item $parcial -ErrorAction SilentlyContinue
        Stop-Mapa "Falhou o download do OpenStreetMap de Portugal." "confirma a ligação à internet e volta a correr '.\pda.ps1 mapa'."
    }
    $md5File = "$MapaPbf.md5"
    try { Invoke-WebRequest "$url.md5" -OutFile $md5File -UseBasicParsing }
    catch {
        Remove-Item $parcial -ErrorAction SilentlyContinue
        Stop-Mapa "Não foi possível obter $url.md5 para verificar o download." "a Geofabrik pode estar em baixo; volta a correr '.\pda.ps1 mapa' daqui a pouco."
    }
    $esperado = ((Get-Content $md5File -Raw).Trim() -split '\s+')[0]
    Remove-Item $md5File -ErrorAction SilentlyContinue
    $obtido = (Get-FileHash $parcial -Algorithm MD5).Hash.ToLower()
    if ($obtido -ne $esperado.ToLower()) {
        Remove-Item $parcial -ErrorAction SilentlyContinue
        Stop-Mapa "O download não bate certo com o .md5 da Geofabrik (ficou corrompido e foi apagado)." "volta a correr '.\pda.ps1 mapa'."
    }
    Move-Item $parcial $MapaPbf -Force
    Write-Host "OpenStreetMap de Portugal: verificado com o .md5 da Geofabrik (OK)"
}

# Gera mapa\dados\portugal.mbtiles com o Planetiler (num contentor, sem precisar de Java 21)
function New-Mapa {
    $eng = Get-ContainerEngine
    New-Item -ItemType Directory -Force -Path $MapaDir | Out-Null
    $livre = [int]((Get-PSDrive -Name (Get-Item $MapaDir).PSDrive.Name).Free / 1MB)
    if ($livre -lt 3000) { Stop-Mapa "Pouco espaço em disco: $livre MB livres; a geração do mapa precisa de ~3 GB." "liberta espaço (vê-o com 'Get-PSDrive C') e corre '.\pda.ps1 mapa'." }
    Write-Info "A gerar o mapa de Portugal a partir do OpenStreetMap (1x, ~15 min, ~1,3 GB de downloads, alguns GB de RAM)..."

    if (-not (Test-Path $MapaPbf)) { Save-MapaPbf }

    # Polígonos de água: o servidor oficial às vezes está em baixo -> mirror da FAU (data mais recente)
    $ProgressPreference = 'SilentlyContinue'
    $mirror = 'https://ftp.fau.de/mirrors/openstreetmapdata.com-archive'
    $extra = @()
    try {
        $datas = [regex]::Matches((Invoke-WebRequest "$mirror/" -UseBasicParsing).Content, '\d{4}-\d{2}-\d{2}/') |
            ForEach-Object { $_.Value } | Sort-Object -Unique -Descending | Select-Object -First 6
        foreach ($d in $datas) {
            if ((Invoke-WebRequest "$mirror/$d" -UseBasicParsing).Content -match 'water-polygons-split-3857\.zip') {
                $extra = @("--water-polygons-url=$mirror/${d}water-polygons-split-3857.zip"); break
            }
        }
    } catch { }

    # Gera para um ficheiro à parte: se falhar a meio, o mapa anterior (se houver) não se estraga
    $novo = Join-Path $MapaDir 'portugal-novo.mbtiles'
    Remove-Item $novo -ErrorAction SilentlyContinue
    $ErrorActionPreference = 'Continue'
    & $eng run --rm -v "${MapaDir}:/data" $MapaPlanetiler `
        --osm-path=/data/portugal-latest.osm.pbf --download --output=/data/portugal-novo.mbtiles --force @extra | Out-Host
    $codigo = $LASTEXITCODE
    $ErrorActionPreference = 'Stop'
    if ($codigo -ne 0) {
        Remove-Item $novo -ErrorAction SilentlyContinue
        Stop-Mapa "O Planetiler falhou (ver as mensagens acima)." "volta a correr '.\pda.ps1 mapa'; se o erro falar do .osm.pbf, corre '.\pda.ps1 tiles' (descarrega-o de novo)."
    }
    Remove-Item -Recurse -Force (Join-Path $MapaDir 'sources'), (Join-Path $MapaDir 'tmp') -ErrorAction SilentlyContinue
    Move-Item $novo $MapaMbtiles -Force
    if (-not (Test-MapaFicheiro)) { Stop-Mapa "O mapa gerado não é válido: $($script:MapaMotivo)." "gera-o de novo com '.\pda.ps1 tiles'." }
    Write-Host "Mapa gerado: $MapaMbtiles ($(Get-MapaTamanhoMb $MapaMbtiles) MB) (OK)"
}

# Conta as linhas de um ficheiro sem o carregar todo para memória
function Get-NumeroLinhas {
    param([string]$Path)
    $n = 0
    foreach ($linha in [System.IO.File]::ReadLines($Path)) { $n++ }
    return $n
}

# $true se o caop2025.mbtiles e o freguesias.geojsonl parecem bons; senão deixa o motivo em $script:LimitesMotivo
function Test-Limites {
    $script:LimitesMotivo = ''
    if (-not (Test-Path $LimitesMbtiles)) { $script:LimitesMotivo = "'$LimitesMbtiles' não existe"; return $false }
    $buf = New-Object byte[] 15
    $fs = [System.IO.File]::OpenRead($LimitesMbtiles)
    try { [void]$fs.Read($buf, 0, 15) } finally { $fs.Close() }
    if ([System.Text.Encoding]::ASCII.GetString($buf) -ne 'SQLite format 3' -or (Get-MapaTamanhoMb $LimitesMbtiles) -lt $LimitesMinMb) {
        $script:LimitesMotivo = "'$LimitesMbtiles' está estragado ou incompleto"; return $false
    }
    if (-not (Test-Path $LimitesFreguesias)) { $script:LimitesMotivo = "'$LimitesFreguesias' não existe"; return $false }
    $n = Get-NumeroLinhas $LimitesFreguesias
    if ($n -lt $LimitesMinFreguesias) { $script:LimitesMotivo = "'$LimitesFreguesias' tem só $n freguesias (esperadas 3259)"; return $false }
    return $true
}

# Descarrega da DGT os zips da CAOP2025 que faltarem (~140 MB no total)
function Save-Limites {
    [Net.ServicePointManager]::SecurityProtocol = [Net.ServicePointManager]::SecurityProtocol -bor [Net.SecurityProtocolType]::Tls12
    $ProgressPreference = 'SilentlyContinue'   # acelera muito o Invoke-WebRequest
    foreach ($zip in $LimitesZips) {
        $destino = Join-Path $LimitesDir $zip
        if (Test-Path $destino) { continue }
        Write-Info "A descarregar $LimitesUrlBase/$zip ..."
        try { Invoke-WebRequest "$LimitesUrlBase/$zip" -OutFile "$destino.parcial" -UseBasicParsing }
        catch {
            Remove-Item "$destino.parcial" -ErrorAction SilentlyContinue
            Stop-Mapa "Falhou o download de $zip (DGT)." "confirma a ligação à internet e volta a correr '.\pda.ps1 limites'. Se o link mudou, vê https://www.dgterritorio.gov.pt/cartografia/cartografia-tematica/caop"
        }
        Move-Item "$destino.parcial" $destino -Force
    }
}

# Gera mapa\dados\caop2025.mbtiles e mapa\dados\freguesias.geojsonl a partir da CAOP2025.
# Tudo em contentores (GDAL para converter, tippecanoe para os tiles): não é preciso instalar nada.
function New-Limites {
    $eng = Get-ContainerEngine
    New-Item -ItemType Directory -Force -Path $LimitesDir | Out-Null
    Write-Info "A gerar os limites administrativos (CAOP2025 da DGT: ~140 MB de downloads, ~5 min)..."
    Save-Limites

    $limitesScripts = Join-Path $ScriptDir 'mapa\limites'
    Write-Info "A converter para lat/lon (GDAL)..."
    $ErrorActionPreference = 'Continue'
    & $eng run --rm -v "${MapaDir}:/dados" -v "${limitesScripts}:/limites:ro" $LimitesGdal sh /limites/converter.sh | Out-Host
    $codigo = $LASTEXITCODE
    $ErrorActionPreference = 'Stop'
    if ($codigo -ne 0) { Stop-Mapa "A conversão da CAOP falhou (ver as mensagens acima)." "se fala de um zip estragado, corre '.\pda.ps1 limites' (descarrega-os de novo)." }

    $ErrorActionPreference = 'Continue'
    & $eng image inspect $LimitesTippecanoe *> $null
    $temImagem = ($LASTEXITCODE -eq 0)
    if (-not $temImagem) {
        Write-Info "A criar a imagem do tippecanoe (1x, ~2 min)..."
        & $eng build -q -t $LimitesTippecanoe (Join-Path $limitesScripts 'tippecanoe') | Out-Null
        $codigo = $LASTEXITCODE
        $ErrorActionPreference = 'Stop'
        if ($codigo -ne 0) { Stop-Mapa "Não foi possível criar a imagem do tippecanoe." "precisa de internet (descarrega o código do GitHub); volta a correr '.\pda.ps1 limites'." }
    }

    Write-Info "A gerar os tiles dos limites (tippecanoe, ~3 min)..."
    $novo = Join-Path $MapaDir 'caop2025-novo.mbtiles'
    Remove-Item $novo -ErrorAction SilentlyContinue
    $ErrorActionPreference = 'Continue'
    & $eng run --rm --entrypoint sh -v "${MapaDir}:/dados" -v "${limitesScripts}:/limites:ro" $LimitesTippecanoe /limites/tiles.sh | Out-Host
    $codigo = $LASTEXITCODE
    $ErrorActionPreference = 'Stop'
    if ($codigo -ne 0) {
        Remove-Item $novo -ErrorAction SilentlyContinue
        Stop-Mapa "O tippecanoe falhou (ver as mensagens acima)." "volta a correr '.\pda.ps1 limites'."
    }

    Move-Item $novo $LimitesMbtiles -Force
    Move-Item (Join-Path $LimitesDir 'freguesias.geojsonl') $LimitesFreguesias -Force
    if (-not (Test-Limites)) { Stop-Mapa "Os limites gerados não são válidos: $($script:LimitesMotivo)." "gera-os de novo com '.\pda.ps1 limites'." }
    Write-Host "Limites gerados: $LimitesMbtiles ($(Get-MapaTamanhoMb $LimitesMbtiles) MB) e $(Get-NumeroLinhas $LimitesFreguesias) freguesias (OK)"
}

# Pede o tile de teste a uma base (contentor ou API) e confirma que é um PNG com ruas
function Test-MapaTile {
    param([string]$Base)
    $f = [System.IO.Path]::GetTempFileName()
    try {
        Invoke-WebRequest "$Base/$MapaTileTeste.png" -OutFile $f -UseBasicParsing -TimeoutSec 10
        $b = [System.IO.File]::ReadAllBytes($f)
        return ($b.Length -ge $MapaTileMinBytes -and [System.Text.Encoding]::ASCII.GetString($b, 1, 3) -eq 'PNG')
    } catch { return $false } finally { Remove-Item $f -ErrorAction SilentlyContinue }
}

function Test-MapaContentorACorrer {
    $eng = Get-ContainerEngine
    $ErrorActionPreference = 'Continue'
    $estado = & $eng inspect -f '{{.State.Running}}' $MapaContentor 2>$null
    return ($LASTEXITCODE -eq 0 -and "$estado".Trim() -eq 'true')
}

# Um contentor com o mesmo nome criado noutra pasta (ou à mão) impede o compose de o criar
function Get-MapaPastaContentor {
    $eng = Get-ContainerEngine
    $ErrorActionPreference = 'Continue'
    $p = & $eng inspect -f '{{index .Config.Labels "com.docker.compose.project.working_dir"}}' $MapaContentor 2>$null
    if ($LASTEXITCODE -ne 0) { return '' }
    return "$p".Trim()
}

function Test-MapaContentorAlheio {
    $eng = Get-ContainerEngine
    $ErrorActionPreference = 'Continue'
    & $eng inspect $MapaContentor *> $null
    if ($LASTEXITCODE -ne 0) { return $false }
    $pasta = Get-MapaPastaContentor
    return -not ($pasta -and ($pasta.TrimEnd('\', '/') -eq $ScriptDir.TrimEnd('\', '/')))
}

function Write-MapaDicaVpn {
    Write-Host "Dica: com a VPN da UA ligada o PC não chega aos contentores (a VPN apanha todo o tráfego)."
    Write-Host "      Desliga-a (usa a eduroam para chegar à BD) e corre '.\pda.ps1 mapa'."
}

# Arranca o contentor e confirma que serve tiles. Devolve $false (com explicação) se não conseguir.
function Start-Mapa {
    param([int]$Espera = 60)
    if (-not (Test-MapaFicheiro)) {
        Write-WarnMsg "Sem mapa: '$MapaMbtiles' $($script:MapaMotivo). Gera-o com '.\pda.ps1 mapa'."
        return $false
    }
    # O estilo "pda" usa os dois .mbtiles: sem os limites o tileserver nem arranca
    if (-not (Test-Limites)) {
        Write-WarnMsg "Sem limites administrativos: $($script:LimitesMotivo). Gera-os com '.\pda.ps1 limites'."
        return $false
    }
    $eng = Get-ContainerEngine
    $ErrorActionPreference = 'Continue'
    $saida = (& $eng compose -f (Join-Path $ScriptDir 'compose.yaml') up -d --quiet-pull mapa 2>&1 | Out-String)
    if ($LASTEXITCODE -ne 0) {
        Write-ErrMsg "O contentor '$MapaContentor' não arrancou:"
        ($saida.Trim() -split "`r?`n" | Select-Object -Last 4) | ForEach-Object { Write-Host "    $_" }
        if ($saida -match 'already in use') {
            $pasta = Get-MapaPastaContentor
            if (-not $pasta) { $pasta = 'criado à mão' }
            Write-Host "Dica: já existe um contentor '$MapaContentor' que não é desta pasta ($pasta)."
            Write-Host "      Não tem dados; remove-o com '$eng rm -f $MapaContentor' e volta a tentar."
        } elseif ($saida -match 'port is already allocated|address already in use|Only one usage of each socket') {
            Write-Host "Dica: a porta 8081 já está ocupada por outro programa (outra cópia do projeto a correr?)."
            Write-Host "      Vê qual com 'Get-NetTCPConnection -LocalPort 8081 | Select-Object OwningProcess', fecha-o e corre '.\pda.ps1 mapa'."
        } else {
            Write-Host "Dica: corrige o erro acima e corre '.\pda.ps1 mapa'; mais pormenores com '$eng compose logs mapa'."
        }
        return $false
    }

    $origem = Get-MapaOrigemInterna
    Write-Host -NoNewline "-> A aguardar o servidor de mapas"
    $pronto = $false
    for ($i = 0; $i -lt $Espera; $i++) {
        try { Invoke-WebRequest "$origem/health" -UseBasicParsing -TimeoutSec 2 | Out-Null; $pronto = $true; break } catch { }
        Write-Host -NoNewline "."
        Start-Sleep 1
    }
    Write-Host ""
    if (-not $pronto) {
        & $eng compose -f (Join-Path $ScriptDir 'compose.yaml') logs --tail 15 mapa 2>&1 | Out-Host
        Write-ErrMsg "O servidor de mapas não respondeu em $Espera s ($origem/health; logs acima)."
        Write-MapaDicaVpn
        return $false
    }
    if (-not (Test-MapaTile (Get-MapaUrlInterno))) {
        Write-ErrMsg "O servidor de mapas responde, mas o tile de teste (Aveiro) veio vazio ou com erro."
        Write-Host "Dica: o mapa deve estar incompleto; gera-o de novo com '.\pda.ps1 tiles'."
        return $false
    }
    Write-Host "Contentor do mapa: $(Get-MapaUrlInterno) (tile de teste OK)"
    return $true
}

# Acrescenta uma linha (e um comentário) ao fim do .env
function Add-LinhaEnv {
    param([string]$Comentario, [string]$Linha)
    $envFile = Join-Path $ScriptDir '.env'
    $conteudo = Get-Content -Path $envFile -Raw
    $linhas = @()
    if ($conteudo -and -not $conteudo.EndsWith("`n")) { $linhas += '' }
    $linhas += $Comentario
    $linhas += $Linha
    Add-Content -Path $envFile -Value $linhas -Encoding ASCII
}

# Completa o .env para o mapa (quem fez o setup antes da PEDDA-57 ou dos limites não tem tudo):
#  - PDA_TILES_INTERNO_URL em falta -> acrescenta; com o estilo antigo (basic-preview) -> troca por "pda"
#  - PDA_FREGUESIAS_FICHEIRO em falta -> acrescenta
function Set-MapaEnv {
    $envFile = Join-Path $ScriptDir '.env'
    if (-not (Test-Path $envFile)) { return }
    $mudou = $false

    if ($env:PDA_TILES_INTERNO_URL -eq $MapaUrlInternoAntigo) {
        $conteudo = Get-Content -Path $envFile -Raw
        $novo = $conteudo -replace ("(?m)^PDA_TILES_INTERNO_URL=" + [regex]::Escape($MapaUrlInternoAntigo) + "[ \t]*\r?$"), "PDA_TILES_INTERNO_URL=$MapaUrlInternoOmissao"
        if ($novo -ne $conteudo) {
            [System.IO.File]::WriteAllText($envFile, $novo)
            $env:PDA_TILES_INTERNO_URL = $MapaUrlInternoOmissao
            Write-Host "PDA_TILES_INTERNO_URL atualizada no '.env' para o estilo com limites: $MapaUrlInternoOmissao (OK)"
            $mudou = $true
        }
    }

    if ([string]::IsNullOrWhiteSpace($env:PDA_TILES_INTERNO_URL)) {
        Add-LinhaEnv "# Mapa (PEDDA-57) - acrescentado por '.\pda.ps1 mapa'" "PDA_TILES_INTERNO_URL=$MapaUrlInternoOmissao"
        $env:PDA_TILES_INTERNO_URL = $MapaUrlInternoOmissao
        Write-Host "PDA_TILES_INTERNO_URL acrescentada ao '.env' (OK)"
        $mudou = $true
    }

    if ([string]::IsNullOrWhiteSpace($env:PDA_FREGUESIAS_FICHEIRO)) {
        Add-LinhaEnv "# Freguesia de um ponto (GET /geo/freguesia) - acrescentado por '.\pda.ps1 mapa'" "PDA_FREGUESIAS_FICHEIRO=$LimitesFreguesiasEnv"
        $env:PDA_FREGUESIAS_FICHEIRO = $LimitesFreguesiasEnv
        Write-Host "PDA_FREGUESIAS_FICHEIRO acrescentada ao '.env' (OK)"
        $mudou = $true
    }

    if ($mudou) { Write-Host "Se o servidor já estiver a correr, reinicia o '.\pda.ps1 server'." }
}

# Sem PDA_TILES_INTERNO_URL a API responde 503 em /tiles; sem PDA_FREGUESIAS_FICHEIRO, em /geo/freguesia
function Test-MapaEnv {
    $ok = $true
    if ([string]::IsNullOrWhiteSpace($env:PDA_TILES_INTERNO_URL)) {
        Write-WarnMsg "PDA_TILES_INTERNO_URL não está no '.env': a API vai responder 503 em /tiles."
        Write-Host "Dica: corre '.\pda.ps1 mapa' (acrescenta a linha ao '.env') e depois reinicia o '.\pda.ps1 server'."
        $ok = $false
    } elseif ($env:PDA_TILES_INTERNO_URL.TrimEnd('/').EndsWith('/styles/basic-preview')) {
        Write-WarnMsg "PDA_TILES_INTERNO_URL usa o estilo antigo (basic-preview), que já não existe: /tiles vai responder 404/503."
        Write-Host "Dica: corre '.\pda.ps1 mapa' (troca-o por '$MapaUrlInternoOmissao') e reinicia o '.\pda.ps1 server'."
        $ok = $false
    } else {
        Write-Host "PDA_TILES_INTERNO_URL: $($env:PDA_TILES_INTERNO_URL) (OK)"
    }

    if ([string]::IsNullOrWhiteSpace($env:PDA_FREGUESIAS_FICHEIRO)) {
        Write-WarnMsg "PDA_FREGUESIAS_FICHEIRO não está no '.env': a API vai responder 503 em /geo/freguesia."
        Write-Host "Dica: corre '.\pda.ps1 mapa' (acrescenta a linha ao '.env') e depois reinicia o '.\pda.ps1 server'."
        $ok = $false
    } else {
        Write-Host "PDA_FREGUESIAS_FICHEIRO: $($env:PDA_FREGUESIAS_FICHEIRO) (OK)"
    }
    return $ok
}

# Antes de '.\pda.ps1 server': garante o contentor do mapa (não é fatal)
function Initialize-MapaServidor {
    if (-not (Test-MapaFicheiro)) {
        Write-WarnMsg "Sem mapa: '$MapaMbtiles' $($script:MapaMotivo). Gera-o com '.\pda.ps1 mapa' (1x, ~15 min)."
        return $false
    }
    if (-not (Test-Limites)) {
        Write-WarnMsg "Sem limites administrativos: $($script:LimitesMotivo). Gera-os com '.\pda.ps1 limites' (1x, ~5 min)."
        return $false
    }
    if ((Test-MapaContentorACorrer) -and (Test-MapaTile (Get-MapaUrlInterno))) {
        Write-Host "Contentor do mapa: a correr (OK)"
        return $true
    }
    return (Start-Mapa -Espera 20)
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
  mapa                 Gera o mapa e os limites se faltarem ou estiverem estragados (1x, ~20 min) e arranca o contentor
  tiles                Volta a gerar o mapa com dados novos do OpenStreetMap (Geofabrik)
  limites              Volta a gerar os limites de distritos/concelhos/freguesias (CAOP2025 da DGT)
  mapa-teste           Verifica o mapa: ficheiros, contentor, .env, /tiles e /geo/freguesia pela API (só lê)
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
    Write-Info "Mapa de Portugal (PEDDA-57)..."
    $script:MapaLanca = $true
    $mapaOk = $false
    try { $mapaOk = cmd_mapa } catch { $mapaOk = $false } finally { $script:MapaLanca = $false }
    if (-not $mapaOk) {
        Write-WarnMsg "Sem mapa por agora: a app funciona, mas o mapa fica vazio. Tenta mais tarde com '.\pda.ps1 mapa'."
    }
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
    # O mapa não é obrigatório: sem ele a API arranca na mesma e /tiles responde 503
    $script:MapaLanca = $true
    $mapaOk = $false
    try { $mapaOk = Initialize-MapaServidor } catch { $mapaOk = $false } finally { $script:MapaLanca = $false }
    if (-not $mapaOk) {
        Write-WarnMsg "A API arranca na mesma, mas /tiles vai responder 503 até o mapa estar pronto ('.\pda.ps1 mapa')."
    }
    Test-MapaEnv | Out-Null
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

# Devolve $true se o mapa ficou pronto (o setup usa isto; na linha de comandos sai com 1 se falhar)
function cmd_mapa {
    if (-not (Test-MapaFicheiro)) {
        if ($script:MapaMotivo -ne 'não existe') { Write-WarnMsg "O mapa $($script:MapaMotivo); vou gerá-lo de novo." }
        New-Mapa
    }
    if (-not (Test-Limites)) {
        if (-not $script:LimitesMotivo.EndsWith('não existe')) { Write-WarnMsg "Os limites: $($script:LimitesMotivo); vou gerá-los de novo." }
        New-Limites
    }
    Set-MapaEnv
    if (-not (Start-Mapa)) { Stop-Mapa "O mapa não ficou pronto (ver acima)." "corrige o que está acima e corre '.\pda.ps1 mapa'; '.\pda.ps1 mapa-teste' mostra o estado." }
    Test-MapaEnv | Out-Null
    $porta = if ($env:PDA_PORTA) { $env:PDA_PORTA } else { '8080' }
    Write-Host "Mapa pronto. Com '.\pda.ps1 server' a correr:"
    Write-Host "  http://localhost:$porta/tiles/12/1949/1546.png             (Aveiro, com limites)"
    Write-Host "  http://localhost:$porta/geo/freguesia?lat=40.6303&lon=-8.6575  (campus da UA)"
    return $true
}

function cmd_tiles {
    # Descarrega de novo o OpenStreetMap (dados do dia) e volta a gerar o mapa
    Remove-Item $MapaPbf -ErrorAction SilentlyContinue
    New-Mapa
    if (Test-MapaContentorACorrer) {
        Write-Info "A reiniciar o contentor do mapa para usar o mapa novo..."
        $eng = Get-ContainerEngine
        $ErrorActionPreference = 'Continue'
        & $eng compose -f (Join-Path $ScriptDir 'compose.yaml') restart mapa *> $null
    }
    Write-Host "Para arrancar/verificar o contentor: '.\pda.ps1 mapa'."
}

function cmd_limites {
    # Descarrega de novo a CAOP da DGT e volta a gerar os limites (tiles + freguesias.geojsonl)
    foreach ($zip in $LimitesZips) { Remove-Item (Join-Path $LimitesDir $zip) -ErrorAction SilentlyContinue }
    New-Limites
    if (Test-MapaContentorACorrer) {
        Write-Info "A reiniciar o contentor do mapa para usar os limites novos..."
        $eng = Get-ContainerEngine
        $ErrorActionPreference = 'Continue'
        & $eng compose -f (Join-Path $ScriptDir 'compose.yaml') restart mapa *> $null
    }
    Write-Host "O servidor lê o freguesias.geojsonl ao arrancar: reinicia o '.\pda.ps1 server' se estiver a correr."
}

function cmd_mapa_teste {
    $falhas = 0
    Write-Info "A verificar o mapa (só leitura, não altera nada)..."

    if (Test-MapaFicheiro) {
        Write-Host "Ficheiro: $MapaMbtiles ($(Get-MapaTamanhoMb $MapaMbtiles) MB) (OK)"
    } else {
        Write-ErrMsg "Ficheiro do mapa $($script:MapaMotivo). Gera-o com '.\pda.ps1 mapa'."
        $falhas++
    }

    if (Test-Limites) {
        Write-Host "Limites: $LimitesMbtiles ($(Get-MapaTamanhoMb $LimitesMbtiles) MB) e $(Get-NumeroLinhas $LimitesFreguesias) freguesias (OK)"
    } else {
        Write-ErrMsg "Limites administrativos: $($script:LimitesMotivo). Gera-os com '.\pda.ps1 limites'."
        $falhas++
    }

    $eng = Get-ContainerEngine
    if (Test-MapaContentorAlheio) {
        Write-ErrMsg "O contentor '$MapaContentor' não é desta pasta (criado noutra cópia ou à mão) e impede o arranque."
        Write-Host "Dica: '$eng rm -f $MapaContentor' (não tem dados) e depois '.\pda.ps1 mapa'."
        $falhas++
    } elseif (Test-MapaContentorACorrer) {
        if (Test-MapaTile (Get-MapaUrlInterno)) {
            Write-Host "Contentor do mapa: $(Get-MapaUrlInterno) (tile de teste OK)"
        } else {
            Write-ErrMsg "O contentor do mapa está a correr, mas o tile de teste falha em $(Get-MapaUrlInterno)."
            Write-MapaDicaVpn
            Write-Host "      Se não tens a VPN ligada, o mapa deve estar incompleto: '.\pda.ps1 tiles'."
            $falhas++
        }
    } else {
        Write-WarnMsg "Contentor do mapa parado. Arranca-o com '.\pda.ps1 mapa'."
        $falhas++
    }

    if (-not (Test-MapaEnv)) { $falhas++ }

    $porta = if ($env:PDA_PORTA) { $env:PDA_PORTA } else { '8080' }
    $api = "http://localhost:$porta"
    $apiAtiva = $true
    try { Invoke-WebRequest "$api/" -UseBasicParsing -TimeoutSec 3 | Out-Null } catch { $apiAtiva = $false }
    if ($apiAtiva) {
        if (Test-MapaTile "$api/tiles") {
            Write-Host "API: $api/tiles/$MapaTileTeste.png (OK)"
        } else {
            $codigo = '?'
            try { Invoke-WebRequest "$api/tiles/$MapaTileTeste.png" -UseBasicParsing -TimeoutSec 10 | Out-Null }
            catch { if ($_.Exception.Response) { $codigo = [int]$_.Exception.Response.StatusCode } }
            Write-ErrMsg "A API está a correr, mas /tiles responde HTTP $codigo."
            if ("$codigo" -eq '503') {
                Write-Host "Dica: 503 = falta PDA_TILES_INTERNO_URL ou o contentor não responde."
                Write-Host "      Corre '.\pda.ps1 mapa' (arranca o contentor e completa o '.env') e reinicia o '.\pda.ps1 server'."
            } else {
                Write-Host "Dica: vê o erro na consola do '.\pda.ps1 server', corre '.\pda.ps1 mapa' e volta a testar com '.\pda.ps1 mapa-teste'."
            }
            $falhas++
        }
        $geo = "$api/geo/freguesia?lat=40.6303&lon=-8.6575"
        try {
            $f = Invoke-RestMethod $geo -TimeoutSec 10
            Write-Host "API: $api/geo/freguesia (campus da UA -> $($f.name)) (OK)"
        } catch {
            $codigo = '?'
            if ($_.Exception.Response) { $codigo = [int]$_.Exception.Response.StatusCode }
            Write-ErrMsg "A API está a correr, mas /geo/freguesia responde HTTP $codigo."
            if ("$codigo" -eq '503') {
                Write-Host "Dica: 503 = falta PDA_FREGUESIAS_FICHEIRO ou o ficheiro não existe/está estragado."
                Write-Host "      Corre '.\pda.ps1 mapa' (gera os limites e completa o '.env') e reinicia o '.\pda.ps1 server'."
            } else {
                Write-Host "Dica: vê o erro na consola do '.\pda.ps1 server'."
            }
            $falhas++
        }
    } else {
        Write-WarnMsg "API parada: o teste pela API (/tiles e /geo/freguesia) fica para quando correres '.\pda.ps1 server'."
    }

    Write-Host ""
    if ($falhas -eq 0) {
        Write-Host "Mapa: tudo pronto (OK)"
    } else {
        Write-ErrMsg "$falhas problema(s) no mapa (ver acima)."
        exit 1
    }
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
    'mapa'          { cmd_mapa | Out-Null }
    'tiles'         { cmd_tiles }
    'limites'       { cmd_limites }
    'mapa-teste'    { cmd_mapa_teste }
    default {
        if (-not [string]::IsNullOrWhiteSpace($Command)) {
            Write-ErrMsg "Comando desconhecido: '$Command'"
        }
        cmd_ajuda
        exit 1
    }
}
