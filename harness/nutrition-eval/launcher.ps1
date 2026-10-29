Set-StrictMode -Version Latest

# One projection from visible controls to the same versioned CLI config used by file mode.
function New-LauncherConfig {
    param([Parameter(Mandatory)]$Initial, [string]$Lane, [string]$AiEndpoint, [string]$Model,
        [string]$Provider, [string]$OcrEndpoint, [string[]]$Cases, [int]$Repeats, [bool]$Live)
    $copy = $Initial | ConvertTo-Json -Depth 30 | ConvertFrom-Json
    $copy.mode = if ($Live) { 'live' } else { 'offline' }
    $copy.lane = $Lane
    $copy.ai.endpoint = $AiEndpoint
    $copy.ai.model = $Model
    $copy.ocr.provider = $Provider
    $copy.ocr.endpoint = $OcrEndpoint
    $copy.cases = @($Cases)
    $copy.repeats = $Repeats
    return $copy
}

function Show-EvaluationLauncher {
    param([Parameter(Mandatory)]$Initial, [Parameter(Mandatory)][string]$DataRoot)
    Add-Type -AssemblyName System.Windows.Forms
    Add-Type -AssemblyName System.Drawing
    [System.Windows.Forms.Application]::EnableVisualStyles()
    $form = New-Object System.Windows.Forms.Form
    $form.Text = 'FoodUs controlled nutrition evaluation'
    $form.Size = New-Object System.Drawing.Size(650, 670)
    $form.StartPosition = 'CenterScreen'
    $form.FormBorderStyle = 'FixedDialog'
    $form.MaximizeBox = $false
    $controls = @{}
    function Add-TextRow([string]$Name, [string]$Title, [string]$Value, [int]$Y) {
        $label = New-Object System.Windows.Forms.Label
        $label.Text = $Title; $label.Location = New-Object System.Drawing.Point(15, $Y)
        $label.Size = New-Object System.Drawing.Size(150, 25)
        $box = New-Object System.Windows.Forms.TextBox
        $box.Name = $Name; $box.Text = $Value
        $box.Location = New-Object System.Drawing.Point(170, $Y)
        $box.Size = New-Object System.Drawing.Size(445, 25)
        $box.AccessibleName = $Title
        $form.Controls.Add($label); $form.Controls.Add($box)
        $controls[$Name] = $box
    }
    $laneLabel = New-Object System.Windows.Forms.Label
    $laneLabel.Text = 'Lane'; $laneLabel.Location = New-Object System.Drawing.Point(15, 20)
    $lane = New-Object System.Windows.Forms.ComboBox
    $lane.Name = 'Lane'; $lane.AccessibleName = 'Evaluation lane'
    $lane.DropDownStyle = 'DropDownList'
    $lane.Location = New-Object System.Drawing.Point(170, 20); $lane.Width = 445
    $lane.Items.AddRange(@('A: Vision route and food estimate', 'B: OCR only', 'C: OCR plus strict text parser', 'D: Direct vision label baseline'))
    $lane.SelectedIndex = @('A', 'B', 'C', 'D').IndexOf([string]$Initial.lane)
    $form.Controls.Add($laneLabel); $form.Controls.Add($lane)
    Add-TextRow 'AiEndpoint' 'AI endpoint (HTTPS)' $Initial.ai.endpoint 60
    Add-TextRow 'Model' 'AI model' $Initial.ai.model 100
    $providerLabel = New-Object System.Windows.Forms.Label
    $providerLabel.Text = 'OCR provider'; $providerLabel.Location = New-Object System.Drawing.Point(15, 140)
    $provider = New-Object System.Windows.Forms.ComboBox
    $provider.Name = 'OcrProvider'; $provider.AccessibleName = 'OCR provider'
    $provider.DropDownStyle = 'DropDownList'; $provider.Items.Add('ocr-space') | Out-Null
    $provider.SelectedIndex = 0; $provider.Location = New-Object System.Drawing.Point(170, 140); $provider.Width = 445
    $form.Controls.Add($providerLabel); $form.Controls.Add($provider)
    Add-TextRow 'OcrEndpoint' 'OCR endpoint (HTTPS)' $Initial.ocr.endpoint 180
    $caseLabel = New-Object System.Windows.Forms.Label
    $caseLabel.Text = 'Cases (checked only)'; $caseLabel.Location = New-Object System.Drawing.Point(15, 225)
    $cases = New-Object System.Windows.Forms.CheckedListBox
    $cases.Name = 'Cases'; $cases.AccessibleName = 'Controlled cases'
    $cases.CheckOnClick = $true
    $cases.Location = New-Object System.Drawing.Point(170, 225); $cases.Size = New-Object System.Drawing.Size(445, 210)
    foreach ($directory in @(Get-ChildItem -LiteralPath $DataRoot -Directory | Where-Object { $_.Name -ne 'licenses' } | Sort-Object Name)) {
        $selected = @($Initial.cases).Count -eq 0 -or @($Initial.cases) -contains $directory.Name
        [void]$cases.Items.Add($directory.Name, $selected)
    }
    $form.Controls.Add($caseLabel); $form.Controls.Add($cases)
    $repeatLabel = New-Object System.Windows.Forms.Label
    $repeatLabel.Text = 'Repeats (1–20)'; $repeatLabel.Location = New-Object System.Drawing.Point(15, 450)
    $repeat = New-Object System.Windows.Forms.NumericUpDown
    $repeat.Name = 'Repeats'; $repeat.AccessibleName = 'Repeat count'
    $repeat.Minimum = 1; $repeat.Maximum = 20; $repeat.Value = $Initial.repeats
    $repeat.Location = New-Object System.Drawing.Point(170, 450)
    $form.Controls.Add($repeatLabel); $form.Controls.Add($repeat)
    $live = New-Object System.Windows.Forms.CheckBox
    $live.Name = 'Live'; $live.AccessibleName = 'Make live provider requests'
    $live.Text = 'LIVE provider requests (may incur charges; environment keys required)'
    $live.Checked = $false; $live.Location = New-Object System.Drawing.Point(15, 490); $live.Width = 605
    $form.Controls.Add($live)
    $note = New-Object System.Windows.Forms.Label
    $note.Text = 'Default: offline mock responses. C excludes vision classification. D is evaluation-only.'
    $note.Location = New-Object System.Drawing.Point(15, 520); $note.Size = New-Object System.Drawing.Size(605, 40)
    $form.Controls.Add($note)
    $run = New-Object System.Windows.Forms.Button
    $run.Text = 'Run'; $run.Name = 'Run'; $run.AccessibleName = 'Run controlled evaluation'
    $run.Location = New-Object System.Drawing.Point(425, 575)
    $cancel = New-Object System.Windows.Forms.Button
    $cancel.Text = 'Cancel'; $cancel.DialogResult = [System.Windows.Forms.DialogResult]::Cancel
    $cancel.Location = New-Object System.Drawing.Point(525, 575)
    $form.Controls.Add($run); $form.Controls.Add($cancel); $form.CancelButton = $cancel
    $form.Tag = $null
    $run.Add_Click({
        if ($cases.CheckedItems.Count -eq 0) {
            [void][System.Windows.Forms.MessageBox]::Show('Select at least one case.'); return
        }
        $selectedLane = @('A', 'B', 'C', 'D')[$lane.SelectedIndex]
        $selectedCases = @($cases.CheckedItems | ForEach-Object { [string]$_ })
        if ($selectedLane -ne 'A' -and @($selectedCases | Where-Object { -not $_.StartsWith('label-') }).Count -gt 0) {
            [void][System.Windows.Forms.MessageBox]::Show('Lanes B, C and D require label cases. Uncheck food cases.'); return
        }
        $form.Tag = New-LauncherConfig -Initial $Initial -Lane $selectedLane -AiEndpoint $controls.AiEndpoint.Text -Model $controls.Model.Text -Provider $provider.SelectedItem -OcrEndpoint $controls.OcrEndpoint.Text -Cases $selectedCases -Repeats ([int]$repeat.Value) -Live $live.Checked
        $form.DialogResult = [System.Windows.Forms.DialogResult]::OK; $form.Close()
    })
    $response = $form.ShowDialog()
    $value = $form.Tag
    $form.Dispose()
    if ($response -ne [System.Windows.Forms.DialogResult]::OK) { return $null }
    return $value
}
