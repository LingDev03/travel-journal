param(
    [Parameter(Mandatory = $true)]
    [string]$InputPath,
    [string]$OutputPath,
    [int]$Limit = 0,
    [int]$DelayMilliseconds = 200
)

$ErrorActionPreference = 'Stop'
$apiKey = $env:GOOGLE_MAPS_API_KEY
if ([string]::IsNullOrWhiteSpace($apiKey)) {
    throw 'Set GOOGLE_MAPS_API_KEY to a Google Maps Platform key with the Geocoding API enabled.'
}
if ($DelayMilliseconds -lt 0) { throw 'DelayMilliseconds cannot be negative.' }

$resolvedInput = (Resolve-Path -LiteralPath $InputPath).Path
if (-not $OutputPath) {
    $directory = Split-Path -Parent $resolvedInput
    $baseName = [IO.Path]::GetFileNameWithoutExtension($resolvedInput)
    $OutputPath = Join-Path $directory "$baseName.geocoded.csv"
}

$rows = @(Import-Csv -LiteralPath $resolvedInput)
if ($rows.Count -eq 0) { throw 'Input CSV is empty.' }
$requiredColumns = @('name', 'address', 'city', 'country', 'latitude', 'longitude')
$columns = @($rows[0].PSObject.Properties.Name)
foreach ($column in $requiredColumns) {
    if ($column -notin $columns) { throw "Input CSV is missing required column '$column'." }
}

$pending = @($rows | Where-Object {
    [string]::IsNullOrWhiteSpace($_.latitude) -or [string]::IsNullOrWhiteSpace($_.longitude)
})
if ($Limit -gt 0) { $pending = @($pending | Select-Object -First $Limit) }

$updated = 0
$noMatch = 0
$index = 0
foreach ($row in $pending) {
    $index++
    $parts = @($row.name, $row.address, $row.city, 'Việt Nam') | Where-Object { -not [string]::IsNullOrWhiteSpace($_) }
    $query = [Uri]::EscapeDataString(($parts -join ', '))
    $url = "https://maps.googleapis.com/maps/api/geocode/json?address=$query&components=country%3AVN&key=$([Uri]::EscapeDataString($apiKey))"
    $response = Invoke-RestMethod -Method Get -Uri $url -TimeoutSec 30

    if ($response.status -eq 'OK' -and $response.results.Count -gt 0) {
        $point = $response.results[0].geometry.location
        $lat = [double]$point.lat
        $lng = [double]$point.lng
        # Restrict imported coordinates to Vietnam's mainland envelope used by the app.
        if ($lat -ge 8.18 -and $lat -le 23.39 -and $lng -ge 102.14 -and $lng -le 109.47) {
            $row.latitude = $lat.ToString([Globalization.CultureInfo]::InvariantCulture)
            $row.longitude = $lng.ToString([Globalization.CultureInfo]::InvariantCulture)
            $updated++
            Write-Output "[$index/$($pending.Count)] OK: $($row.name) -> $($row.latitude), $($row.longitude)"
        } else {
            $noMatch++
            Write-Warning "[$index/$($pending.Count)] First result fell outside the app's Vietnam map bounds: $($row.name)"
        }
    } elseif ($response.status -eq 'ZERO_RESULTS') {
        $noMatch++
        Write-Warning "[$index/$($pending.Count)] No result: $($row.name)"
    } else {
        $message = if ($response.error_message) { $response.error_message } else { $response.status }
        throw "Google Geocoding failed for '$($row.name)': $message"
    }

    if ($DelayMilliseconds -gt 0) { Start-Sleep -Milliseconds $DelayMilliseconds }
}

$outputDirectory = Split-Path -Parent ([IO.Path]::GetFullPath($OutputPath))
if ($outputDirectory) { New-Item -ItemType Directory -Force -Path $outputDirectory | Out-Null }
$rows | Export-Csv -LiteralPath $OutputPath -NoTypeInformation -Encoding utf8NoBOM
Write-Output "Finished. Geocoded: $updated; no match/out of bounds: $noMatch; already had coordinates: $($rows.Count - $pending.Count)."
Write-Output "Output: $([IO.Path]::GetFullPath($OutputPath))"
Write-Warning 'Google Maps Platform billing may apply. Review Google Maps Platform terms before retaining or reusing geocoded coordinates.'
