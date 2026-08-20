$ErrorActionPreference = 'Continue'
Write-Output '=== git credential ==='
$credInput = "protocol=https`nhost=github.com`n`n"
$cred = $credInput | git credential fill 2>&1
$cred | ForEach-Object {
  if ($_ -match '^password=') { 'password=***' }
  elseif ($_ -match '^oauth_refresh_token=') { 'oauth_refresh_token=***' }
  else { $_ }
}
Write-Output '=== ls-remote tags ==='
git ls-remote --tags origin
Write-Output '=== done ==='
