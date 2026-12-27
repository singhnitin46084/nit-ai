$ErrorActionPreference = 'Stop'

$projectRoot = Split-Path -Parent $PSScriptRoot
$localConfigDirectory = Join-Path $env:LOCALAPPDATA 'NIT-AI'
$defaultEnvFile = Join-Path $localConfigDirectory '.env'
$pomFile = Join-Path $projectRoot 'backend\pom.xml'

$allowedVariables = @(
    'SPRING_PROFILES_ACTIVE', 'SERVER_PORT', 'SERVER_ADDRESS', 'NIT_ALLOW_LAN_ACCESS', 'APP_CORS_ALLOWED_ORIGINS',
    'APP_RATE_LIMIT_ENABLED', 'APP_RATE_LIMIT_AUTH_PER_MINUTE', 'APP_RATE_LIMIT_AI_PER_MINUTE',
    'APP_RATE_LIMIT_OUTBOUND_PER_MINUTE', 'APP_RATE_LIMIT_GENERAL_PER_MINUTE',
    'NIT_AI_DATA_DIR', 'NIT_AI_CACHE_DIR', 'SPRING_CACHE_TYPE', 'CACHE_TTL_SECONDS', 'CACHE_MAX_SIZE',
    'REDIS_HOST', 'REDIS_PORT', 'REDIS_PASSWORD', 'REDIS_SSL',
    'DB_URL', 'DB_DRIVER', 'DB_USERNAME', 'DB_PASSWORD', 'DB_MIGRATION_USERNAME', 'DB_MIGRATION_PASSWORD',
    'DB_BASELINE_VERSION', 'DB_POOL_MAX_SIZE', 'DB_POOL_MIN_IDLE', 'DB_CONNECTION_TIMEOUT_MS',
    'AUTH_ISSUER_URI', 'AUTH_AUDIENCE', 'AUTH_OWNER_SUBJECT',
    'LOCAL_ACCOUNT_BOOTSTRAP_USERNAME', 'LOCAL_ACCOUNT_BOOTSTRAP_PASSWORD',
    'SESSION_TOKEN_TTL_SECONDS', 'JWT_CLOCK_SKEW_SECONDS', 'ENCRYPTION_MASTER_KEY',
    'OPENAI_API_KEY', 'OPENAI_MODEL',
    'ANTHROPIC_API_KEY', 'ANTHROPIC_MODEL',
    'GEMINI_API_KEY', 'GEMINI_MODEL',
    'DEEPSEEK_API_KEY', 'DEEPSEEK_MODEL',
    'PERPLEXITY_API_KEY', 'PERPLEXITY_MODEL',
    'NVIDIA_API_KEY', 'NVIDIA_MODEL', 'NVIDIA_IMAGE_MODEL', 'NVIDIA_IMAGE_URL', 'WEB_SEARCH_API_KEY',
    'AI_REQUEST_TIMEOUT_MS', 'AI_MAX_TOKENS', 'AI_TEMPERATURE',
    'META_WHATSAPP_ACCESS_TOKEN', 'META_WHATSAPP_PHONE_NUMBER_ID', 'META_WHATSAPP_GRAPH_VERSION', 'META_WHATSAPP_APP_SECRET',
    'TWILIO_ACCOUNT_SID', 'TWILIO_AUTH_TOKEN', 'TWILIO_FROM_NUMBER',
    'LOG_LEVEL_APP', 'LOG_LEVEL_SECURITY', 'LOG_STRUCTURED_FORMAT'
)

$secretVariables = @(
    'DB_PASSWORD', 'DB_MIGRATION_PASSWORD', 'REDIS_PASSWORD', 'ENCRYPTION_MASTER_KEY',
    'OPENAI_API_KEY', 'ANTHROPIC_API_KEY', 'GEMINI_API_KEY',
    'DEEPSEEK_API_KEY', 'PERPLEXITY_API_KEY', 'NVIDIA_API_KEY', 'WEB_SEARCH_API_KEY',
    'LOCAL_ACCOUNT_BOOTSTRAP_PASSWORD',
    'META_WHATSAPP_ACCESS_TOKEN', 'META_WHATSAPP_APP_SECRET', 'TWILIO_AUTH_TOKEN'
)

$processDefinedVars = @{}
foreach ($item in Get-ChildItem Env:) {
    $processDefinedVars[$item.Name] = $true
}

function Strip-InlineComment {
    param([string]$RawValue)
    $inSingle = $false
    $inDouble = $false
    for ($i = 0; $i -lt $RawValue.Length; $i++) {
        $ch = $RawValue[$i]
        if ($ch -eq "'" -and -not $inDouble) {
            $inSingle = -not $inSingle
        } elseif ($ch -eq '"' -and -not $inSingle) {
            $inDouble = -not $inDouble
        } elseif ($ch -eq '#' -and -not $inSingle -and -not $inDouble) {
            if ($i -eq 0 -or [char]::IsWhiteSpace($RawValue[$i - 1])) {
                return $RawValue.Substring(0, $i).Trim()
            }
        }
    }
    return $RawValue.Trim()
}

function Expand-EnvInterpolation {
    param([string]$Value)
    return [regex]::Replace($Value, '\$\{([A-Za-z_][A-Za-z0-9_]*)(?::-([^}]*))?\}', {
        param($match)
        $varName = $match.Groups[1].Value
        $defaultVal = if ($match.Groups[2].Success) { $match.Groups[2].Value } else { '' }
        $existing = [Environment]::GetEnvironmentVariable($varName)
        if (-not [string]::IsNullOrEmpty($existing)) {
            return $existing
        }
        return $defaultVal
    })
}

function Import-NitEnvFile {
    param([string]$Path)
    if (-not (Test-Path $Path)) {
        return $false
    }
    $seenInFile = @{}
    foreach ($line in Get-Content $Path) {
        if ($line -match '^\s*(?:#.*)?$') {
            continue
        }
        if ($line -notmatch '^\s*(?:export\s+)?([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*?)\s*$') {
            throw "Invalid .env entry in $Path. Use KEY=value and put comments on separate lines."
        }
        $name = $Matches[1]
        if ($name -notin $allowedVariables) {
            throw "Unsupported environment variable '$name' in .env. Add only variables listed in .env.example."
        }
        if ($seenInFile.ContainsKey($name)) {
            throw "Duplicate environment variable '$name' in $Path."
        }
        $seenInFile[$name] = $true

        $value = Strip-InlineComment -RawValue $Matches[2]
        if ($value.Length -ge 2) {
            $first = $value.Substring(0, 1)
            $last = $value.Substring($value.Length - 1, 1)
            if (($first -eq '"' -and $last -eq '"') -or ($first -eq "'" -and $last -eq "'")) {
                $value = $value.Substring(1, $value.Length - 2)
            }
        }
        $value = Expand-EnvInterpolation -Value $value

        if ($name -in $secretVariables -and
                $value -match '(?i)^(change[-_ ]?me|replace[-_ ]?me|your[-_ ].*|<.*>)$') {
            throw "Replace the placeholder for '$name' in .env; placeholder secrets are not accepted."
        }

        if (-not $processDefinedVars.ContainsKey($name)) {
            $null = Set-Item -Path "Env:$name" -Value $value
        }
    }
    return $true
}

$loadedFiles = @()
if ([string]::IsNullOrWhiteSpace($env:NIT_AI_ENV_FILE)) {
    if (Import-NitEnvFile -Path $defaultEnvFile) {
        $loadedFiles += $defaultEnvFile
    }
} else {
    $explicitEnvFile = [System.IO.Path]::GetFullPath($env:NIT_AI_ENV_FILE)
    if (Import-NitEnvFile -Path $explicitEnvFile) {
        $loadedFiles += $explicitEnvFile
    }
}

if ([string]::IsNullOrWhiteSpace($env:SPRING_PROFILES_ACTIVE)) {
    $env:SPRING_PROFILES_ACTIVE = 'local'
}
$activeProfiles = @($env:SPRING_PROFILES_ACTIVE -split ',' | ForEach-Object { $_.Trim() } | Where-Object { $_ })
$isLocalOnly = $activeProfiles.Count -eq 1 -and $activeProfiles[0] -eq 'local'

if ([string]::IsNullOrWhiteSpace($env:NIT_AI_ENV_FILE)) {
    foreach ($profile in $activeProfiles) {
        $profileEnvFile = Join-Path $localConfigDirectory ".env.$profile"
        if (Import-NitEnvFile -Path $profileEnvFile) {
            $loadedFiles += $profileEnvFile
        }
    }
}

if ([string]::IsNullOrWhiteSpace($env:NIT_AI_DATA_DIR)) {
    $env:NIT_AI_DATA_DIR = Join-Path $localConfigDirectory 'data'
}
if ([string]::IsNullOrWhiteSpace($env:NIT_AI_CACHE_DIR)) {
    $env:NIT_AI_CACHE_DIR = Join-Path $localConfigDirectory 'cache'
}
New-Item -ItemType Directory -Force $localConfigDirectory, $env:NIT_AI_DATA_DIR, $env:NIT_AI_CACHE_DIR | Out-Null

if ($isLocalOnly) {
    if ([string]::IsNullOrWhiteSpace($env:DB_URL)) {
        $databasePath = (Join-Path $env:NIT_AI_DATA_DIR 'nit-ai').Replace('\', '/')
        $env:DB_URL = "jdbc:h2:file:$databasePath;MODE=MySQL;DATABASE_TO_LOWER=TRUE"
        $env:DB_DRIVER = 'org.h2.Driver'
        $env:DB_USERNAME = 'sa'
        $env:DB_PASSWORD = ''
        $env:DB_MIGRATION_USERNAME = 'sa'
        $env:DB_MIGRATION_PASSWORD = ''
    } elseif ($env:DB_URL -like 'jdbc:mysql:*') {
        if ([string]::IsNullOrWhiteSpace($env:DB_PASSWORD)) {
            throw 'DB_PASSWORD is required when DB_URL selects MySQL.'
        }
        $migrationUsername = [Environment]::GetEnvironmentVariable('DB_MIGRATION_USERNAME')
        $migrationPassword = [Environment]::GetEnvironmentVariable('DB_MIGRATION_PASSWORD')
        if ([string]::IsNullOrWhiteSpace($migrationUsername) -or [string]::IsNullOrWhiteSpace($migrationPassword)) {
            throw 'DB_MIGRATION_USERNAME and DB_MIGRATION_PASSWORD are required for MySQL migrations.'
        }
        if ([string]::IsNullOrWhiteSpace($env:DB_DRIVER)) {
            $env:DB_DRIVER = 'com.mysql.cj.jdbc.Driver'
        }
    } elseif ($env:DB_URL -like 'jdbc:h2:*') {
        if ([string]::IsNullOrWhiteSpace($env:DB_DRIVER)) {
            $env:DB_DRIVER = 'org.h2.Driver'
        }
        if ([string]::IsNullOrWhiteSpace($env:DB_USERNAME)) {
            $env:DB_USERNAME = 'sa'
        }
        if ([string]::IsNullOrWhiteSpace($env:DB_MIGRATION_USERNAME)) {
            $env:DB_MIGRATION_USERNAME = 'sa'
        }
    } else {
        throw 'The local profile supports only H2 or MySQL DB_URL values.'
    }
} else {
    $databasePassword = [Environment]::GetEnvironmentVariable('DB_PASSWORD')
    if ([string]::IsNullOrWhiteSpace($databasePassword)) {
        throw 'DB_PASSWORD is required when DB_URL selects an external database.'
    }
    $migrationUsername = [Environment]::GetEnvironmentVariable('DB_MIGRATION_USERNAME')
    $migrationPassword = [Environment]::GetEnvironmentVariable('DB_MIGRATION_PASSWORD')
    if ([string]::IsNullOrWhiteSpace($migrationUsername) -or [string]::IsNullOrWhiteSpace($migrationPassword)) {
        throw 'DB_MIGRATION_USERNAME and DB_MIGRATION_PASSWORD are required for external database migrations.'
    }
    if ([string]::IsNullOrWhiteSpace($env:DB_DRIVER) -and $env:DB_URL -like 'jdbc:mysql:*') {
        $env:DB_DRIVER = 'com.mysql.cj.jdbc.Driver'
    }
    foreach ($authVar in @('AUTH_ISSUER_URI', 'AUTH_AUDIENCE', 'AUTH_OWNER_SUBJECT', 'APP_CORS_ALLOWED_ORIGINS')) {
        if ([string]::IsNullOrWhiteSpace([Environment]::GetEnvironmentVariable($authVar))) {
            throw "$authVar is required when running a non-local profile ($($env:SPRING_PROFILES_ACTIVE))."
        }
    }
    if ($env:AUTH_ISSUER_URI -notlike 'https://*') {
        throw 'AUTH_ISSUER_URI must use https:// in non-local profiles.'
    }
    if ($env:APP_CORS_ALLOWED_ORIGINS -eq '*' -or $env:APP_CORS_ALLOWED_ORIGINS -like '*,*' -and $env:APP_CORS_ALLOWED_ORIGINS -match '(^|,)\s*\*\s*(,|$)') {
        throw 'APP_CORS_ALLOWED_ORIGINS must not contain wildcard (*).'
    }
}

$positiveIntVars = @('DB_BASELINE_VERSION', 'SERVER_PORT', 'CACHE_TTL_SECONDS', 'CACHE_MAX_SIZE', 'DB_POOL_MAX_SIZE', 'AI_REQUEST_TIMEOUT_MS')
foreach ($intVar in $positiveIntVars) {
    $val = [Environment]::GetEnvironmentVariable($intVar)
    if (-not [string]::IsNullOrWhiteSpace($val) -and $val -notmatch '^[1-9][0-9]*$') {
        throw "$intVar must be a positive integer."
    }
}

if (-not (Test-Path $pomFile)) {
    throw "Backend Maven project was not found at $pomFile."
}

$javaHome = $env:JAVA_HOME
$javaReleaseFile = if ($javaHome) { Join-Path $javaHome 'release' } else { $null }
$javaRelease = if ($javaReleaseFile -and (Test-Path $javaReleaseFile)) {
    Get-Content $javaReleaseFile | Where-Object { $_ -match '^JAVA_VERSION=' } | Select-Object -First 1
} else {
    $null
}
$javaMajorVersion = ''
if ($javaRelease -match '^JAVA_VERSION="([0-9]+)') {
    $javaMajorVersion = $Matches[1]
}
if ($javaMajorVersion -ne '25') {
    $jdkRoot = Join-Path $env:LOCALAPPDATA 'jdks'
    $jdk25 = Get-ChildItem -Path $jdkRoot -Directory -Filter 'jdk-25*' -ErrorAction SilentlyContinue |
        Where-Object { Test-Path (Join-Path $_.FullName 'release') } |
        Where-Object {
            $releaseLine = Get-Content (Join-Path $_.FullName 'release') |
                Where-Object { $_ -match '^JAVA_VERSION=' } |
                Select-Object -First 1
            $releaseLine -match '^JAVA_VERSION="25(?:\.|")'
        } |
        Sort-Object Name -Descending |
        Select-Object -First 1
    if (-not $jdk25) {
        throw 'JDK 25 is required. Install a JDK 25 LTS distribution or set JAVA_HOME to one before starting.'
    }
    $env:JAVA_HOME = $jdk25.FullName
    $env:Path = "$env:JAVA_HOME\bin;$env:Path"
}

$mavenVersion = (& mvn -v 2>&1 | Out-String)
if ($mavenVersion -notmatch 'Java version: 25(?:\.|,)') {
    throw 'Maven is not using JDK 25. Confirm JAVA_HOME and the Maven launcher before starting.'
}

$configuredProviders = @('OPENAI_API_KEY', 'ANTHROPIC_API_KEY', 'GEMINI_API_KEY', 'DEEPSEEK_API_KEY', 'PERPLEXITY_API_KEY', 'NVIDIA_API_KEY') |
    Where-Object { -not [string]::IsNullOrWhiteSpace([Environment]::GetEnvironmentVariable($_)) }
$dbMode = if ($env:DB_URL -like 'jdbc:mysql:*') { 'MySQL' } else { 'H2' }
$cacheMode = if ([string]::IsNullOrWhiteSpace($env:SPRING_CACHE_TYPE)) { 'simple' } else { $env:SPRING_CACHE_TYPE }
Write-Host ("NIT AI launcher: profile={0} db={1} cache={2} dataDir={3} cacheDir={4} providersConfigured={5} envFiles={6}" -f `
    $env:SPRING_PROFILES_ACTIVE, $dbMode, $cacheMode, $env:NIT_AI_DATA_DIR, $env:NIT_AI_CACHE_DIR, $configuredProviders.Count, $loadedFiles.Count)

mvn -f $pomFile spring-boot:run
exit $LASTEXITCODE
