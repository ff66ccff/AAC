[CmdletBinding()]
param(
    [ValidateRange(1, 3600)]
    [int]$Seconds = 25,
    [string]$Jar = 'modules\aac-agent\build\libs\aac-agent.jar',
    [switch]$SkipBuild,
    [string]$Classpath = 'cp-forge.txt',
    [string]$Assets = 'D:\MC\assets',
    [string]$GameDir = 'D:\MC\forge',
    [string]$Natives = 'D:\MC\forge\natives'
)

$ErrorActionPreference = 'Stop'
$repo = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '..\..')).Path
$jarPath = if ([IO.Path]::IsPathRooted($Jar)) { $Jar } else { Join-Path $repo $Jar }
$cpPath = if ([IO.Path]::IsPathRooted($Classpath)) { $Classpath } else { Join-Path $repo $Classpath }
$agentLog = Join-Path $env:USERPROFILE '.aac\logs\agent.log'
$aacLog = Join-Path $env:USERPROFILE '.aac\logs\aac.log'
$runId = [Guid]::NewGuid().ToString('N')
$stdoutLog = Join-Path $env:TEMP "aac-forge-$runId.stdout.log"
$gameLog = Join-Path $env:TEMP "aac-forge-$runId.game.log"
$missing = New-Object 'System.Collections.Generic.List[string]'

function Get-LineCount([string]$Path) {
    if (Test-Path -LiteralPath $Path) { return @(Get-Content -LiteralPath $Path).Count }
    return 0
}

function Get-NewLines([string]$Path, [int]$Start) {
    if (-not (Test-Path -LiteralPath $Path)) { return @() }
    $all = @(Get-Content -LiteralPath $Path)
    if ($all.Count -le $Start) { return @() }
    return @($all | Select-Object -Skip $Start)
}

try {
    Push-Location $repo
    if (-not $SkipBuild) {
        & (Join-Path $repo 'gradlew.bat') ':aac-agent:shadowJar'
        if ($LASTEXITCODE -ne 0) { throw "Gradle shadowJar failed with exit code $LASTEXITCODE" }
    }
    if (-not (Test-Path -LiteralPath $jarPath -PathType Leaf)) { throw "Agent JAR not found: $jarPath" }
    if (-not (Test-Path -LiteralPath $cpPath -PathType Leaf)) { throw "Forge classpath file not found: $cpPath (pass -Classpath)" }

    $agentStart = Get-LineCount $agentLog
    $aacStart = Get-LineCount $aacLog
    $arguments = @(
        'tools/run_forge_1889.py', '--cp', $cpPath,
        '--assets', $Assets, '--game-dir', $GameDir, '--natives', $Natives,
        '--optifine', '--seconds', "$Seconds", "--log", $gameLog,
        "--jvm-arg=-javaagent:$jarPath"
    )
    & python @arguments *> $stdoutLog
    $launcherExit = $LASTEXITCODE

    $agentLines = @(Get-NewLines $agentLog $agentStart)
    $aacLines = @(Get-NewLines $aacLog $aacStart)
    $gameLines = @()
    if (Test-Path -LiteralPath $gameLog) { $gameLines = @(Get-Content -LiteralPath $gameLog) }
    $stdoutLines = @()
    if (Test-Path -LiteralPath $stdoutLog) { $stdoutLines = @(Get-Content -LiteralPath $stdoutLog) }

    if ($launcherExit -ne 0) { $missing.Add("Python launcher exited with code $launcherExit") }
    if (-not ($agentLines -match 'agent start \(premain\)')) { $missing.Add('agent.log: agent start (premain)') }
    if (-not ($agentLines -match 'AAC agent installed \(premain\)')) { $missing.Add('agent.log: AAC agent installed (premain)') }
    if (-not ($agentLines -match '^.*patched\s+net/minecraft/client/Minecraft\s+\(')) { $missing.Add('agent.log REQUIRED hook: patched net/minecraft/client/Minecraft (...) (Forge tick)') }
    if (-not ($agentLines -match '^.*patched\s+net/minecraft/client/renderer/BlockRendererDispatcher\s+\(')) { $missing.Add('agent.log REQUIRED hook: patched .../BlockRendererDispatcher (...) (Forge world render)') }
    if (-not ($agentLines -match '^.*patched\s+net/minecraft/client/renderer/entity/RenderManager\s+\(')) { $missing.Add('agent.log REQUIRED hook: patched .../RenderManager (...) (Forge entity render)') }
    if (-not ($agentLines -match '^.*plan:.*BlockRendererDispatcher')) { $missing.Add('agent.log hook plan: BlockRendererDispatcher target') }
    if (-not ($agentLines -match '^.*plan:.*RenderManager')) { $missing.Add('agent.log hook plan: RenderManager target') }
    if (-not ($aacLines -match 'root started:.*\bmodules=\d+\b')) { $missing.Add('aac.log: root started: ... modules=<count>') }
    if (-not ($agentLines -match 'plan:.*(sendChatMessage|\(Ljava/lang/String;\)V)')) { Write-Warning 'agent.log: chat hook plan/target not found (diagnostic only; target names vary by namespace)' }
    if (-not ($aacLines -match 'bridge installed for ')) { $missing.Add('aac.log: bridge installed for ...') }
    if (-not ($aacLines -match 'overlay ready ')) { $missing.Add('aac.log: overlay ready ...') }
    if (-not ($gameLines -match '\[AAC\] started=true ticks=')) { $missing.Add("game stdout log: [AAC] started=true ticks= ($gameLog)") }

    if ($missing.Count -gt 0) {
        Write-Error 'Forge 1.8.9 regression failed; missing evidence:' -ErrorAction Continue
        foreach ($item in $missing) { Write-Output " - $item" }
        if ($stdoutLines.Count -gt 0) { Write-Output "Launcher stdout: $stdoutLog" }
        exit 1
    }
    Write-Output "Forge 1.8.9 regression passed ($Seconds s). Game stdout: $gameLog"
    exit 0
}
catch {
    Write-Error $_ -ErrorAction Continue
    exit 1
}
finally {
    Pop-Location -ErrorAction SilentlyContinue
}
