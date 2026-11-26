$ErrorActionPreference = 'Stop'
foreach ($v in @('DB_USER','DB_PASSWORD','JWT_SECRET')) {
    $value = [Environment]::GetEnvironmentVariable($v,'Process')
    if ([string]::IsNullOrWhiteSpace($value)) { $value = [Environment]::GetEnvironmentVariable($v,'User') }
    if (-not [string]::IsNullOrWhiteSpace($value)) { [Environment]::SetEnvironmentVariable($v,$value,'Process') }
}
if ([string]::IsNullOrWhiteSpace($env:DB_PASSWORD)) { throw 'Set DB_PASSWORD first.' }
$env:RUN_DB_TESTS = 'true'
Set-Location $PSScriptRoot
.\mvnw.cmd clean test
exit $LASTEXITCODE
