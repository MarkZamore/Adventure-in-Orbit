# Run only against the separate ForgeRuntimeQa fixture while launch is active.
param([Parameter(Mandatory)][string]$Work,[ValidatePattern("^[A-Za-z0-9]+$")][string]$Label="animals",[switch]$Pilot)
$ErrorActionPreference='Stop'
$root=(Resolve-Path -LiteralPath $Work).Path
$allowed=(Resolve-Path -LiteralPath 'artifacts/agent-runs').Path
if(!(Split-Path $root -Parent).Equals($allowed,[StringComparison]::OrdinalIgnoreCase)){throw 'Expected an isolated QA run'}
$f=Join-Path $root 'fixture'
$e=Join-Path $f "evidence/$Label"
if((Get-Content "$f/.forge-runtime-qa.json" -Raw|ConvertFrom-Json).PackName -ne 'Adventure in Orbit'){throw 'Unexpected fixture'}
if(!(Test-Path "$e/ready.flag") -or (Test-Path "$e/exit.json") -or ((Test-Path "$e/step.txt") -and (Get-Content "$e/step.txt" -Raw).Trim() -ne "1_spawn")){throw "Expected fresh QA session"}
"1_spawn"|Set-Content "$e/step.txt"
function Wait-FrameOrbit($i,$limit=120){for($k=0;$k -lt $limit;$k++){if(Test-Path "$e/$i.png"){return};if(Test-Path "$e/exit.json"){throw "exit"};Start-Sleep 1};throw $i}
function Invoke-OrbitScenario([string]$code,[string]$commands,[int]$count=39){
 $commands|Set-Content "$e/$($code.Split('_')[1]).txt"
 $code|Set-Content "$e/step.txt"
 Wait-FrameOrbit "$code-$count"
 Get-Date -Format T
 $code
}
Wait-FrameOrbit '1_spawn-21' 500
if(!$Pilot){
Invoke-OrbitScenario '1_cmdskulls' @"
gamerule sendCommandFeedback false
tp OrbitQa 0 220 -1 0 25
tp OrbitBot1 -3 220 3 180 0
tp OrbitBot2 3 220 3 180 0
setblock 0 220 2 minecraft:player_head[rotation=0]{SkullOwner:{Name:"OrbitQa"}}
setblock -1 220 2 minecraft:player_head[rotation=0]{SkullOwner:{Name:"OrbitBot1"}}
setblock 1 220 2 minecraft:skeleton_skull[rotation=0]
item replace entity OrbitQa weapon.mainhand with minecraft:player_head{SkullOwner:"OrbitQa"}
data get entity OrbitQa SelectedItem
data get block 0 220 2
time set noon
"@ 15
Invoke-OrbitScenario '2_cmddog' @"
fill -1 220 2 1 220 2 air
fill -9 219 -9 9 219 9 stone
tp OrbitBot2 8 220 8
gamerule doImmediateRespawn true
spawnpoint OrbitQa 0 220 0
tp OrbitQa 0 220 0 0 9
tp OrbitBot1 0 220 4 180 0
gamemode survival OrbitBot1
item replace entity OrbitBot1 armor.head with minecraft:skeleton_skull
summon minecraft:wolf 2 220 4 {Age:0,PersistenceRequired:1b}
"@
Invoke-OrbitScenario '3_cmdcat' @"
kill @e[type=minecraft:wolf]
tp OrbitBot1 -8 220 -8
gamerule doImmediateRespawn true
spawnpoint OrbitQa 0 220 0
tp OrbitQa 0 220 0 0 9
tp OrbitBot2 0 220 4 180 0
gamemode survival OrbitBot2
item replace entity OrbitBot2 armor.head with minecraft:creeper_head
summon minecraft:cat 2 220 4 {Age:0,PersistenceRequired:1b}
"@
'4_clear'|Set-Content "$e/step.txt"
Wait-FrameOrbit '4_clear-5'
Invoke-OrbitScenario '5_cmdcatfront' @"
kill @e[type=minecraft:cat]
gamemode survival OrbitQa
tp OrbitQa 0 220 0 0 0
item replace entity OrbitQa armor.head with minecraft:creeper_head
summon minecraft:cat 0 220 2 {PersistenceRequired:1b}
"@
Invoke-OrbitScenario '6_cmddogback' @"
kill @e[type=minecraft:cat]
gamemode survival OrbitQa
tp OrbitQa 0 220 0 0 9
item replace entity OrbitQa armor.head with minecraft:skeleton_skull
summon minecraft:wolf 2 220 0 {PersistenceRequired:1b}
"@
}else{
    New-Item -ItemType File -Path "$e/pilot.flag"|Out-Null
    '4_clear'|Set-Content "$e/step.txt"
    Wait-FrameOrbit '4_clear-5'
}
Invoke-OrbitScenario '7_cmdportal' @"
kill @e[type=minecraft:wolf]
kill @e[type=minecraft:cat]
gamemode creative OrbitQa
item replace entity OrbitQa armor.head with minecraft:air
tp OrbitQa 0 220 -7 0 -13
fill -5 219 6 5 231 6 obsidian
fill -4 220 6 4 230 6 air
setblock 0 220 6 fire
execute in minecraft:the_nether as @e[type=immersive_portals:nether_portal_new] run data get entity @s Pos
"@ 28
if($Pilot){
    Invoke-OrbitScenario '7_cmdlanding' @"
execute in minecraft:the_nether run fill -10 65 -15 10 84 24 glass replace lava
execute in minecraft:the_nether run fill -9 65 -6 9 83 24 glass hollow
execute in minecraft:the_nether run fill -8 66 -6 8 82 23 air
execute in minecraft:the_nether run fill -9 65 -6 9 65 24 stone
execute in minecraft:the_nether run fill -7 66 -7 7 80 -7 glass
execute in minecraft:the_nether run fill -4 67 -7 4 77 -7 air
execute in minecraft:the_nether run fill -6 67 -6 6 79 20 air
execute in minecraft:the_nether run fill -9 65 -15 9 83 -9 glass
execute in minecraft:the_nether run fill -8 66 -14 8 82 -9 air
execute in minecraft:the_nether run fill -9 79 -8 9 84 -7 glass
execute in minecraft:the_nether run fill -9 65 -8 -6 77 -7 glass
execute in minecraft:the_nether run fill 6 65 -8 9 77 -7 glass
execute in minecraft:the_nether run fill -8 66 -7 8 77 20 air
"@ 6
}
Invoke-OrbitScenario '8_cmdship' @"
gamerule sendCommandFeedback true
execute in minecraft:overworld run tp OrbitQa 4 220 -8 -30 -10
gamemode creative OrbitQa
fill 5 221 -5 7 221 -2 oak_planks
setblock 6 222 -4 vs_eureka:oak_ship_helm
data get block 6 222 -4
"@ 6
'9_helm'|Set-Content "$e/step.txt"
Wait-FrameOrbit '9_helm-10'
Invoke-OrbitScenario '10_cmdlook' 'tp OrbitQa 6 220 -1 52 -24' 4
'11_sail'|Set-Content "$e/step.txt"
Wait-FrameOrbit '11_sail-16'
'12_shipinfo'|Set-Content "$e/step.txt"
Wait-FrameOrbit '12_shipinfo-4'