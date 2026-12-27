param(
    [string]$Prism = "$env:APPDATA/PrismLauncher",
    [string]$Api = "$PSScriptRoot/../fabric-api-0.170.0+26.3.jar",
    [string]$Jdk = "$Prism/java/java-runtime-epsilon",
    [string]$IceSounds = '',
    [switch]$Test
)
$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot
$Api = (Resolve-Path -LiteralPath $Api).Path
$bin = "$Jdk/bin"
function Assert-ExitCode {
    if ($LASTEXITCODE -ne 0) { throw "Command failed (exit $LASTEXITCODE)" }
}

# Reuse the version-locked, locally installed game. No launcher or account data is required.
$paths = foreach ($meta in 'net.fabricmc.fabric-loader/0.20.1','net.minecraft/26.3','org.lwjgl3/3.4.3') {
    $json = Get-Content -Raw -LiteralPath "$Prism/meta/$meta.json" | ConvertFrom-Json
    foreach ($entry in @($json.libraries) + @($json.mainJar)) {
        if (!$entry.name) { continue }
        $group,$artifact,$version,$classifier = $entry.name.Split(':')
        $suffix = if ($classifier) { "-$classifier" } else { "" }
        $file = "$Prism/libraries/$($group.Replace('.','/'))/$artifact/$version/$artifact-$version$suffix.jar"
        if (Test-Path -LiteralPath $file) { $file.Replace('\','/') }
    }
}
$classpath = ($paths -join ';')
$work = "$PSScriptRoot/build/" + [guid]::NewGuid().ToString('N')
New-Item -ItemType Directory -Force -Path "$work/api","$work/classes","$work/resources","build/libs" | Out-Null
Push-Location "$work/api"
try {
    & "$bin/jar.exe" xf $Api META-INF/jars
    Assert-ExitCode
} finally { Pop-Location }
$files = (Get-ChildItem src/main/java -Recurse -Filter '*.java').FullName
& "$bin/javac.exe" '-J-Duser.language=en' -encoding UTF-8 -proc:none -Xlint:deprecation -cp "$classpath;$work/api/META-INF/jars/*" -d "$work/classes" $files
Assert-ExitCode
node tools/resources.mjs "$work/resources"
Assert-ExitCode
$version = (Get-Content -Raw src/main/resources/fabric.mod.json | ConvertFrom-Json).version
# Keep the credit with the selected sample set, including in the built JAR.
$flavor = if ($IceSounds) { '-local' } else { '' }
if (!$IceSounds) {
    $IceSounds = "$PSScriptRoot/tools/sounds"
    Copy-Item -LiteralPath "$IceSounds/SOURCE.txt" -Destination "$work/resources/ICE-SOUND-CREDITS.txt"
}
$sounds = "$work/resources/assets/creeperdiversity/sounds"
New-Item -ItemType Directory -Force -Path $sounds | Out-Null
foreach ($i in 0..4) {
    Copy-Item -LiteralPath (Join-Path $IceSounds "ice_$i.ogg") -Destination $sounds
}
$mod = "$PSScriptRoot/build/libs/creeperdiversity-$version+26.3$flavor.jar"
& "$bin/jar.exe" cf $mod -C "$work/classes" . -C src/main/resources . -C "$work/resources" .
Assert-ExitCode
Write-Host "Built $mod"

if ($Test) {
    $run = "$work/test"
    New-Item -ItemType Directory -Force -Path "$run/mods","$work/probe" | Out-Null
    Copy-Item -LiteralPath $Api,$mod -Destination "$run/mods"
    & "$bin/javac.exe" -proc:none -cp $classpath -d $run tools/Boot.java
    Assert-ExitCode
    $tests = (Get-ChildItem src/test/java -Recurse -Filter '*.java').FullName
    & "$bin/javac.exe" '-J-Duser.language=en' -encoding UTF-8 -proc:none -cp "$classpath;$work/api/META-INF/jars/*;$mod" -d "$work/probe" $tests
    Assert-ExitCode
    & "$bin/jar.exe" cf "$run/mods/probe.jar" -C "$work/probe" . -C src/test/resources .
    Assert-ExitCode
    Push-Location $run
    try {
        & "$bin/java.exe" -Xmx2G '-XX:ActiveProcessorCount=4' --enable-native-access=ALL-UNNAMED -cp "$classpath;." Boot
        Assert-ExitCode
    } finally { Pop-Location }
}
