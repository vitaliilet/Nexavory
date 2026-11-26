$required = @("DB_PASSWORD", "JWT_SECRET")
$optional = @("DB_USER", "DB_URL", "COINGECKO_API_KEY", "STRIPE_TEST_KEY", "CORS_ALLOWED_ORIGINS")
foreach ($v in ($required + $optional)) {
    $value = [Environment]::GetEnvironmentVariable($v, "Process")
    if ([string]::IsNullOrWhiteSpace($value)) {
        $value = [Environment]::GetEnvironmentVariable($v, "User")
    }
    if ([string]::IsNullOrWhiteSpace($value)) {
        if ($required -contains $v) { Write-Host "Missing variable: $v" -ForegroundColor Red; exit 1 }
        continue
    }
    [Environment]::SetEnvironmentVariable($v, $value, "Process")
    Write-Host "$v : OK" -ForegroundColor Green
}
Set-Location $PSScriptRoot
.\mvnw.cmd spring-boot:run
exit $LASTEXITCODE
