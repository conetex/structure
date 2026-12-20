[CmdletBinding()]
param(
    [Parameter(Mandatory=$true)][string]$MeasurementsCsv,
    [string]$Baseline = '',
    [string]$OutputMarkdown = '',
    [string]$OutputCsv = '',
    [string]$InvocationInfo = ''
)
$ErrorActionPreference = 'Stop'
$inv = [Globalization.CultureInfo]::InvariantCulture
$MeasurementsCsv = (Resolve-Path $MeasurementsCsv).Path
if (-not $OutputMarkdown) { $OutputMarkdown = Join-Path (Split-Path $MeasurementsCsv) 'summary.md' }
if (-not $OutputCsv) { $OutputCsv = Join-Path (Split-Path $MeasurementsCsv) 'summary.csv' }
$rows = @(Import-Csv $MeasurementsCsv | Where-Object { $_.status -eq 'OK' })
if ($rows.Count -eq 0) { throw "No successful measurements in $MeasurementsCsv" }
foreach ($required in @('entryId','round','scenario','opsPerSecond','elapsedSeconds')) {
    if (-not ($rows[0].PSObject.Properties.Name -contains $required)) { throw "Measurements CSV lacks required column '$required'." }
}
$commits = @($rows | Select-Object -ExpandProperty entryId -Unique)
if (-not $Baseline) { $Baseline = $commits[0] }
if ($commits -notcontains $Baseline) { throw "Baseline '$Baseline' not found. Available: $($commits -join ', ')" }

function Mean([double[]]$v) {
    if ($v.Count -eq 0) { return [double]::NaN }
    return ($v | Measure-Object -Average).Average
}
function StdDev([double[]]$v) {
    if ($v.Count -lt 2) { return 0.0 }
    $m = Mean $v
    $sum = 0.0
    foreach ($x in $v) { $sum += ($x - $m) * ($x - $m) }
    return [Math]::Sqrt($sum / ($v.Count - 1))
}
function Median([double[]]$v) {
    if ($v.Count -eq 0) { return [double]::NaN }
    $s = @($v | Sort-Object)
    $n = $s.Count
    if ($n % 2) { return $s[[int][Math]::Floor($n / 2)] }
    return ($s[$n / 2 - 1] + $s[$n / 2]) / 2.0
}
function F([double]$x, [string]$fmt = 'N3') { return $x.ToString($fmt, $inv) }
function MermaidText([string]$text) {
    return $text.Replace('\', '\\').Replace('"', '\"')
}
$mermaidSeriesSymbols = @('A','B','C','D','E','F','G','H','I','J','K','L')
function TCrit([int]$n) {
    $table = @{2=12.706;3=4.303;4=3.182;5=2.776;6=2.571;7=2.447;8=2.365;9=2.306;10=2.262;11=2.228;12=2.201;13=2.179;14=2.160;15=2.145;16=2.131;17=2.120;18=2.110;19=2.101;20=2.093;21=2.086;22=2.080;23=2.074;24=2.069;25=2.064;26=2.060;27=2.056;28=2.052;29=2.048;30=2.045}
    if ($table.ContainsKey($n)) { return $table[$n] }
    return 2.045
}
function Repeatability([int]$n, [double]$cv) {
    if ($n -lt 2) { return 'insufficient-data' }
    if ($cv -le 1) { return 'very-stable' }
    if ($cv -le 3) { return 'usable' }
    return 'noisy'
}

function ProfileNumber([object[]]$scenarioRows, [string]$name) {
    $values = @()
    foreach ($row in $scenarioRows) {
        if (-not $row.workloadConfig) { throw "Missing workloadConfig for scenario $($row.scenario)" }
        $match = [regex]::Match($row.workloadConfig, "(?:^| )" + [regex]::Escape($name) + "=([^ ]+)")
        if (-not $match.Success) { throw "Missing profile field '$name' for scenario $($row.scenario)" }
        $values += [double]::Parse($match.Groups[1].Value, $inv)
    }
    $unique = @($values | Select-Object -Unique)
    if ($unique.Count -ne 1) { throw "Inconsistent profile field '$name' for scenario $($scenarioRows[0].scenario)" }
    return [double]$unique[0]
}

$outRows = @()
$pairedRows = @()
$scenarios = @($rows | Select-Object -ExpandProperty scenario -Unique | Sort-Object)
foreach ($scenario in $scenarios) {
    $scenarioRows = @($rows | Where-Object { $_.scenario -eq $scenario })
    $minimumRelevantEffectPercent = ProfileNumber $scenarioRows 'minimumRelevantEffectPercent'
    $baselineRows = @($scenarioRows | Where-Object { $_.entryId -eq $Baseline })
    if ($baselineRows.Count -eq 0) { throw "Baseline has no measurements for $scenario" }

    foreach ($commit in $commits) {
        $g = @($scenarioRows | Where-Object { $_.entryId -eq $commit })
        if ($g.Count -eq 0) { continue }
        $displayLabel = if ($g[0].displayLabel) { $g[0].displayLabel } else { $commit }
        $vals = [double[]]@($g | ForEach-Object { [double]::Parse($_.opsPerSecond, $inv) })
        $secs = [double[]]@($g | ForEach-Object { [double]::Parse($_.elapsedSeconds, $inv) })
        $n = $vals.Count
        $mean = Mean $vals
        $median = Median $vals
        $stdDev = StdDev $vals
        $cv = if ($mean) { 100 * $stdDev / $mean } else { 0 }
        $ci = if ($n -gt 1) { (TCrit $n) * $stdDev / [Math]::Sqrt($n) } else { 0 }
        $repeatability = Repeatability $n $cv

        $pairedN = 0
        $pairedMean = [double]::NaN
        $pairedMedian = [double]::NaN
        $pairedStdDev = [double]::NaN
        $pairedCi = [double]::NaN
        $pairedLower = [double]::NaN
        $pairedUpper = [double]::NaN
        $positivePairs = 0
        $negativePairs = 0
        $zeroPairs = 0
        $effect = if ($commit -eq $Baseline) { 'baseline' } else { 'insufficient-data' }

        if ($commit -ne $Baseline) {
            $deltas = @()
            $rounds = @($baselineRows | Select-Object -ExpandProperty round -Unique | Sort-Object { [int]$_ })
            foreach ($round in $rounds) {
                $baseAtRound = @($baselineRows | Where-Object { $_.round -eq $round })
                $candidateAtRound = @($g | Where-Object { $_.round -eq $round })
                if ($baseAtRound.Count -gt 1 -or $candidateAtRound.Count -gt 1) {
                    throw "Expected at most one successful measurement per entry, scenario and round: scenario=$scenario round=$round baseline=$($baseAtRound.Count) candidate=$($candidateAtRound.Count)"
                }
                if ($baseAtRound.Count -eq 1 -and $candidateAtRound.Count -eq 1) {
                    $baseOps = [double]::Parse($baseAtRound[0].opsPerSecond, $inv)
                    $candidateOps = [double]::Parse($candidateAtRound[0].opsPerSecond, $inv)
                    if ($baseOps -le 0 -or $candidateOps -le 0) { throw "Non-positive throughput in paired round $round for $scenario" }
                    $delta = 100.0 * ($candidateOps / $baseOps - 1.0)
                    $deltas += $delta
                    if ($delta -gt 0) { $positivePairs++ } elseif ($delta -lt 0) { $negativePairs++ } else { $zeroPairs++ }
                }
            }
            $pairedValues = [double[]]$deltas
            $pairedN = $pairedValues.Count
            if ($pairedN -gt 0) {
                $pairedMean = Mean $pairedValues
                $pairedMedian = Median $pairedValues
                $pairedStdDev = StdDev $pairedValues
                $pairedCi = if ($pairedN -gt 1) { (TCrit $pairedN) * $pairedStdDev / [Math]::Sqrt($pairedN) } else { [double]::NaN }
                if ($pairedN -gt 1) {
                    $pairedLower = $pairedMean - $pairedCi
                    $pairedUpper = $pairedMean + $pairedCi
                    $effect = if ($pairedLower -ge -$minimumRelevantEffectPercent -and $pairedUpper -le $minimumRelevantEffectPercent) {
                        'equivalent'
                    } elseif ($pairedLower -gt $minimumRelevantEffectPercent) {
                        'relevant-improvement'
                    } elseif ($pairedUpper -lt -$minimumRelevantEffectPercent) {
                        'relevant-regression'
                    } else {
                        'inconclusive'
                    }
                }
            }
            $pairedRows += [pscustomobject]@{
                scenario=$scenario; baselineEntryId=$Baseline; candidateEntryId=$commit; candidateDisplayLabel=$displayLabel
                pairedN=$pairedN; meanPairDeltaPercent=$pairedMean; medianPairDeltaPercent=$pairedMedian
                stdDevPairDeltaPercent=$pairedStdDev; ci95HalfWidthPairDeltaPercent=$pairedCi
                ci95LowerPairDeltaPercent=$pairedLower; ci95UpperPairDeltaPercent=$pairedUpper
                positivePairs=$positivePairs; negativePairs=$negativePairs; zeroPairs=$zeroPairs; minimumRelevantEffectPercent=$minimumRelevantEffectPercent; pairedEffect=$effect
            }
        }

        $signal = "$effect/$repeatability"
        $baseMean = Mean ([double[]]@($baselineRows | ForEach-Object { [double]::Parse($_.opsPerSecond, $inv) }))
        $rel = if ($baseMean) { 100 * ($mean / $baseMean - 1) } else { 0 }
        $outRows += [pscustomobject]@{
            scenario=$scenario; entryId=$commit; commit=$g[0].commit; displayLabel=$displayLabel; n=$n
            meanOpsPerSecond=$mean; medianOpsPerSecond=$median; stdDevOpsPerSecond=$stdDev; cvPercent=$cv
            minOpsPerSecond=($vals | Measure-Object -Minimum).Minimum; maxOpsPerSecond=($vals | Measure-Object -Maximum).Maximum
            meanElapsedSeconds=(Mean $secs); ci95HalfWidthOpsPerSecond=$ci; vsBaselinePercent=$rel
            pairedN=$pairedN; meanPairDeltaPercent=$pairedMean; medianPairDeltaPercent=$pairedMedian
            stdDevPairDeltaPercent=$pairedStdDev; ci95HalfWidthPairDeltaPercent=$pairedCi
            ci95LowerPairDeltaPercent=$pairedLower; ci95UpperPairDeltaPercent=$pairedUpper
            positivePairs=$positivePairs; negativePairs=$negativePairs; zeroPairs=$zeroPairs
            minimumRelevantEffectPercent=$minimumRelevantEffectPercent; effect=$effect; repeatability=$repeatability; signal=$signal
        }
    }
}
$outRows | Export-Csv -NoTypeInformation -Encoding UTF8 $OutputCsv

$lines = @("# commit benchmark summary - $(Get-Date -Format 'yyyy-MM-dd HH:mm:ss')", '', "Baseline: ``$Baseline``", '')
if (-not [string]::IsNullOrWhiteSpace($InvocationInfo)) {
    $lines += '```powershell'
    $lines += $InvocationInfo
    $lines += @('```', '')
}
$configurations = @($rows | Where-Object { $_.PSObject.Properties.Name -contains 'workloadConfig' -and $_.workloadConfig } | Select-Object -ExpandProperty workloadConfig -Unique)
if ($configurations.Count -gt 0) {
    $lines += '```text'
    $lines += $configurations
    $lines += @('```', '')
}
foreach ($scenario in $scenarios) {
    $lines += "## $scenario"
    $lines += ''
    $scenarioFiles = @($rows | Where-Object { $_.scenario -eq $scenario -and $_.PSObject.Properties.Name -contains 'scenarioFile' -and $_.scenarioFile } | Select-Object -ExpandProperty scenarioFile -Unique)
    if ($scenarioFiles.Count -gt 1) { throw "Multiple source files for $scenario" }
    if ($scenarioFiles.Count -eq 1) {
        $reportPath = [IO.Path]::GetFullPath($OutputMarkdown)
        $targetPath = [IO.Path]::GetFullPath($scenarioFiles[0])
        if ([IO.Path]::GetPathRoot($reportPath) -ne [IO.Path]::GetPathRoot($targetPath)) { throw 'Relative scenario links require the same filesystem root.' }
        $reportUri = New-Object System.Uri -ArgumentList $reportPath
        $targetUri = New-Object System.Uri -ArgumentList $targetPath
        $link = $reportUri.MakeRelativeUri($targetUri).ToString()
        $lines += "Scenario: [$scenario.properties]($link)"
        $lines += ''
    }
    $lines += '| Commit | n | Mean ops/s | Median | StdDev | CV | Min | Max | Mean sec | 95% CI | vs baseline | Signal (effect/repeatability) |'
    $lines += '|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|'
    foreach ($r in @($outRows | Where-Object { $_.scenario -eq $scenario })) {
        $lines += "| ``$($r.displayLabel)`` | $($r.n) | $(F $r.meanOpsPerSecond) | $(F $r.medianOpsPerSecond) | $(F $r.stdDevOpsPerSecond) | $(F $r.cvPercent 'N2')% | $(F $r.minOpsPerSecond) | $(F $r.maxOpsPerSecond) | $(F $r.meanElapsedSeconds 'N3') | +/-$(F $r.ci95HalfWidthOpsPerSecond) | $(F $r.vsBaselinePercent 'N2')% | $($r.signal) |"
    }
    $lines += ''
    $scenarioPairs = @($pairedRows | Where-Object { $_.scenario -eq $scenario })
    if ($scenarioPairs.Count -gt 0) {
        $lines += '### paired analysis'
        $lines += ''
        $lines += '| Candidate vs baseline | pairs | Mean pair delta | Median pair delta | Pair delta StdDev | 95% CI | Positive / negative / zero | Effect |'
        $lines += '|---:|---:|---:|---:|---:|---:|---:|---:|'
        foreach ($pair in $scenarioPairs) {
            $ciText = if ($pair.pairedN -gt 1) { "[$(F $pair.ci95LowerPairDeltaPercent 'N2')%, $(F $pair.ci95UpperPairDeltaPercent 'N2')%]" } else { 'insufficient-data' }
            $lines += "| ``$($pair.candidateDisplayLabel)`` | $($pair.pairedN) | $(F $pair.meanPairDeltaPercent 'N2')% | $(F $pair.medianPairDeltaPercent 'N2')% | $(F $pair.stdDevPairDeltaPercent 'N2') pp | $ciText | $($pair.positivePairs) / $($pair.negativePairs) / $($pair.zeroPairs) | $($pair.pairedEffect) |"
        }
        $lines += ''
    }

    $chartRows = @($rows | Where-Object { $_.scenario -eq $scenario })
    $chartRounds = @(
        $chartRows |
            Select-Object -ExpandProperty round -Unique |
            Sort-Object { [int]$_ }
    )
    $chartSeries = @()
    $chartLegend = @()
    $chartComplete = $chartRounds.Count -gt 0
    $seriesIndex = 0

    foreach ($commit in $commits) {
        $commitRows = @(
            $chartRows |
                Where-Object { $_.entryId -eq $commit }
        )

        if ($commitRows.Count -eq 0) {
            continue
        }

        $values = @()

        foreach ($round in $chartRounds) {
            $roundRows = @(
                $commitRows |
                    Where-Object { $_.round -eq $round }
            )

            if ($roundRows.Count -ne 1) {
                $chartComplete = $false
                break
            }

            $values += [double]::Parse(
                $roundRows[0].opsPerSecond,
                $inv
            )
        }

        if (-not $chartComplete) {
            break
        }

        $symbol = $mermaidSeriesSymbols[
            $seriesIndex % $mermaidSeriesSymbols.Count
        ]
        $requestedRevision = if ($commitRows[0].requestedRevision) {
            $commitRows[0].requestedRevision
        } else {
            $commit
        }
        $seriesName = MermaidText (
            "$symbol [$commit] $requestedRevision"
        )
        $valueText = (
            $values |
                ForEach-Object {
                    $_.ToString('0.###', $inv)
                }
        ) -join ', '

        $chartSeries += (
            "    line `"$seriesName`" [$valueText]"
        )
        $chartLegend += (
            "{0}. ``{1}``" -f `
                ($seriesIndex + 1),
                $seriesName
        )
        $seriesIndex++
    }

    #$lines += '### measured throughput by round'
    #$lines += ''

    if ($chartComplete -and $chartSeries.Count -gt 0) {
        $roundText = (
            $chartRounds |
                ForEach-Object { """$_""" } #ForEach-Object { [string][int]$_ }
        ) -join ', '

        #$lines += '**Series, in chart color order**'
        #$lines += ''

        #foreach ($legendEntry in $chartLegend) {
        #    $lines += $legendEntry
        #}

        #$lines += ''
        #$lines += 'Mermaid assigns line colors in the same order as this list.'
        $lines += ''
        $lines += '```mermaid'
        $lines += 'xychart-beta'
        $lines += (
            "    title `"$(MermaidText "$scenario measured throughput")`""
        )
        $lines += "    x-axis `"round`" [$roundText]"
        #$lines += '    y-axis " ops/s "'
        $lines += $chartSeries
        $lines += '```'
    } else {
        $lines += '> Diagram omitted because at least one commit entry has an incomplete set of successful rounds.'
    }

    $lines += ''
}
$legend = @'
## legend

- **Commit:** input entry number, requested revision, resolved Git commit hash and commit subject. The first entry is the baseline. Repeated revisions remain separate entries.
- **n:** number of successful measured runs per entry and scenario. Each run uses a separate Java Virtual Machine (JVM). Warmup runs are excluded.
- **Mean ops/s:** arithmetic mean throughput, in operations per second (ops/s).
- **Median:** middle sorted throughput, or the average of the two middle values for an even number of runs; in ops/s.
- **StdDev:** sample standard deviation of throughput, in ops/s: `sqrt(sum((x - Mean)^2) / (n - 1))`.
- **CV:** coefficient of variation: `100 * StdDev / Mean`, in percent. CV is descriptive. The repeatability labels are local project conventions, not external benchmark standards.
- **Min / Max:** lowest / highest measured throughput, in ops/s.
- **Mean sec:** average measured elapsed time in seconds, excluding warmup, prefill, validation and total Maven/process duration.
- **95% CI:** approximate 95% confidence interval (CI) for mean throughput, shown as a half-width: `Mean +/- t * StdDev / sqrt(n)`. `t` is the Student-t multiplier. This per-entry interval is descriptive; the first part of Signal uses the paired confidence interval instead.
- **vs baseline:** unpaired percentage difference of the two entry means: `100 * (candidateMean / baselineMean - 1)`. This value is descriptive; the first part of Signal comes from paired analysis.
- **Signal:** the combined result `effect/repeatability`.
  - **First part, effect:** interpretation of the paired 95% CI relative to the scenario's `minimumRelevantEffectPercent` (MRE).
    - `equivalent`: the complete paired CI lies inside `[-MRE, +MRE]`.
    - `relevant-improvement`: the complete paired CI lies above `+MRE`.
    - `relevant-regression`: the complete paired CI lies below `-MRE`.
    - `inconclusive`: none of the three conditions above is met.
    - `insufficient-data`: fewer than two complete pairs. The baseline entry uses `baseline` because it is not compared with itself.
  - **Second part, repeatability:** local interpretation of the CV of the same table row. `very-stable` means CV <= 1%; `usable` means 1% < CV <= 3%; `noisy` means CV > 3%. With fewer than two successful measured runs: `insufficient-data`.

  **Combined reading:** read both parts together. `equivalent/usable` means the paired CI is fully inside the practical-equivalence band AND candidate repeatability is usable. `relevant-regression/usable` means a practically relevant regression was demonstrated AND candidate repeatability is usable. `inconclusive/noisy` means practical relevance remains unresolved AND candidate repeatability is noisy. The baseline follows the same second-part rules, for example `baseline/usable` or `baseline/noisy`.
- **Pair:** baseline and candidate measurements with the same scenario and round. Execution position can differ because the runner rotates order.

### paired analysis
Pairing reduces shared session drift by comparing nearby measurements from the same round. It does not remove order effects or prove independence; the runner's alternating order is still required.
- **Candidate vs baseline:** Candidate commit entry being compared with the baseline named at the top of the report. The entry number refers to the original position in `-Commits`; repeated revisions remain separate entries.
- **pairs:** Number of complete rounds containing one successful baseline measurement and one successful candidate measurement for this scenario. Incomplete or failed pairs are excluded from paired statistics.
- **Mean pair delta:** Arithmetic mean of all round-level percentage differences: `100 * (candidateOpsPerSecond / baselineOpsPerSecond - 1)`. Positive values mean the candidate was faster on average; negative values mean the candidate was slower.
- **Median pair delta:** Median of the round-level pair deltas. The median is less sensitive than the mean to a small number of unusually large positive or negative pairs.
- **Pair delta StdDev:** Sample standard deviation of the round-level pair deltas, measured in percentage points (pp): `sqrt(sum((delta - meanDelta)^2) / (pairs - 1))`. This describes how strongly the paired differences vary between rounds.
- **95% CI:** Approximate 95% confidence interval for the mean paired delta: `Mean pair delta +/- t * StdDev / sqrt(pairs)`. The Student-t multiplier uses `pairs - 1` degrees of freedom. This interval is used to determine **Effect**.
- **Positive / negative / zero:** Number of paired rounds in which the candidate was faster than / slower than / exactly equal to the baseline. Sign counts show directional consistency but do not replace the confidence interval.
- **Effect:** Interpretation of the paired 95% CI relative to the scenario’s `minimumRelevantEffectPercent` (MRE): `equivalent` when the complete CI lies inside `[-MRE, +MRE]`; `relevant-improvement` when the complete CI lies above `+MRE`; `relevant-regression` when the complete CI lies below `-MRE`; otherwise `inconclusive`. With fewer than two complete pairs: `insufficient-data`.
- **Measured throughput by round:** Mermaid line chart of measured `ops/s` by round. The ordered text legend lists commit entries in the same order in which Mermaid assigns line colors. ASCII series letters provide an additional stable textual discriminator in that legend. Lines connect independent JVM observations only to make round-to-round movement visible; they do not imply continuous measurement between rounds. The diagram is omitted if an entry has an incomplete set of successful rounds.
'@
$lines += $legend
$lines | Set-Content -Encoding UTF8 $OutputMarkdown
Write-Host "Summary CSV:       $OutputCsv"
Write-Host "Summary Markdown:  $OutputMarkdown"
