param()
$ErrorActionPreference = 'Stop'
$python = Get-Command python -ErrorAction SilentlyContinue
if ($null -eq $python) {
    Write-Output 'FAIL nutrition-grade code=3 reason=PYTHON_3_10_REQUIRED'
    Write-Output '{"pass":false,"code":3,"reason":"PYTHON_3_10_REQUIRED"}'
    exit 3
}
& $python.Source -B (Join-Path $PSScriptRoot 'grade.py') @args
exit $LASTEXITCODE
