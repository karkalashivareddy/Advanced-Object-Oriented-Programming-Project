[CmdletBinding()]
param(
  [Parameter(Mandatory)][string]$MongoUri,
  [Parameter(Mandatory)][string]$Database,
  [Parameter(Mandatory)][string]$DestinationDirectory,
  [switch]$OverwriteExistingBundle
)

. "$PSScriptRoot/common.ps1"
Assert-MongoDatabaseName -Database $Database
Assert-MongoUri -MongoUri $MongoUri -Database $Database
Assert-MongoTools

$destination = [IO.Path]::GetFullPath($DestinationDirectory)
$destinationParent = [IO.Path]::GetDirectoryName($destination)
if (-not $destinationParent -or $destination -eq [IO.Path]::GetPathRoot($destination)) {
  throw 'DestinationDirectory must be a specific bundle directory, not a filesystem root.'
}

if (Test-Path -LiteralPath $destination -PathType Leaf) {
  throw 'DestinationDirectory exists as a file; refusing to replace it.'
}
if ((Test-Path -LiteralPath $destination -PathType Container) -and -not $OverwriteExistingBundle) {
  throw 'DestinationDirectory already exists. Choose a new path or pass -OverwriteExistingBundle to preserve it and replace this exact bundle.'
}

[void][IO.Directory]::CreateDirectory($destinationParent)
$bundleName = [IO.Path]::GetFileName($destination.TrimEnd([IO.Path]::DirectorySeparatorChar, [IO.Path]::AltDirectorySeparatorChar))
$stage = Join-Path $destinationParent (".$bundleName.partial.$([guid]::NewGuid().ToString('N'))")
[void][IO.Directory]::CreateDirectory($stage)

try {
  $archiveName = 'database.archive.gz'
  $archivePath = Join-Path $stage $archiveName
  $dumpArgs = @('--uri', $MongoUri, '--db', $Database, '--gzip', "--archive=$archivePath")
  & mongodump @dumpArgs
  if ($LASTEXITCODE -ne 0) {
    throw "mongodump failed with exit code $LASTEXITCODE."
  }
  if (-not (Test-Path -LiteralPath $archivePath -PathType Leaf) -or (Get-Item -LiteralPath $archivePath).Length -le 0) {
    throw 'mongodump did not produce a non-empty archive.'
  }

  $manifest = [ordered]@{
    schemaVersion = 1
    database = $Database
    archiveFile = $archiveName
    archiveBytes = (Get-Item -LiteralPath $archivePath).Length
    archiveSha256 = Get-Sha256 -Path $archivePath
    createdAtUtc = [DateTime]::UtcNow.ToString('o')
    tools = [ordered]@{
      mongodump = Get-MongoToolVersion -Tool 'mongodump'
      mongorestore = Get-MongoToolVersion -Tool 'mongorestore'
      mongosh = Get-MongoToolVersion -Tool 'mongosh'
    }
    warning = 'Database dumps may contain sensitive donor or patient data. Use synthetic data for release testing; secure, access-control, encrypt, and retain any authorized real-data backup according to approved policy.'
  }
  $json = $manifest | ConvertTo-Json -Depth 5
  $utf8NoBom = [Text.UTF8Encoding]::new($false)
  [IO.File]::WriteAllText((Join-Path $stage 'manifest.json'), $json, $utf8NoBom)

  $previous = $null
  if (Test-Path -LiteralPath $destination -PathType Container) {
    $previous = "$destination.previous.$([DateTime]::UtcNow.ToString('yyyyMMddTHHmmssfffZ')).$([guid]::NewGuid().ToString('N'))"
    Move-Item -LiteralPath $destination -Destination $previous
  }
  try {
    Move-Item -LiteralPath $stage -Destination $destination
  } catch {
    if ($previous -and -not (Test-Path -LiteralPath $destination)) {
      Move-Item -LiteralPath $previous -Destination $destination
    }
    throw
  }

  [pscustomobject]@{
    database = $Database
    bundle = $destination
    archive = Join-Path $destination $archiveName
    sha256 = $manifest.archiveSha256
    createdAtUtc = $manifest.createdAtUtc
    previousBundlePreservedAt = $previous
  } | ConvertTo-Json -Depth 4
} finally {
  if (Test-Path -LiteralPath $stage -PathType Container) {
    Remove-Item -LiteralPath $stage -Recurse -Force
  }
}
