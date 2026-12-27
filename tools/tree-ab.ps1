# Run A (1/200), B (1/100) and C (biome) separately. The only gameplay difference is the wild tree attempt rate.
param(
    [Parameter(Mandatory)][ValidateSet("A","B","C")][string]$Group,
    [string]$Api = "$PSScriptRoot/../../fabric-api-0.170.0+26.3.jar"
)
$ErrorActionPreference = "Stop"
$root = (Resolve-Path "$PSScriptRoot/..").Path
$Api = (Resolve-Path -LiteralPath $Api).Path
$stage = "$root/build/tree-$Group-" + [guid]::NewGuid().ToString("N")
New-Item -ItemType Directory -Path $stage | Out-Null
Copy-Item -LiteralPath "$root/src","$root/tools","$root/build.ps1" -Destination $stage -Recurse
if ($Group -ne "C") {
    $control = if ($Group -eq "A") { 200 } else { 100 }
    $java = "$stage/src/main/java/dev/creeperdiversity/TreeGeneration.java"
    $metadata = "$stage/src/main/resources/fabric.mod.json"
    $code = Get-Content -LiteralPath $java -Raw
    if (!$code.Contains("CONTROL_RATE = 0;")) { throw "Unexpected baseline tree rates" }
    $code.Replace("CONTROL_RATE = 0;", "CONTROL_RATE = $control;") | Set-Content -LiteralPath $java -Encoding utf8
    $json = Get-Content -LiteralPath $metadata -Raw
    $version = ($json | ConvertFrom-Json).version
    $json.Replace('"' + $version + '"', '"' + $version + '.' + $Group.ToLowerInvariant() + '"') | Set-Content -LiteralPath $metadata -Encoding utf8
}
Write-Output "Stage $stage"
$previous = $env:CD_TREE_REGION
Push-Location $stage
try {
    foreach ($region in @("-16,-16","16,16","128,-192","-320,224","")) {
        $env:CD_TREE_REGION = $region
        $name = if ($region) { "region-$region" } else { "regression" }
        & ./build.ps1 -Api $Api -Test *> "$stage/$name.log"
        $pass = if ($region) { "TREE_AB seed=" } else { "PASS CreeperDiversity" }
        $line = Select-String -LiteralPath "$stage/$name.log" -SimpleMatch $pass
        if (!$line) { throw "Check $stage/$name.log" }
        Write-Output $line.Line
    }
} finally {
    $env:CD_TREE_REGION = $previous
    Pop-Location
}
