<#
.SYNOPSIS
  Local/test-only QuickFix technician GPS movement simulator.

.DESCRIPTION
  Authenticates as a synthetic test technician using environment variables, ensures the
  technician is ONLINE, and posts smoothly interpolated GPS updates toward a target
  booking coordinate so live tracking can be exercised without walking outdoors.

  Reads credentials STRICTLY from environment variables and NEVER prints passwords,
  cookies, tokens, or full phone numbers.

.ENVIRONMENT VARIABLES
  QF_API_BASE_URL       Default: http://localhost:8080/api
  QF_TECH_PHONE         Required: synthetic technician phone in E.164 (e.g. +919000050001)
  QF_TECH_PASSWORD      Required: synthetic technician password
  QF_START_LAT          Default: 19.1348 (Azad Nagar, Andheri West)
  QF_START_LNG          Default: 72.8308
  QF_TARGET_LAT         Default: 19.1297 (Pilot booking pin)
  QF_TARGET_LNG         Default: 72.8330
  QF_REQUEST_ID         Optional: active booking UUID for location snapshot context
  QF_STEPS              Default: 10
  QF_INTERVAL_SECONDS   Default: 5
  QF_ACCURACY_M         Default: 12.0
#>

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

$apiBase = if ($env:QF_API_BASE_URL) { $env:QF_API_BASE_URL.TrimEnd('/') } else { 'http://localhost:8080/api' }
$phone = $env:QF_TECH_PHONE
$password = $env:QF_TECH_PASSWORD

if ([string]::IsNullOrWhiteSpace($phone) -or [string]::IsNullOrWhiteSpace($password)) {
    Write-Error 'Set QF_TECH_PHONE and QF_TECH_PASSWORD environment variables before running this script.'
    exit 1
}

$startLat = if ($env:QF_START_LAT) { [double]$env:QF_START_LAT } else { 19.1348 }
$startLng = if ($env:QF_START_LNG) { [double]$env:QF_START_LNG } else { 72.8308 }
$targetLat = if ($env:QF_TARGET_LAT) { [double]$env:QF_TARGET_LAT } else { 19.1297 }
$targetLng = if ($env:QF_TARGET_LNG) { [double]$env:QF_TARGET_LNG } else { 72.8330 }
$steps = if ($env:QF_STEPS) { [int]$env:QF_STEPS } else { 10 }
$intervalSeconds = if ($env:QF_INTERVAL_SECONDS) { [int]$env:QF_INTERVAL_SECONDS } else { 5 }
$accuracyM = if ($env:QF_ACCURACY_M) { [double]$env:QF_ACCURACY_M } else { 12.0 }
$requestId = $env:QF_REQUEST_ID

if ($steps -lt 1) { $steps = 1 }
if ($intervalSeconds -lt 1) { $intervalSeconds = 1 }

$maskedPhone = if ($phone.Length -ge 2) { '***' + $phone.Substring($phone.Length - 2) } else { '***' }
Write-Host "[TEST MODE] Starting GPS movement simulation for technician $maskedPhone ($steps steps, ${intervalSeconds}s interval)"

$session = New-Object Microsoft.PowerShell.Commands.WebRequestSession

# 1. Fetch CSRF cookie/token
$csrfResp = Invoke-RestMethod -Uri "$apiBase/technician/auth/csrf" -Method Get -WebSession $session
$csrfToken = $csrfResp.token

# 2. Authenticate technician (credentials never printed)
$loginBody = @{
    phoneE164 = $phone
    password  = $password
} | ConvertTo-Json -Compress

Invoke-RestMethod -Uri "$apiBase/technician/auth/login" `
    -Method Post `
    -ContentType 'application/json' `
    -Headers @{ 'X-XSRF-TOKEN' = $csrfToken } `
    -Body $loginBody `
    -WebSession $session | Out-Null

# Refresh CSRF token after login session establishment
$csrfResp = Invoke-RestMethod -Uri "$apiBase/technician/auth/csrf" -Method Get -WebSession $session
$csrfToken = $csrfResp.token

Write-Host "[TEST MODE] Authenticated technician $maskedPhone successfully."

# 3. Ensure technician is ONLINE with initial fix at start coordinates
$presence = Invoke-RestMethod -Uri "$apiBase/technician/me/presence" -Method Get -WebSession $session
if (-not $presence.online) {
    $goOnlineBody = @{
        latitude   = $startLat
        longitude  = $startLng
        accuracyM  = $accuracyM
        source     = 'BROWSER_GPS_SIM'
        recordedAt = (Get-Date).ToUniversalTime().ToString('o')
    } | ConvertTo-Json -Compress

    Invoke-RestMethod -Uri "$apiBase/technician/me/online" `
        -Method Post `
        -ContentType 'application/json' `
        -Headers @{ 'X-XSRF-TOKEN' = $csrfToken } `
        -Body $goOnlineBody `
        -WebSession $session | Out-Null

    Write-Host "[TEST MODE] Technician $maskedPhone transitioned to ONLINE."
}

# 4. Stream interpolated GPS fixes toward target booking coordinates
for ($i = 1; $i -le $steps; $i++) {
    $ratio = $i / [double]$steps
    $lat = [Math]::Round($startLat + (($targetLat - $startLat) * $ratio), 6)
    $lng = [Math]::Round($startLng + (($targetLng - $startLng) * $ratio), 6)
    $nowIso = (Get-Date).ToUniversalTime().ToString('o')

    $payloadMap = @{
        latitude   = $lat
        longitude  = $lng
        accuracyM  = $accuracyM
        source     = 'BROWSER_GPS_SIM'
        recordedAt = $nowIso
    }
    if (-not [string]::IsNullOrWhiteSpace($requestId)) {
        $payloadMap['requestContextId'] = $requestId
    }
    $locBody = $payloadMap | ConvertTo-Json -Compress

    $res = Invoke-RestMethod -Uri "$apiBase/technician/me/location" `
        -Method Post `
        -ContentType 'application/json' `
        -Headers @{ 'X-XSRF-TOKEN' = $csrfToken } `
        -Body $locBody `
        -WebSession $session

    Write-Host ("Step {0}/{1}: state={2}, presence={3}, stored={4}, throttled={5}" -f `
        $i, $steps, $res.locationState, $res.presenceStatus, $res.snapshotStored, $res.throttled)

    if ($i -lt $steps) {
        Start-Sleep -Seconds $intervalSeconds
    }
}

Write-Host "[TEST MODE] GPS movement simulation finished for technician $maskedPhone."
