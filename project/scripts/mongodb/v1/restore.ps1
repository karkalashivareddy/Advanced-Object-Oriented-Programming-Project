[CmdletBinding()]
param(
  [Parameter(Mandatory)][string]$MongoUri,
  [Parameter(Mandatory)][string]$Database,
  [Parameter(Mandatory)][string]$BundleDirectory,
  [switch]$AllowOverwriteExistingData
)

. "$PSScriptRoot/common.ps1"
Assert-MongoDatabaseName -Database $Database
Assert-MongoUri -MongoUri $MongoUri -Database $Database
Assert-MongoTools

$bundle = [IO.Path]::GetFullPath($BundleDirectory)
if (-not (Test-Path -LiteralPath $bundle -PathType Container)) {
  throw 'BundleDirectory must name an existing backup bundle directory.'
}

$manifestPath = Join-Path $bundle 'manifest.json'
if (-not (Test-Path -LiteralPath $manifestPath -PathType Leaf)) {
  throw 'Backup manifest is missing.'
}
try {
  $manifest = Get-Content -LiteralPath $manifestPath -Raw | ConvertFrom-Json
} catch {
  throw 'Backup manifest is not valid JSON.'
}

if ($manifest.schemaVersion -ne 1) { throw 'Unsupported backup manifest schemaVersion.' }
if ($manifest.database -ne $Database) { throw 'Manifest database does not match the explicit Database argument.' }
if ($manifest.archiveFile -ne 'database.archive.gz') { throw 'Manifest archiveFile is invalid.' }
if ($manifest.archiveSha256 -notmatch '^[a-fA-F0-9]{64}$') { throw 'Manifest SHA-256 is invalid.' }

$archivePath = [IO.Path]::GetFullPath((Join-Path $bundle $manifest.archiveFile))
$bundlePrefix = $bundle.TrimEnd([IO.Path]::DirectorySeparatorChar, [IO.Path]::AltDirectorySeparatorChar) + [IO.Path]::DirectorySeparatorChar
if (-not $archivePath.StartsWith($bundlePrefix, [StringComparison]::OrdinalIgnoreCase)) {
  throw 'Manifest archive path escapes the backup bundle.'
}
if (-not (Test-Path -LiteralPath $archivePath -PathType Leaf)) { throw 'Backup archive is missing.' }
if ((Get-Item -LiteralPath $archivePath).Length -ne [long]$manifest.archiveBytes) {
  throw 'Backup archive length does not match the manifest.'
}
if ((Get-Sha256 -Path $archivePath) -ne $manifest.archiveSha256.ToLowerInvariant()) {
  throw 'Backup archive SHA-256 does not match the manifest; refusing restore.'
}

# Confirm the archive is readable before contacting the target database.
$dryRunArgs = @('--dryRun', '--uri', $MongoUri, '--gzip', "--archive=$archivePath", "--nsInclude=$Database.*")
& mongorestore @dryRunArgs
if ($LASTEXITCODE -ne 0) { throw "mongorestore dry-run failed with exit code $LASTEXITCODE." }

# Query only the explicitly selected database. If this check fails, fail closed.
$probeQuery = "const d=db.getSiblingDB('$Database'); print(JSON.stringify(d.getCollectionNames()));"
$probeOutput = & mongosh --quiet $MongoUri --eval $probeQuery 2>&1
if ($LASTEXITCODE -ne 0) { throw 'Could not verify the restore target database; refusing to restore.' }
try {
  $collectionJson = ($probeOutput | Select-Object -Last 1).ToString()
  $collections = ConvertFrom-Json -InputObject $collectionJson
} catch {
  throw 'Could not parse the restore target database collection list; refusing to restore.'
}
$collectionCount = if ($null -eq $collections) { 0 } elseif ($collections -is [array]) { $collections.Count } else { 1 }
if ($collectionCount -gt 0 -and -not $AllowOverwriteExistingData) {
  throw 'The target database already contains collections. Restore to a clean database or pass -AllowOverwriteExistingData to replace matching collections.'
}

$restoreArgs = @('--uri', $MongoUri, '--gzip', "--archive=$archivePath", "--nsInclude=$Database.*")
if ($AllowOverwriteExistingData) { $restoreArgs += '--drop' }
& mongorestore @restoreArgs
if ($LASTEXITCODE -ne 0) { throw "mongorestore failed with exit code $LASTEXITCODE." }

[pscustomobject]@{
  result = 'restored'
  database = $Database
  bundle = $bundle
  archiveSha256 = $manifest.archiveSha256
  overwriteMatchingCollections = [bool]$AllowOverwriteExistingData
  warning = $manifest.warning
} | ConvertTo-Json -Depth 4
