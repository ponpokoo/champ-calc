param(
    [string]$DpapiFile = "",
    [string]$Abi = ""
)

$ErrorActionPreference = "Stop"

$repoRoot = Split-Path -Parent $PSScriptRoot
$localPropsPath = Join-Path $repoRoot "local.properties"

if (-not $DpapiFile -and (Test-Path $localPropsPath)) {
    foreach ($line in Get-Content $localPropsPath) {
        if ($line -match '^\s*RELEASE_PASSWORD_DPAPI_FILE\s*=\s*(.+?)\s*$') {
            $DpapiFile = $Matches[1]
            break
        }
    }
}

if (-not $DpapiFile) {
    throw "RELEASE_PASSWORD_DPAPI_FILE is not set in local.properties and -DpapiFile was not provided."
}

if (-not (Test-Path $DpapiFile)) {
    throw "DPAPI password file not found: $DpapiFile"
}

function Unprotect-DpapiPassword {
    param([Parameter(Mandatory = $true)][string]$Path)

    $rawText = (Get-Content -Path $Path -Raw -Encoding UTF8).Trim()
    if ($rawText -match '^[0-9a-fA-F]+$' -and ($rawText.Length % 2 -eq 0)) {
        $secure = ConvertTo-SecureString $rawText
        $bstr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
        try {
            return [Runtime.InteropServices.Marshal]::PtrToStringAuto($bstr)
        } finally {
            [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr)
        }
    }

    Add-Type -AssemblyName System.Security
    $encryptedBytes = [IO.File]::ReadAllBytes($Path)
    $plainBytes = [Security.Cryptography.ProtectedData]::Unprotect(
        $encryptedBytes,
        $null,
        [Security.Cryptography.DataProtectionScope]::CurrentUser
    )
    try {
        return [Text.Encoding]::UTF8.GetString($plainBytes).TrimEnd("`r", "`n")
    } finally {
        [Array]::Clear($plainBytes, 0, $plainBytes.Length)
    }
}

$password = Unprotect-DpapiPassword -Path $DpapiFile
if ([string]::IsNullOrEmpty($password)) {
    throw "Failed to decrypt release keystore password from DPAPI file."
}

Push-Location $repoRoot
try {
    $env:RELEASE_STORE_PASSWORD = $password
    $env:RELEASE_KEY_PASSWORD = $password
    $password = $null

    $gradleArgs = @(":app:assembleRelease")
    if (-not [string]::IsNullOrWhiteSpace($Abi)) {
        $gradleArgs += "-PreleaseAbi=$Abi"
    }

    & (Join-Path $repoRoot "gradlew.bat") @gradleArgs
    if ($LASTEXITCODE -ne 0) {
        exit $LASTEXITCODE
    }

    $apkDir = Join-Path $repoRoot "app\build\outputs\apk\release"
    $apkPath = Join-Path $apkDir "app-release.apk"
    if (-not (Test-Path $apkPath)) {
        throw "Signed release APK was not generated at: $apkPath"
    }

    $outputPath = $apkPath
    if (-not [string]::IsNullOrWhiteSpace($Abi)) {
        $abiSuffix = ($Abi -replace '[^a-zA-Z0-9._-]', '-')
        $outputPath = Join-Path $apkDir "app-$abiSuffix-release.apk"
        Copy-Item -Path $apkPath -Destination $outputPath -Force
    }

    $apkInfo = Get-Item $outputPath
    Write-Host "Built signed APK: $($apkInfo.FullName) ($($apkInfo.Length) bytes)"
} finally {
    $password = $null
    Remove-Item Env:RELEASE_STORE_PASSWORD -ErrorAction SilentlyContinue
    Remove-Item Env:RELEASE_KEY_PASSWORD -ErrorAction SilentlyContinue
    Pop-Location
}
