$ErrorActionPreference = 'Stop'
$root = Resolve-Path (Join-Path $PSScriptRoot '..\..')
$output = Join-Path ([System.IO.Path]::GetTempPath()) ('mekcc-limits-contract-' + [guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $output | Out-Null
& javac --release 17 -d $output (Join-Path $root 'src/main/java/com/lhy/mekccupgrades/security/OperationLimits.java') (Join-Path $PSScriptRoot 'OperationLimitsContractTest.java')
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& java -cp $output OperationLimitsContractTest
exit $LASTEXITCODE
