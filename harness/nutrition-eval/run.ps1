[CmdletBinding()]
param([string]$Config, [switch]$SelfTest, [switch]$TestLauncherParity)
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
$module = $PSScriptRoot
$root = [IO.Path]::GetFullPath((Join-Path $module '../..'))
$runs = Join-Path $module 'runs'
$launch = $null
function Write-LauncherFailure([int]$Code, [string]$Reason) {
    $reportText = 'unavailable'
    if ($null -ne $launch) {
        try {
            $reportText = Join-Path $launch 'launcher-report.json'
            @{ artifactVersion = 1; status = 'FAIL'; exitCode = $Code; reason = $Reason } |
                ConvertTo-Json | Set-Content -LiteralPath $reportText -Encoding UTF8
        } catch { $Code = 4; $Reason = 'LAUNCHER_REPORT_WRITE_FAILURE'; $reportText = 'unavailable' }
    }
    Write-Output ('FAIL nutrition-eval code=' + $Code + ' reason=' + $Reason + ' report=' + $reportText)
    exit $Code
}
function Stop-Evaluation([int]$Code, [string]$Reason) {
    # Leave collected function output before the outer boundary emits a failure and exits.
    $failure = [InvalidOperationException]::new($Reason)
    $failure.Data['FoodUsExitCode'] = $Code
    $failure.Data['FoodUsReason'] = $Reason
    throw $failure
}
function Invoke-Evaluation([string]$RelativeConfig, [bool]$RunSelfTest) {
    if ($RelativeConfig -notmatch '^[A-Za-z0-9_./-]{1,512}\.json$' -or $RelativeConfig.StartsWith('/') -or @($RelativeConfig.Split('/')) -contains '..') { Stop-Evaluation 2 'INVALID_CONFIG_PATH' }
    $gradle = Join-Path $root 'gradlew.bat'
    $arguments = @('--no-daemon', '--console=plain', ':app:nutritionEval', ('-PnutritionEval.config=' + $RelativeConfig), ('-PnutritionEval.selfTest=' + $RunSelfTest.ToString().ToLowerInvariant()))
    $logName = 'gradle-' + [Guid]::NewGuid().ToString('N') + '.log'
    $log = Join-Path $launch $logName
    Push-Location $root
    $savedPreference = $ErrorActionPreference
    try {
        # Native stderr is captured as data; process/report status determines success.
        $ErrorActionPreference = 'Continue'
        $output = @(& $gradle @arguments 2>&1 | ForEach-Object { $_.ToString() })
        $processCode = $LASTEXITCODE
    } finally { $ErrorActionPreference = $savedPreference; Pop-Location }
    $output | Set-Content -LiteralPath $log -Encoding UTF8
    $marker = @($output | Where-Object { $_ -match '^(PASS|FAIL) nutrition-eval code=([0-4]) reason=([A-Z0-9_]+) report=(.+)$' } | Select-Object -Last 1)
    if ($marker.Count -ne 1) { Stop-Evaluation 3 'CLI_BUILD_OR_TOOL_FAILURE' }
    if ($marker[0] -notmatch '^(PASS|FAIL) nutrition-eval code=([0-4]) reason=([A-Z0-9_]+) report=(.+)$') { Stop-Evaluation 4 'CLI_REPORT_INVALID' }
    $code = [int]$Matches[2]
    $reportPath = $Matches[4]
    $report = Get-Content -LiteralPath $reportPath -Raw | ConvertFrom-Json
    if ($report.exitCode -ne $code -or ($processCode -ne 0 -and $code -eq 0)) { Stop-Evaluation 4 'CLI_REPORT_MISMATCH' }
    Write-Output $marker[0]
    return @{ ExitCode = $code; Report = $report }
}
try {
    if (Test-Path -LiteralPath $runs) {
        if ((Get-Item -LiteralPath $runs).Attributes -band [IO.FileAttributes]::ReparsePoint) { throw 'Unsafe runs path' }
    } else { [void](New-Item -ItemType Directory -Path $runs) }
    $launch = Join-Path $runs ('launcher-' + [DateTime]::UtcNow.ToString('yyyyMMddTHHmmssfffZ') + '-' + [Guid]::NewGuid().ToString('N'))
    [void](New-Item -ItemType Directory -Path $launch)
    $modes = [int]$SelfTest.IsPresent + [int]$TestLauncherParity.IsPresent + [int](-not [string]::IsNullOrWhiteSpace($Config))
    if ($modes -gt 1) { Write-LauncherFailure 2 'ARGUMENT_MODES_CONFLICT' }
    if (-not (Test-Path -LiteralPath (Join-Path $root 'gradlew.bat'))) { Write-LauncherFailure 3 'GRADLE_WRAPPER_MISSING' }
    if ($SelfTest) {
        $result = @(Invoke-Evaluation 'harness/nutrition-eval/config.json' $true)
        $result | Where-Object { $_ -is [string] } | Write-Output
        exit $result[-1].ExitCode
    }
    if (-not [string]::IsNullOrWhiteSpace($Config)) {
        $result = @(Invoke-Evaluation $Config $false)
        $result | Where-Object { $_ -is [string] } | Write-Output
        exit $result[-1].ExitCode
    }
    . (Join-Path $module 'launcher.ps1')
    $initial = Get-Content -LiteralPath (Join-Path $module 'config.json') -Raw | ConvertFrom-Json
    if ($TestLauncherParity) {
        $initial.mode = 'offline'; $initial.lane = 'C'; $initial.cases = @('label-rice'); $initial.repeats = 2
        $projected = New-LauncherConfig -Initial $initial -Lane 'C' -AiEndpoint $initial.ai.endpoint -Model $initial.ai.model -Provider $initial.ocr.provider -OcrEndpoint $initial.ocr.endpoint -Cases @('label-rice') -Repeats 2 -Live $false
        if (($initial | ConvertTo-Json -Depth 30 -Compress) -ne ($projected | ConvertTo-Json -Depth 30 -Compress)) { Write-LauncherFailure 1 'LAUNCHER_CONFIG_PARITY' }
        $hashes = @()
        foreach ($entry in @(@{ Name = 'config-mode.json'; Config = $initial }, @{ Name = 'launcher-mode.json'; Config = $projected })) {
            $file = Join-Path $launch $entry.Name
            $entry.Config | ConvertTo-Json -Depth 30 | Set-Content -LiteralPath $file -Encoding UTF8
            $relative = 'harness/nutrition-eval/runs/' + (Split-Path $launch -Leaf) + '/' + $entry.Name
            $result = @(Invoke-Evaluation $relative $false)
            $result | Where-Object { $_ -is [string] } | Write-Output
            if ($result[-1].ExitCode -ne 0) { exit $result[-1].ExitCode }
            $run = Get-Content -LiteralPath (Join-Path $result[-1].Report.resultDirectory 'run.json') -Raw | ConvertFrom-Json
            $hashes += $run.configSha256
        }
        if ($hashes[0] -ne $hashes[1]) { Write-LauncherFailure 1 'SHARED_CORE_CONFIG_PARITY' }
        @{ status = 'PASS'; exitCode = 0; reason = 'LAUNCHER_PROJECTION_AND_SHARED_CORE_PARITY'; configSha256 = $hashes[0] } | ConvertTo-Json | Set-Content -LiteralPath (Join-Path $launch 'launcher-report.json') -Encoding UTF8
        Write-Output ('PASS nutrition-eval-launcher-parity code=0 report=' + (Join-Path $launch 'launcher-report.json'))
        exit 0
    }
    $selection = Show-EvaluationLauncher -Initial $initial -DataRoot (Join-Path $root 'harness/eval-data')
    if ($null -eq $selection) { Write-LauncherFailure 2 'LAUNCHER_CANCELLED_NO_REQUESTS' }
    $selection | ConvertTo-Json -Depth 30 | Set-Content -LiteralPath (Join-Path $launch 'launcher-config.json') -Encoding UTF8
    $relative = 'harness/nutrition-eval/runs/' + (Split-Path $launch -Leaf) + '/launcher-config.json'
    $result = @(Invoke-Evaluation $relative $false)
    $result | Where-Object { $_ -is [string] } | Write-Output
    exit $result[-1].ExitCode
} catch {
    # Exception messages can include arbitrary input; retain only a fixed category.
    $caughtException = $_.Exception
    while ($null -ne $caughtException.InnerException -and -not $caughtException.Data.Contains('FoodUsExitCode')) {
        $caughtException = $caughtException.InnerException
    }
    if ($caughtException.Data.Contains('FoodUsExitCode')) {
        Write-LauncherFailure ([int]$caughtException.Data['FoodUsExitCode']) ([string]$caughtException.Data['FoodUsReason'])
    }
    Write-LauncherFailure 4 'LAUNCHER_INFRASTRUCTURE_FAILURE'
}
