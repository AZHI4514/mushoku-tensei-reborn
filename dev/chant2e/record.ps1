param(
    [Parameter(Mandatory)][ValidatePattern('^[a-zA-Z0-9_-]+$')][string]$Take,
    [ValidateSet('base','scene','pair','final','fps')][string]$Scene = 'base',
    [switch]$Server
)

# Run from the repository root. Only use the isolated acceptance world.
$ErrorActionPreference = 'Stop'
$out = "runs/capture/2e/$Take"
New-Item -ItemType Directory -Path $out -Force | Out-Null
$common = @('--offline', '-I', 'dev/chant2e/acceptance.gradle', '-x', 'downloadAssets')
if ($Server) {
    & .\gradlew.bat @common runServer "-Ptake=$Take" *> "$out/server.log"
    exit $LASTEXITCODE
}
if (($Scene -eq 'fps') -ne ($Take -match '^fps(30|60|120)(_|$)')) {
    throw 'For the fps scene use a take such as fps60_repeat.'
}
if (Test-Path -LiteralPath "$out/StormA.txt") { throw 'Use a new take name to preserve existing evidence.' }
if (!$env:CHANT_FFMPEG) { $env:CHANT_FFMPEG = (Get-Command ffmpeg -CommandType Application).Source }
$client = $common + @('runClient', "-Ptake=$Take", "-Pscene=$Scene")
if ($Scene -ne 'fps') {
    $observer = Start-Process -FilePath '.\gradlew.bat' -ArgumentList ($client + '-Pviewer=StormB') `
        -WindowStyle Hidden -PassThru -RedirectStandardOutput "$out/B.log" -RedirectStandardError "$out/B.err"
    Start-Sleep -Seconds 9
    if ($observer.HasExited) { throw "StormB exited early. See $out/B.log" }
}
& .\gradlew.bat @client '-Pviewer=StormA' *> "$out/A.log"
if ($LASTEXITCODE) { throw "StormA failed. See $out/A.log" }
if ($observer) {
    $observer.WaitForExit()
    if ($observer.ExitCode) { throw "StormB failed. See $out/B.log" }
}
