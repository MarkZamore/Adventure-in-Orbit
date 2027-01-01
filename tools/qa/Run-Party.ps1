# Run only against the separate ForgeRuntimeQa fixture while launch is active.
param([Parameter(Mandatory)][string]$Work)
$ErrorActionPreference='Stop'
$root=(Resolve-Path -LiteralPath $Work).Path
$allowed=(Resolve-Path -LiteralPath 'artifacts/agent-runs').Path
if(!(Split-Path $root -Parent).Equals($allowed,[StringComparison]::OrdinalIgnoreCase)){throw 'Expected an isolated QA run'}
$f=Join-Path $root 'fixture'
$e=Join-Path $f 'evidence/group'
if((Get-Content "$f/.forge-runtime-qa.json" -Raw|ConvertFrom-Json).PackName -ne 'Adventure in Orbit'){throw 'Unexpected fixture'}
if(!(Test-Path "$e/ready.flag") -or (Test-Path "$e/exit.json") -or (Test-Path "$e/step.txt")){throw 'Expected a fresh ready group session'}
function Wait-OrbitSceneFrame([string]$frame,[int]$seconds){
    $until=(Get-Date).AddSeconds($seconds)
    while(!(Test-Path "$e/$frame.png")){
        if((Get-Date) -gt $until -or (Test-Path "$e/exit.json")){throw "Missing frame $frame"}
        Start-Sleep 1
    }
}
$frames=[ordered]@{
    '1_spawn'=17
    '2_set'=4
    '3_read'=4
    '4_HELIOS-2'=14
    '5_stop-2'=4
    '6_ECLIPSE'=16
    '7_stop'=4
    '8_SINGULARITY-1'=14
    '9_clear'=7
}
foreach($step in $frames.Keys){
    Set-Content -LiteralPath "$e/step.txt" -Value $step -Encoding utf8
    $timeout=if($step -eq '1_spawn'){500}else{65}
    Wait-OrbitSceneFrame "$step-$($frames[$step])" $timeout
}
