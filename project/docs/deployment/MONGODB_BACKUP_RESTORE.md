# MongoDB backup and restore (v1)

These PowerShell scripts use MongoDB Database Tools and `mongosh` to back up
one explicitly selected database. Each bundle contains a compressed archive
and a JSON manifest with schema version, database name, tool versions, byte
length, UTC creation time, SHA-256 checksum, and a sensitive-data warning.

**Synthetic-data warning:** use synthetic data for demos and release testing.
MongoDB archives can contain donor, organization, authentication, and patient
information. This procedure does not encrypt archives or define production
access control, retention, off-site storage, or key management. Do not back up
real personal data until those controls and the applicable legal/privacy
requirements are approved.

## Prerequisites

- Windows PowerShell 5.1 or PowerShell 7.
- MongoDB Database Tools (`mongodump`, `mongorestore`) and `mongosh` on `PATH`.
- A URI supplied at invocation time with credentials permitted to read or
  restore only the selected database. Do not put URIs or credentials in source,
  command transcripts, or committed `.env` files.
- A destination directory protected by the local account's filesystem
  permissions. Backup and restore connect to the URI provided; they do not
  choose a server or database implicitly.

## Create a backup bundle

Use a fresh bundle path. Existing destination directories are refused by
default. `-OverwriteExistingBundle` is explicit opt-in; the old bundle is
renamed to a timestamped sibling and preserved before the new bundle is moved
into place.

```powershell
$mongoUri = Read-Host 'MongoDB URI (input is visible in this shell)'
$database = 'lifelink'
$bundle = Join-Path $PWD ('backups/lifelink-' + (Get-Date -Format 'yyyyMMdd-HHmmss'))
& ./project/scripts/mongodb/v1/backup.ps1 `
  -MongoUri $mongoUri `
  -Database $database `
  -DestinationDirectory $bundle
```

The script does not print the URI. Because the URI is a process argument to
MongoDB Database Tools, use a dedicated least-privilege account and a trusted
host. For noninteractive automation, load the URI from an approved secret store
in the process environment and pass it at runtime; never commit it.

## Restore into a clean environment

Use a separate, disposable MongoDB server for a restore drill. The database
name in the URI path, if present, must match the explicit `-Database`. Restore
validates the manifest version, selected database, archive path, byte length,
and SHA-256 before connecting. It dry-runs the archive, then checks that the
selected target database has no collections. If it is non-empty, restore is
refused unless `-AllowOverwriteExistingData` is supplied. That switch passes
`mongorestore --drop` scoped to the selected database's namespaces; test it
only against a disposable synthetic-data target. Matching collections are
replaced, while unrelated databases are not selected.

```powershell
$restoreUri = Read-Host 'URI for a separate clean MongoDB test server'
& ./project/scripts/mongodb/v1/restore.ps1 `
  -MongoUri $restoreUri `
  -Database 'lifelink' `
  -BundleDirectory $bundle
```

Verify representative records and indexes after the restore using an
independent client. A successful command alone is not evidence that the
application can use the restored data.

## Restore-drill evidence and limitations

Record the date, disposable server version, source/target database names,
manifest checksum, restored collection names/counts, index names, application
health, and a representative API workflow. Keep this evidence synthetic and
do not include credentials or personal data. The scripts create a
database-scoped logical dump; they do not provide replica-set point-in-time
recovery, oplog continuity, automated scheduling, retention, encryption,
recovery-time commitments, or clinical/legal approval. Deployment operators
must document and test those controls for their chosen MongoDB deployment.

### Current application-backed restore verification — 12 December 2026

- Source: isolated MongoDB **7.0.50** on loopback port `27030`. The repository
  backup script used MongoDB Database Tools **100.20.1**. The resulting archive
  SHA-256 was
  `3c46b51685e0148e0e84808f5d0fe0dc803a2d11f188c7934d343377be1dbb7f`.
- Target: a separate clean MongoDB **7.0.50** replica set on loopback port
  `27031`. Restore used the scripts without the overwrite option. Verification
  found **185/185 documents**, **24/24 collections**, and **67/67 indexes**;
  the source/target comparison reported zero differences.
- The application was then started against the restored database on loopback
  port `18102` with `SEED_DEMO_DATA=false`. Synthetic account login returned
  HTTP 200; the inventory page returned 10 units; analytics overview succeeded;
  bank inventory access returned HTTP 200; hospital inventory access returned
  HTTP 403; and a donor appointment POST followed by GET returned the persisted
  appointment with `id=2`. No credentials or tokens are recorded here.
- A separate full Playwright run against the isolated source database, before
  restoration, passed **50/50 executions across Chrome and Edge**. It is not a
  post-restore browser run and does not cover the complete donor-to-delivery
  lifecycle.
- This verifies this synthetic backup, clean restore, and selected application
  reads/writes against the restored database. It does not verify production
  backup scheduling, encryption, retention, replica-set failover, PITR, or
  real-data recovery objectives.

### Earlier synthetic drill — 12 December 2026

- Disposable, no-volume MongoDB 7.0.50 source and target containers were bound
  to loopback-only ports and removed after the drill. No existing LifeLink
  container or database volume was used.
- The source database `lifelink_backup_test` contained two synthetic records and
  indexes `_id_` and `bloodGroup_1`. Backup manifest/archive SHA-256:
  `1eff30e6735eeec6da412ccd3571791fdcc5740837988a6b62b0ef781bfff5c9`.
- A clean target restore returned 2 documents with no failed collections. An
  independent query found `sample-1` (`O_POSITIVE`) and `sample-2`
  (`A_NEGATIVE`); both expected indexes were present.
- A second restore into a non-empty target was refused by default. Explicit
  overwrite against the disposable target replaced the selected database and
  again restored the same two records and indexes.
- The restored database was not started under the LifeLink application, so this
  drill verifies archive integrity, restore behavior, records and indexes, but
  not post-restore application health or an API workflow. Production backup
  scheduling, encryption, retention and recovery objectives remain open.

### Isolated synthetic drill (2026-12-12)

- Source and target were disposable MongoDB `mongo:7.0.50` containers named
  `lifelink-backup-drill-20261212-src` and
  `lifelink-backup-drill-20261212-target`, each with no attached volume.
- The source database `lifelink_backup_test` contained only two synthetic
  documents in `synthetic`, with `_id_` and `bloodGroup_1` indexes.
- Backup archive SHA-256:
  `1eff30e6735eeec6da412ccd3571791fdcc5740837988a6b62b0ef781bfff5c9`.
- Clean-target restore completed with 2 documents restored and 0 failures.
  Independent `mongosh` verification found exactly `sample-1` / `O_POSITIVE`
  and `sample-2` / `A_NEGATIVE`; indexes were `_id_` and `bloodGroup_1`.
- Repeating restore without the overwrite switch was refused. After adding a
  synthetic target-only record, explicit `-AllowOverwriteExistingData`
  replaced the selected collection; post-restore verification again found the
  two source records, no target-only record, and both expected indexes.
- The repository application was not started against this isolated database,
  so no application health or API workflow was verified in this drill. This
  establishes archive integrity and MongoDB collection/index restoration only.
