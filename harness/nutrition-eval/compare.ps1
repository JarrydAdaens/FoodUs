param()
$ErrorActionPreference = 'Stop'
$python = Get-Command python -ErrorAction SilentlyContinue
if ($null -eq $python) {
    Write-Output 'FAIL nutrition-compare code=3 reason=PYTHON_3_10_REQUIRED'
    Write-Output '{"pass":false,"code":3,"reason":"PYTHON_3_10_REQUIRED"}'
    exit 3
}
& $python.Source -B (Join-Path $PSScriptRoot 'compare.py') @args
exit $LASTEXITCODE
