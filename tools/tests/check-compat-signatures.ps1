param([string]$Javap = 'javap', [switch]$Download)
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
$output = Join-Path $root 'build/compat-audit'
New-Item -ItemType Directory -Force $output | Out-Null
if (-not (Get-Command $Javap -ErrorAction SilentlyContinue)) {
    if ($env:JAVA_HOME -and (Test-Path (Join-Path $env:JAVA_HOME 'bin/javap.exe'))) {
        $Javap = Join-Path $env:JAVA_HOME 'bin/javap.exe'
    } else {
        throw 'Set JAVA_HOME or pass -Javap with the absolute path to your JDK javap executable.'
    }
}
$artifacts = Get-Content -Raw (Join-Path $PSScriptRoot 'compat-artifacts.json') | ConvertFrom-Json
$count = 0
foreach ($artifact in $artifacts) {
    $path = Join-Path $output $artifact.name
    if (-not (Test-Path $path)) {
        if (-not $Download) { throw "Missing $path; use -Download to fetch the pinned public artifact." }
        Invoke-WebRequest -Uri $artifact.url -OutFile $path -TimeoutSec 120
    }
    if ((Get-FileHash $path -Algorithm SHA1).Hash -ne $artifact.sha1) { throw "Checksum mismatch: $path" }
    foreach ($check in $artifact.checks.PSObject.Properties) {
        $text = (& $Javap -classpath $path $check.Name 2>&1 | Out-String)
        if ($LASTEXITCODE -ne 0) { throw "javap failed for $($check.Name): $text" }
        foreach ($signature in $check.Value) {
            if (-not $text.Contains($signature)) { throw "Missing signature in $($artifact.name): $signature" }
            $count++
        }
        $text | Set-Content -Encoding UTF8 (Join-Path $output ($check.Name + '.javap.txt'))
    }
    Write-Output "PASS $($artifact.name): checksum and selected signatures"
}
Write-Output "PASS $count selected signatures across $($artifacts.Count) pinned artifacts; this is NOT a gameplay or Mixin-application test."
