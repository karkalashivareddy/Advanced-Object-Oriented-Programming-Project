Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

function Assert-MongoDatabaseName {
  param([Parameter(Mandatory)][string]$Database)
  if ($Database -notmatch '^[A-Za-z0-9_-]{1,63}$') {
    throw 'Database must be 1-63 letters, digits, underscores, or hyphens.'
  }
}

function Assert-MongoUri {
  param(
    [Parameter(Mandatory)][string]$MongoUri,
    [Parameter(Mandatory)][string]$Database
  )

  if ($MongoUri -notmatch '^mongodb(?:\+srv)?://[^\s]+$') {
    throw 'MongoUri must be a mongodb:// or mongodb+srv:// connection URI.'
  }

  # The URI may omit its path database. If one is present, reject mismatches;
  # the separate -Database argument remains the only selected dump namespace.
  $schemeEnd = $MongoUri.IndexOf('://', [StringComparison]::Ordinal)
  $authorityAndPath = $MongoUri.Substring($schemeEnd + 3).Split('?')[0]
  $pathStart = $authorityAndPath.IndexOf('/')
  if ($pathStart -ge 0) {
    $uriDatabase = $authorityAndPath.Substring($pathStart + 1).Split('/')[0]
    if ($uriDatabase -and $uriDatabase -ne $Database) {
      throw 'The database in MongoUri does not match the explicit Database argument.'
    }
  }
}

function Assert-MongoTools {
  foreach ($tool in @('mongodump', 'mongorestore', 'mongosh')) {
    if (-not (Get-Command $tool -ErrorAction SilentlyContinue)) {
      throw "Required MongoDB tool '$tool' is not on PATH. Install MongoDB Database Tools and mongosh."
    }
  }
}

function Get-MongoToolVersion {
  param([Parameter(Mandatory)][string]$Tool)
  $output = & $Tool --version 2>&1
  if ($LASTEXITCODE -ne 0) {
    throw "Could not read the version of '$Tool'."
  }
  return (($output | Out-String).Trim())
}

function Get-Sha256 {
  param([Parameter(Mandatory)][string]$Path)
  return (Get-FileHash -LiteralPath $Path -Algorithm SHA256).Hash.ToLowerInvariant()
}
