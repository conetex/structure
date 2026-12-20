[CmdletBinding()]
param(
    [Parameter(Mandatory=$true, Position=0)][string[]]$Commits,
    [Parameter(Mandatory=$true)][string[]]$Scenarios,
    [string]$Repo = (Get-Location).Path,
    [string]$BenchmarkSourceRoot = '',
    [string]$WorkRoot = (Join-Path $env:TEMP 'avl-benchmark-commits'),
    [string]$ResultRoot = (Get-Location).Path,
    [switch]$JfrDiagnostics
)
$ErrorActionPreference = 'Stop'
if ($Commits.Count -lt 2) { throw 'Specify at least two commits.' }
$Repo = (Resolve-Path $Repo).Path
$benchmarkPackageRelative = 'avl/src/test/java/com/conetex/structure/avl/benchmark'
if (-not $BenchmarkSourceRoot) {
    $BenchmarkSourceRoot = Join-Path $Repo $benchmarkPackageRelative
}
$BenchmarkSourceRoot = (Resolve-Path -LiteralPath $BenchmarkSourceRoot).Path

$benchmarkSources = @(
    [pscustomobject]@{
        FileName = 'AvlTreeCommitsPerformanceComparator.java'
        Relative = "$benchmarkPackageRelative/AvlTreeCommitsPerformanceComparator.java"
    }
    [pscustomobject]@{
        FileName = 'AvlTreeValidator.java'
        Relative = "$benchmarkPackageRelative/AvlTreeValidator.java"
    }
)

foreach ($benchmarkSource in $benchmarkSources) {
    $sourcePath = Join-Path $BenchmarkSourceRoot $benchmarkSource.FileName
    $sourcePath = (Resolve-Path -LiteralPath $sourcePath).Path
    $benchmarkSource | Add-Member -NotePropertyName Source -NotePropertyValue $sourcePath
    $benchmarkSource | Add-Member -NotePropertyName Text -NotePropertyValue ([IO.File]::ReadAllText($sourcePath))
}
$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$out = Join-Path $WorkRoot ('results-' + $stamp)
$clones = Join-Path $WorkRoot ('clones-' + $stamp)
$jfrRoot = Join-Path $out 'jfr'
New-Item -ItemType Directory -Force $out, $clones | Out-Null
if ($JfrDiagnostics) { New-Item -ItemType Directory -Force $jfrRoot | Out-Null }
$csv = Join-Path $out 'measurements.csv'
'entryId,requestedRevision,commit,displayLabel,round,order,scenario,iteration,threads,requestedOps,executedOps,keyRange,prefillSize,elapsedNanos,elapsedSeconds,opsPerSecond,nanosPerOp,finalSize,invariantOk,timeout,exception,status,scenarioFile,workloadConfig' | Set-Content -Encoding UTF8 $csv

function Quote-PowerShellArgument {
    param([string]$Value)

    return "'" + $Value.Replace("'", "''") + "'"
}

# Capture the parameters bound to run.ps1 before entering another function.
$scriptBoundParameters = @{}
foreach ($key in $PSBoundParameters.Keys) {
    $scriptBoundParameters[$key] = $PSBoundParameters[$key]
}

function Get-ReproducibleInvocation {
    param(
        [hashtable]$BoundParameters
    )

    $lines = @(
 #       "& $(Quote-PowerShellArgument $PSCommandPath) ``"
        ".\avl\benchmark-commits\run.ps1 ``"
    )

    $parameterNames = @($BoundParameters.Keys)

    for ($parameterIndex = 0; $parameterIndex -lt $parameterNames.Count; $parameterIndex++) {
        $parameterName = $parameterNames[$parameterIndex]
        $value = $BoundParameters[$parameterName]
        $isLastParameter = $parameterIndex -eq $parameterNames.Count - 1

        if ($value -is [System.Management.Automation.SwitchParameter]) {
            if ($value.IsPresent) {
                $suffix = if ($isLastParameter) { '' } else { ' `' }
                $lines += "    -$parameterName$suffix"
            }

            continue
        }

        if ($value -is [System.Array]) {
            $lines += "    -$parameterName ``"

            for ($valueIndex = 0; $valueIndex -lt $value.Count; $valueIndex++) {
                $isLastValue = $valueIndex -eq $value.Count - 1

                if (-not $isLastValue) {
                    $suffix = ', `'
                }
                elseif (-not $isLastParameter) {
                    $suffix = ' `'
                }
                else {
                    $suffix = ''
                }

                $quotedValue = Quote-PowerShellArgument ([string]$value[$valueIndex])
                $lines += "        $quotedValue$suffix"
            }

            continue
        }

        $suffix = if ($isLastParameter) { '' } else { ' `' }
        $quotedValue = Quote-PowerShellArgument ([string]$value)
        $lines += "    -$parameterName $quotedValue$suffix"
    }

    return $lines -join [Environment]::NewLine
}

$invocation = Get-ReproducibleInvocation `
    -BoundParameters $scriptBoundParameters

function Read-Properties([string]$path) {
    $result = @{}
    foreach ($line in Get-Content -LiteralPath $path -Encoding UTF8) {
        $trimmed = $line.Trim()
        if (-not $trimmed -or $trimmed.StartsWith('#') -or $trimmed.StartsWith('!')) { continue }
        $parts = $trimmed.Split('=',2)
        if ($parts.Count -ne 2) { throw "Malformed property line in ${path}: $line" }
        $key = $parts[0].Trim(); $value = $parts[1].Trim()
        if ($result.ContainsKey($key)) { throw "Duplicate property '$key' in $path" }
        $result[$key] = $value
    }
    return $result
}
function Read-Record([string]$payload, [string[]]$required) {
    $fields = @{}
    foreach ($token in $payload.Split(' ', [StringSplitOptions]::RemoveEmptyEntries)) {
        $pair = $token.Split('=',2)
        if ($pair.Count -ne 2 -or $fields.ContainsKey($pair[0])) { throw "Malformed/duplicate field: $token" }
        $fields[$pair[0]] = $pair[1]
    }
    foreach ($key in $required) {
        if (-not $fields.ContainsKey($key) -or [string]::IsNullOrWhiteSpace($fields[$key])) { throw "Missing required field: $key" }
    }
    return $fields
}
function ConvertTo-CsvField($value) { return '"' + ([string]$value).Replace('"', '""') + '"' }

$requiredProfileKeys = @('operation','threads','keyRange','prefilled','operations','baseSeed','operationsPerJvmWarmupIteration','jvmWarmupIterations','rounds','preconditioningRuns','minimumRelevantEffectPercent')
$scenarioSnapshot = Join-Path $out 'scenarios'
New-Item -ItemType Directory -Force $scenarioSnapshot | Out-Null
$scenarioItems = @(); $scenarioNames = @{}; $scenarioIndex = 0
foreach ($scenarioPath in $Scenarios) {
    $scenarioIndex++
    $scenarioId = $scenarioIndex.ToString('00')
    $resolved = (Resolve-Path -LiteralPath $scenarioPath).Path
    $name = [IO.Path]::GetFileNameWithoutExtension($resolved)
    if ([IO.Path]::GetExtension($resolved) -cne '.properties' -or $name -notmatch '^[A-Za-z0-9][A-Za-z0-9_-]*$') { throw "Invalid scenario filename: $resolved" }
    if ($scenarioNames.ContainsKey($name.ToLowerInvariant())) { throw "Duplicate scenario name: $name" }
    $scenarioNames[$name.ToLowerInvariant()] = $true
    $properties = Read-Properties $resolved
    if (@($properties.Keys | Where-Object { $requiredProfileKeys -notcontains $_ }).Count -ne 0 -or @($requiredProfileKeys | Where-Object { -not $properties.ContainsKey($_) }).Count -ne 0) {
        throw "Scenario '$resolved' requires exactly: $($requiredProfileKeys -join ', ')"
    }
    $rounds = [int]$properties.rounds; $preconditioningRuns = [int]$properties.preconditioningRuns
    if ($rounds -lt 2 -or $rounds -gt 100) { throw "rounds must be in [2,100] in $resolved" }
    if ($preconditioningRuns -lt 0 -or $preconditioningRuns -gt 10) { throw "preconditioningRuns must be in [0,10] in $resolved" }
    $snapshot = Join-Path $scenarioSnapshot ($name + '.properties')
    [IO.File]::WriteAllBytes($snapshot, [IO.File]::ReadAllBytes($resolved))
    $scenarioItems += [pscustomobject]@{ ScenarioId=$scenarioId; Name=$name; Snapshot=$snapshot; OriginalPath=$resolved; Rounds=$rounds; PreconditioningRuns=$preconditioningRuns }
}
if ($scenarioItems.Count -eq 0) { throw 'Specify at least one scenario file.' }

$items = @()
try {
    foreach ($c in $Commits) {
        $sha = (git -C $Repo rev-parse --verify "$c^{commit}").Trim()
        if ($LASTEXITCODE -or -not $sha) { throw "Cannot resolve commit '$c'." }
        $commitText = (git -C $Repo show -s --format='%h = %s' $sha).Trim()
        $entryId = (1 + $items.Count).ToString('00')
        $displayLabel = "[$entryId] $c = $commitText"
        $fileLabel = $entryId + '-' + ($commitText -replace '[^A-Za-z0-9._-]', '_')
        $dir = Join-Path $clones ($entryId + '-' + $sha.Substring(0,8))
        Write-Host ("Cloning commit {0} | {1} | to {2}" -f $entryId,$c,$dir)
        & git clone --quiet --shared --no-checkout $Repo $dir
        if ($LASTEXITCODE) { throw "Clone failed for '$c'." }
        & git -C $dir checkout --quiet --detach $sha
        if ($LASTEXITCODE) { throw "Checkout failed for '$c'." }
        foreach ($benchmarkSource in $benchmarkSources) {
            $target = Join-Path $dir $benchmarkSource.Relative
            New-Item -ItemType Directory -Force (Split-Path $target) | Out-Null
            [IO.File]::WriteAllText(
                $target,
                $benchmarkSource.Text,
                (New-Object Text.UTF8Encoding($false))
            )
        }

        $obsoleteHarnesses = @(
            'src/test/java/org/conetex/runtime/instrument/collection/test/Topic1TraversalStateBenchmark.java'
            'src/test/java/org/conetex/runtime/instrument/collection/test/TraversalStateBenchmark.java'
            'src/test/java/org/conetex/runtime/instrument/collection/test/AvlTreeScenarioBenchmark.java'
            'src/test/java/org/conetex/runtime/instrument/collection/test/AvlTreeScenario.java'
        )
        foreach ($obsoleteHarness in $obsoleteHarnesses) {
            $obsoletePath = Join-Path $dir $obsoleteHarness
            if (Test-Path -LiteralPath $obsoletePath) {
                Remove-Item -LiteralPath $obsoletePath -Force
            }
        }

        # Normalize JPMS access for the overlaid benchmark package.
        # Historical revisions may have no opens directive, while current revisions
        # may already contain qualified or unqualified variants. Remove every
        # existing variant in the temporary clone and insert exactly one canonical
        # directive for JUnit reflection.
        $testModuleInfo = Join-Path `
            $dir `
            'src/test/java/module-info.java'

        if (Test-Path -LiteralPath $testModuleInfo) {
            $moduleText = [IO.File]::ReadAllText($testModuleInfo)

            $benchmarkPackage =
                'com.conetex.structure.avl.benchmark'

            $existingOpenPattern =
                '(?ms)^[ \t]*opens[ \t]+' `
                + [regex]::Escape($benchmarkPackage) `
                + '(?:[ \t\r\n]+to[ \t\r\n]+[^;]+)?[ \t\r\n]*;[ \t]*\r?\n?'

            # Remove all existing qualified and unqualified variants.
            $moduleText = [regex]::Replace(
                $moduleText,
                $existingOpenPattern,
                ''
            )

            $closingBrace = $moduleText.LastIndexOf('}')

            if ($closingBrace -lt 0) {
                throw (
                    "Cannot update test module descriptor: " + $testModuleInfo
                )
            }

            $canonicalOpen =
                "    opens $benchmarkPackage " `
                + "to org.junit.jupiter.api, " `
                + "org.junit.platform.commons;`r`n"

            $moduleText = $moduleText.Insert(
                $closingBrace,
                $canonicalOpen
            )

            [IO.File]::WriteAllText(
                $testModuleInfo,
                $moduleText,
                (New-Object Text.UTF8Encoding($false))
            )

            # Fail before Maven if normalization somehow produced anything
            # other than exactly one opens directive.
            $openCountPattern = (
                '(?ms)^[ \t]*opens[ \t]+' `
                + [regex]::Escape($benchmarkPackage) `
                + '(?:[ \t\r\n]+to[ \t\r\n]+[^;]+)?' `
                + '[ \t\r\n]*;'
            )

            $openCount = [regex]::Matches(
                $moduleText,
                $openCountPattern
            ).Count

            if ($openCount -ne 1) {
                throw (
                    "Expected exactly one opens directive for " + "$benchmarkPackage in $testModuleInfo, " + "but found $openCount."
                )
            }
        }

        $scenarioDir = Join-Path $dir 'benchmark-scenarios-snapshot'
        New-Item -ItemType Directory -Force $scenarioDir | Out-Null
        foreach ($scenario in $scenarioItems) { Copy-Item -LiteralPath $scenario.Snapshot -Destination $scenarioDir -Force }
        & mvn -q -f (Join-Path $dir 'pom.xml') '-DskipTests' '-Dcustomized.build.directory=target' test-compile
        if ($LASTEXITCODE) { throw "Build failed for '$c'." }
        $classpath = (Join-Path $dir 'avl/target/test-classes') + [IO.Path]::PathSeparator + (Join-Path $dir 'avl/target/classes')
        foreach ($scenario in $scenarioItems) {
            $profile = Join-Path $scenarioDir ($scenario.Name + '.properties')
            $preflight = @(& java "-Dbenchmark.scenarios=$profile" "-Dbenchmark.measurementIterations=1" -cp $classpath com.conetex.structure.avl.benchmark.AvlTreeCommitsPerformanceComparatorTest)
            if ($LASTEXITCODE) { throw "Scenario preflight failed for '$c' / '$($scenario.Name)'." }
            $records = @($preflight | Where-Object { $_ -like 'BENCHMARK_CONFIG *' })
            if ($records.Count -ne 1) { throw "Expected one preflight record for '$c' / '$($scenario.Name)'." }
            $fields = Read-Record ($records[0] -replace '^BENCHMARK_CONFIG\s+', '') @('scenario','operation','threads','keyRange','prefilled','operations','baseSeed','operationsPerJvmWarmupIteration','jvmWarmupIterations','rounds','preconditioningRuns','minimumRelevantEffectPercent','measurementIterations')
            if ($fields.scenario -ne $scenario.Name -or [int]$fields.rounds -ne $scenario.Rounds -or [int]$fields.preconditioningRuns -ne $scenario.PreconditioningRuns -or [int]$fields.measurementIterations -ne 1) { throw "Harness/profile mismatch for '$c' / '$($scenario.Name)'." }
        }
        $items += [pscustomobject]@{ EntryId=$entryId; RequestedRevision=$c; Commit=$sha; DisplayLabel=$displayLabel; FileLabel=$fileLabel; Dir=$dir; ScenarioDir=$scenarioDir }
    }

    $baseline = $items[0].EntryId
    $configSignatures = @{}
    function Invoke-One($scenario, $item, [int]$round, [int]$order, [bool]$preconditioning, [int]$preconditioningIndex) {
        if ($preconditioning) {
            Write-Host ("scenario {0} | preconditioning {1}/{2} | position {3}/{4} | commit {5}: {6}" -f $scenario.ScenarioId,$preconditioningIndex,$scenario.PreconditioningRuns,$order,$items.Count,$item.EntryId,$item.RequestedRevision)
        } else {
            Write-Host ("scenario {0} | measured round {1}/{2} | position {3}/{4} | commit {5}: {6}{7}" -f $scenario.ScenarioId,$round,$scenario.Rounds,$order,$items.Count,$item.EntryId,$item.RequestedRevision,$(if($JfrDiagnostics){' | JFR diagnostic'}else{''}))
        }
        $suffix = if ($preconditioning) { "-preconditioning-$preconditioningIndex" } else { '' }
        $log = Join-Path $out ("{0}-{1}-r{2:00}-o{3:00}{4}.log" -f $scenario.Name,$item.FileLabel,$round,$order,$suffix)
        $profile = Join-Path $item.ScenarioDir ($scenario.Name + '.properties')
        $mvnArgs = @('-q','-f',(Join-Path $item.Dir 'pom.xml'),'-Dcustomized.build.directory=target','-Dtest=AvlTreeCommitsPerformanceComparator','-Dbenchmark.measurementIterations=1',("-Dbenchmark.scenarios=" + $profile),'test')
        $jfrFile = $null
        if ($JfrDiagnostics -and -not $preconditioning) {
            $scenarioJfrDir = Join-Path $jfrRoot $scenario.Name
            New-Item -ItemType Directory -Force $scenarioJfrDir | Out-Null
            $jfrFile = Join-Path $scenarioJfrDir ("commit-{0}-round-{1:00}-position-{2:00}.jfr" -f $item.EntryId,$round,$order)
            $mvnArgs = @("-DargLine=-XX:StartFlightRecording=filename=$($jfrFile.Replace('\','/')),settings=profile,dumponexit=true") + $mvnArgs
            Write-Host "JFR: $jfrFile"
        }
        & mvn @mvnArgs 2>&1 | Tee-Object -FilePath $log | Where-Object { [string]$_ -notmatch 'BENCHMARK_(CONFIG|BENCH)\s' } | Out-Host
        if ($LASTEXITCODE) { throw "Benchmark failed for $($item.DisplayLabel) / $($scenario.Name). See $log" }
        if ($jfrFile -and (-not (Test-Path -LiteralPath $jfrFile) -or (Get-Item -LiteralPath $jfrFile).Length -eq 0)) { throw "JFR recording missing or empty: $jfrFile" }
        $configs = @(Select-String -Path $log -Pattern 'BENCHMARK_CONFIG ' -SimpleMatch)
        if ($configs.Count -ne 1) { throw "Expected one configuration record in $log" }
        $configPayload = $configs[0].Line -replace '^.*?BENCHMARK_CONFIG\s+', ''
        $config = Read-Record $configPayload @('scenario','operation','threads','keyRange','prefilled','operations','baseSeed','operationsPerJvmWarmupIteration','jvmWarmupIterations','rounds','preconditioningRuns','minimumRelevantEffectPercent','measurementIterations')
        if ($config.scenario -ne $scenario.Name -or [int]$config.rounds -ne $scenario.Rounds -or [int]$config.preconditioningRuns -ne $scenario.PreconditioningRuns -or [int]$config.measurementIterations -ne 1) { throw "Ignored profile settings in $log" }
        if ($configSignatures.ContainsKey($scenario.Name) -and $configSignatures[$scenario.Name] -ne $configPayload) { throw "Incomparable profile for $($scenario.Name) in $log" }
        $configSignatures[$scenario.Name] = $configPayload
        if ($preconditioning) { return }
        $matches = @(Select-String -Path $log -Pattern 'BENCHMARK_BENCH ' -SimpleMatch)
        if ($matches.Count -ne 1) { throw "Expected one measurement record in $log" }
        $h = Read-Record ($matches[0].Line -replace '^.*?BENCHMARK_BENCH\s+', '') @('scenario','iteration','threads','requestedOps','executedOps','keyRange','prefillSize','elapsedNanos','elapsedSeconds','opsPerSecond','nanosPerOp','finalSize','invariantOk','timeout','exception')
        if ($h.scenario -ne $scenario.Name -or [long]$h.requestedOps -ne [long]$config.operations -or [long]$h.executedOps -ne [long]$config.operations -or [int]$h.iteration -ne 1) { throw "Measurement/profile mismatch in $log" }
        $status = if ($h.invariantOk -eq 'true' -and $h.timeout -eq 'false' -and $h.exception -eq 'none') { 'OK' } else { 'FAIL' }
        $values = @($item.EntryId,$item.RequestedRevision,$item.Commit,$item.DisplayLabel,$round,$order,$h.scenario,$h.iteration,$h.threads,$h.requestedOps,$h.executedOps,$h.keyRange,$h.prefillSize,$h.elapsedNanos,$h.elapsedSeconds,$h.opsPerSecond,$h.nanosPerOp,$h.finalSize,$h.invariantOk,$h.timeout,$h.exception,$status,$scenario.OriginalPath,$configPayload)
        Add-Content -Encoding UTF8 -Path $csv -Value (($values | ForEach-Object { ConvertTo-CsvField $_ }) -join ',')
    }

    foreach ($scenario in $scenarioItems) {
        for ($pre=1; $pre -le $scenario.PreconditioningRuns; $pre++) {
            $order=0; foreach ($item in $items) { $order++; Invoke-One $scenario $item 0 $order $true $pre }
        }
        for ($round=1; $round -le $scenario.Rounds; $round++) {
            $shift = [int][Math]::Floor(($round - 1) / 2) % $items.Count
            $sequence = @(); for ($k=0; $k -lt $items.Count; $k++) { $sequence += $items[($shift + $k) % $items.Count] }
            if (($round % 2) -eq 0) { [array]::Reverse($sequence) }
            $order=0; foreach ($item in $sequence) { $order++; Invoke-One $scenario $item $round $order $false 0 }
        }
    }

    $summarizer = Join-Path $PSScriptRoot 'summarize.ps1'
    if (-not (Test-Path $summarizer)) { throw "PowerShell summarizer not found next to runner: $summarizer" }
    $ResultRoot = [IO.Path]::GetFullPath($ResultRoot)
    $published = Join-Path $ResultRoot ('avl\benchmark-commits\target\' + $stamp)
    New-Item -ItemType Directory -Force $published | Out-Null
    $publishedCsv = Join-Path $published 'measurements.csv'
    Copy-Item -LiteralPath $csv -Destination $publishedCsv -Force
    if ($JfrDiagnostics) { Copy-Item -Recurse -LiteralPath $jfrRoot -Destination $published -Force }
    Write-Host "Temporary results: $out"
    Write-Host "Published results: $published"
    & $summarizer -MeasurementsCsv $publishedCsv -Baseline $baseline -OutputMarkdown (Join-Path $published 'summary.md') -OutputCsv (Join-Path $published 'summary.csv') -InvocationInfo $invocation
    if ($JfrDiagnostics) { Write-Host "JFR diagnostics:  $(Join-Path $published 'jfr')" }
} finally {
    if (Test-Path $clones) { Remove-Item -Recurse -Force $clones -ErrorAction SilentlyContinue }
}

